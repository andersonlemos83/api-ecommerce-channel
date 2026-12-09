package br.com.alc.ecommerce.channel.infrastructure.adapter.output;

import br.com.alc.ecommerce.channel.core.domain.order.OrderRequest;
import br.com.alc.ecommerce.channel.core.domain.order.OrderResponse;
import br.com.alc.ecommerce.channel.core.exception.DefaultOutPortException;
import br.com.alc.ecommerce.channel.infrastructure.client.EcommerceCheckoutClient;
import br.com.alc.ecommerce.channel.infrastructure.dto.order.OrderRequestDto;
import br.com.alc.ecommerce.channel.infrastructure.dto.order.OrderResponseDto;
import org.instancio.Instancio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;

import static br.com.alc.ecommerce.channel.core.domain.order.SaleStatus.ERROR;
import static br.com.alc.ecommerce.channel.core.domain.order.SaleStatus.PROCESSED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@SuppressWarnings("java:S5786") // Public required for JUnit test suite
@ExtendWith(MockitoExtension.class)
public class OrderInvoicerOutPortImplTest {

    @InjectMocks
    private OrderInvoicerOutPortImpl orderInvoicerOutPort;

    @Mock
    private EcommerceCheckoutClient ecommerceCheckoutClientMock;

    @Mock
    private ModelMapper modelMapperMock;

    @Test
    void givenValidOrderRequestWhenAuthorizeSaleSucceedsThenShouldReturnMappedOrderResponse() {
        OrderRequest orderRequest = Instancio.create(OrderRequest.class);
        OrderRequestDto orderRequestDto = Instancio.create(OrderRequestDto.class);
        OrderResponseDto orderResponseDto = OrderResponseDto.builder().status(PROCESSED).build();
        OrderResponse expected = OrderResponse.builder().status(PROCESSED).build();

        when(modelMapperMock.map(orderRequest, OrderRequestDto.class)).thenReturn(orderRequestDto);
        when(ecommerceCheckoutClientMock.authorizeSale(orderRequestDto)).thenReturn(orderResponseDto);
        when(modelMapperMock.map(orderResponseDto, OrderResponse.class)).thenReturn(expected);

        OrderResponse returned = orderInvoicerOutPort.execute(orderRequest);

        assertEquals(expected, returned);
    }

    @Test
    void givenBadRequestFromCheckoutWhenExecutingOrderInvoicerThenShouldThrowDefaultOutPortExceptionWithMessage() {
        OrderRequest orderRequest = Instancio.create(OrderRequest.class);
        OrderRequestDto orderRequestDto = Instancio.create(OrderRequestDto.class);
        byte[] body = "{\"message\":\"O campo companyCode não foi informado.\"}".getBytes(StandardCharsets.UTF_8);
        HttpClientErrorException badRequest = HttpClientErrorException.create(
                HttpStatus.BAD_REQUEST, "Bad Request", HttpHeaders.EMPTY, body, StandardCharsets.UTF_8);

        when(modelMapperMock.map(orderRequest, OrderRequestDto.class)).thenReturn(orderRequestDto);
        when(ecommerceCheckoutClientMock.authorizeSale(orderRequestDto)).thenThrow(badRequest);

        DefaultOutPortException exception = assertThrows(
                DefaultOutPortException.class, () -> orderInvoicerOutPort.execute(orderRequest));

        assertEquals("O campo companyCode não foi informado.", exception.getMessage());
    }

    @Test
    void givenRestClientExceptionWhenExecutingOrderInvoicerThenShouldReturnErrorOrderResponse() {
        OrderRequest orderRequest = Instancio.create(OrderRequest.class);
        OrderRequestDto orderRequestDto = Instancio.create(OrderRequestDto.class);
        OrderResponseDto errorDto = OrderResponseDto.builder().status(ERROR).build();
        OrderResponse expected = OrderResponse.builder().status(ERROR).build();

        when(modelMapperMock.map(orderRequest, OrderRequestDto.class)).thenReturn(orderRequestDto);
        when(ecommerceCheckoutClientMock.authorizeSale(orderRequestDto)).thenThrow(new RestClientException("Timeout"));
        when(modelMapperMock.map(errorDto, OrderResponse.class)).thenReturn(expected);

        OrderResponse returned = orderInvoicerOutPort.execute(orderRequest);

        assertEquals(ERROR, returned.getStatus());
    }
}
