package br.com.alc.ecommerce.channel.core.port.input.impl;

import br.com.alc.ecommerce.channel.core.domain.order.Order;
import br.com.alc.ecommerce.channel.core.domain.order.OrderRequest;
import br.com.alc.ecommerce.channel.core.domain.order.OrderResponse;
import br.com.alc.ecommerce.channel.core.exception.DefaultOutPortException;
import br.com.alc.ecommerce.channel.core.exception.InvoiceNotIssuedException;
import br.com.alc.ecommerce.channel.core.port.input.OrderProcessorUseCase;
import br.com.alc.ecommerce.channel.core.port.output.MostRecentOrderFinderOutPort;
import br.com.alc.ecommerce.channel.core.port.output.OrderInserterOutPort;
import br.com.alc.ecommerce.channel.core.port.output.OrderInvoicerOutPort;
import br.com.alc.ecommerce.channel.core.service.watch.WatchService;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;

import java.util.Optional;

import static br.com.alc.ecommerce.channel.core.util.ObjectMapperUtil.generateJson;
import static org.apache.commons.lang3.exception.ExceptionUtils.getMessage;

@Log4j2
@AllArgsConstructor
public final class OrderProcessorUseCaseImpl implements OrderProcessorUseCase {

    private static final String OUTGOING_TEMPLATE = "Outgoing from OrderProcessorUseCaseImpl: {} - {}";

    private final MostRecentOrderFinderOutPort mostRecentOrderFinderOutPort;
    private final OrderInserterOutPort orderInserterOutPort;
    private final OrderInvoicerOutPort orderInvoicerOutPort;
    private final WatchService watchService;

    @Override
    public void execute(OrderRequest orderRequest) {
        log.info("Incoming into OrderProcessorUseCaseImpl: {}", generateJson(orderRequest));
        Optional<Order> orderOptional = mostRecentOrderFinderOutPort.execute(orderRequest.getOrderNumber());

        if (orderOptional.filter(Order::isInvoiced).isPresent()) {
            log.info(OUTGOING_TEMPLATE, orderOptional.get().getStatus(), generateJson(orderOptional.get()));
            return;
        }

        try {
            Order createdOrder = Order.created(orderRequest, watchService.nowLocalDateTime());
            orderInserterOutPort.execute(createdOrder);

            OrderResponse orderResponse = orderInvoicerOutPort.execute(orderRequest);
            if (orderResponse.isError()) {
                throw new InvoiceNotIssuedException();
            }

            Order invoicePendingOrder = Order.invoicePending(orderRequest, watchService.nowLocalDateTime());
            orderInserterOutPort.execute(invoicePendingOrder);
            log.info(OUTGOING_TEMPLATE, invoicePendingOrder.getStatus(), generateJson(invoicePendingOrder));
        } catch (InvoiceNotIssuedException | DefaultOutPortException exception) {
            log.error("Business or integration error in OrderProcessorUseCaseImpl: {}", getMessage(exception), exception);
            Order errorOrder = Order.error(orderRequest, exception.getMessage(), watchService.nowLocalDateTime());
            orderInserterOutPort.execute(errorOrder);
            log.info(OUTGOING_TEMPLATE, errorOrder.getStatus(), generateJson(errorOrder));
        } catch (Exception exception) {
            log.error("Unexpected technical error in OrderProcessorUseCaseImpl: {}", getMessage(exception), exception);
            throw exception;
        }
    }
}
