package br.com.alc.ecommerce.channel.infrastructure.client;

import br.com.alc.ecommerce.channel.infrastructure.dto.address.AddressResponseDto;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@HttpExchange
public interface ViaCepClient {

    @GetExchange(value = "/ws/{zipCode}/json/", accept = APPLICATION_JSON_VALUE)
    AddressResponseDto findByZipCode(@PathVariable("zipCode") String zipCode);

}
