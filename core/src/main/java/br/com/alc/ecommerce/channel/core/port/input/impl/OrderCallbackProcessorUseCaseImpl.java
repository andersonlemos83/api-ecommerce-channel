package br.com.alc.ecommerce.channel.core.port.input.impl;

import br.com.alc.ecommerce.channel.core.domain.callback.OrderCallbackRequest;
import br.com.alc.ecommerce.channel.core.domain.order.Order;
import br.com.alc.ecommerce.channel.core.port.input.OrderCallbackProcessorUseCase;
import br.com.alc.ecommerce.channel.core.port.output.MostRecentOrderFinderOutPort;
import br.com.alc.ecommerce.channel.core.port.output.OrderInserterOutPort;
import br.com.alc.ecommerce.channel.core.service.customerinvoice.CustomerInvoiceSenderService;
import br.com.alc.ecommerce.channel.core.service.watch.WatchService;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;

import java.util.Optional;

import static br.com.alc.ecommerce.channel.core.util.ObjectMapperUtil.generateJson;

@Log4j2
@AllArgsConstructor
public final class OrderCallbackProcessorUseCaseImpl implements OrderCallbackProcessorUseCase {

    private static final String OUTGOING_TEMPLATE = "Outgoing from OrderCallbackProcessorUseCaseImpl: {} - {}";

    private final MostRecentOrderFinderOutPort mostRecentOrderFinderOutPort;
    private final OrderInserterOutPort orderInserterOutPort;
    private final CustomerInvoiceSenderService customerInvoiceSenderService;
    private final WatchService watchService;

    @Override
    public void execute(OrderCallbackRequest orderCallbackRequest) {
        log.info("Incoming into OrderCallbackProcessorUseCaseImpl: {}", generateJson(orderCallbackRequest));
        Optional<Order> orderOptional = mostRecentOrderFinderOutPort.execute(orderCallbackRequest.getOrderNumber());

        if (orderOptional.isEmpty() || orderCallbackRequest.isNotProcessedOrNotError()) {
            log.info(OUTGOING_TEMPLATE, orderCallbackRequest.getStatus(), generateJson(orderCallbackRequest));
            return;
        }

        Order order = orderOptional.get().applyCallback(orderCallbackRequest, watchService.nowLocalDateTime());
        orderInserterOutPort.execute(order);
        if (order.isInvoiced()) {
            customerInvoiceSenderService.execute(order);
        }
        log.info(OUTGOING_TEMPLATE, order.getStatus(), generateJson(order));
    }
}
