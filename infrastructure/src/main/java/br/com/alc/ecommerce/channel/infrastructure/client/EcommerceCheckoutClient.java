package br.com.alc.ecommerce.channel.infrastructure.client;

import br.com.alc.ecommerce.channel.infrastructure.dto.order.OrderRequestDto;
import br.com.alc.ecommerce.channel.infrastructure.dto.order.OrderResponseDto;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@HttpExchange
public interface EcommerceCheckoutClient {

    @CircuitBreaker(name = "ecommerce-checkout-circuitbreaker")
    @PostExchange(value = "/authorize-sale", contentType = APPLICATION_JSON_VALUE, accept = APPLICATION_JSON_VALUE)
    OrderResponseDto authorizeSale(@RequestBody OrderRequestDto orderRequestDto);

}
