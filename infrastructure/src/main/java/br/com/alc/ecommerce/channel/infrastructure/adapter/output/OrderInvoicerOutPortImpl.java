package br.com.alc.ecommerce.channel.infrastructure.adapter.output;

import br.com.alc.ecommerce.channel.core.domain.order.OrderRequest;
import br.com.alc.ecommerce.channel.core.domain.order.OrderResponse;
import br.com.alc.ecommerce.channel.core.exception.DefaultOutPortException;
import br.com.alc.ecommerce.channel.core.port.output.OrderInvoicerOutPort;
import br.com.alc.ecommerce.channel.core.util.ObjectMapperUtil;
import br.com.alc.ecommerce.channel.infrastructure.client.EcommerceCheckoutClient;
import br.com.alc.ecommerce.channel.infrastructure.dto.order.OrderRequestDto;
import br.com.alc.ecommerce.channel.infrastructure.dto.order.OrderResponseDto;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.util.Map;
import java.util.Optional;

import static br.com.alc.ecommerce.channel.core.domain.order.SaleStatus.ERROR;
import static br.com.alc.ecommerce.channel.core.util.ObjectMapperUtil.generateJson;
import static org.apache.commons.lang3.exception.ExceptionUtils.getMessage;

@Log4j2
@Component
@AllArgsConstructor
public class OrderInvoicerOutPortImpl implements OrderInvoicerOutPort {

    private final EcommerceCheckoutClient ecommerceCheckoutClient;
    private final ModelMapper modelMapper;

    @Override
    public OrderResponse execute(OrderRequest orderRequest) {
        log.debug("Incoming into OrderInvoicerOutPortImpl: {}", generateJson(orderRequest));
        OrderRequestDto orderRequestDto = modelMapper.map(orderRequest, OrderRequestDto.class);
        log.info("---> Request /authorize-sale: {}", generateJson(orderRequestDto));
        OrderResponseDto orderResponseDto = authorizeSale(orderRequestDto);
        log.info("<--- Response /authorize-sale: {}", generateJson(orderResponseDto));
        OrderResponse orderResponse = modelMapper.map(orderResponseDto, OrderResponse.class);
        log.debug("Outgoing from OrderInvoicerOutPortImpl: {}", generateJson(orderResponse));
        return orderResponse;
    }

    private OrderResponseDto authorizeSale(OrderRequestDto orderRequestDto) {
        try {
            return ecommerceCheckoutClient.authorizeSale(orderRequestDto);
        } catch (HttpClientErrorException.BadRequest exception) {
            Map<String, Object> properties = ObjectMapperUtil.generateMap(exception.getResponseBodyAsString());
            String message = Optional.ofNullable(properties.get("message"))
                    .map(String.class::cast)
                    .orElse(exception.getMessage());
            throw new DefaultOutPortException(message, exception);
        } catch (RestClientException exception) {
            log.error("Error calling authorize-sale endpoint: {}", getMessage(exception), exception);
            return OrderResponseDto.builder().status(ERROR).build();
        }
    }
}
