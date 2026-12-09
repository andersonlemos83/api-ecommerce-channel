package br.com.alc.ecommerce.channel.core.domain.order;

import br.com.alc.ecommerce.channel.core.domain.callback.OrderCallbackRequest;
import org.instancio.Instancio;
import org.instancio.Select;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static br.com.alc.ecommerce.channel.core.domain.order.OrderStatus.*;
import static org.junit.jupiter.api.Assertions.*;

@SuppressWarnings("java:S5786") // Public required for JUnit test suite
@ExtendWith(MockitoExtension.class)
public class OrderTest {

    @Test
    void whenExecutingFetchMethodsWithOrderRequestThenShouldReturnExpectedValues() {
        Order order = Instancio.of(Order.class)
                .set(Select.field("status"), INVOICED)
                .create();

        assertEquals(order.getOrderRequest().getOrderNumber(), order.fetchOrderNumber());
        assertEquals(order.getOrderRequest().getTotalValue(), order.fetchTotalValue());
        assertEquals(order.getOrderRequest().getCustomer().getEmail(), order.fetchCustomerEmail());
        assertTrue(order.isInvoiced());
    }

    @Test
    void whenExecutingFetchMethodsWithoutOrderRequestThenShouldReturnNull() {
        Order order = Order.builder().status(CREATED).build();

        assertNull(order.fetchOrderNumber());
        assertNull(order.fetchTotalValue());
        assertNull(order.fetchCustomerEmail());
        assertFalse(order.isInvoiced());
    }

    @Test
    void whenCreatingOrderTransitionsThenShouldPopulateStatusAndTimestampsOnce() {
        OrderRequest orderRequest = Instancio.create(OrderRequest.class);
        LocalDateTime now = LocalDateTime.of(2025, 1, 30, 13, 45, 1);

        Order created = Order.created(orderRequest, now);
        assertEquals(CREATED, created.getStatus());
        assertNull(created.getErrorReason());
        assertEquals(now, created.getCreatedDate());
        assertEquals(now, created.getUpdatedDate());

        Order pending = Order.invoicePending(orderRequest, now);
        assertEquals(INVOICE_PENDING, pending.getStatus());
        assertNull(pending.getErrorReason());
        assertEquals(now, pending.getCreatedDate());
        assertEquals(now, pending.getUpdatedDate());

        Order error = Order.error(orderRequest, "Falha de validação", now);
        assertEquals(ERROR, error.getStatus());
        assertEquals("Falha de validação", error.getErrorReason());
        assertEquals(now, error.getCreatedDate());
        assertEquals(now, error.getUpdatedDate());
    }

    @Test
    void whenApplyingCallbackForAllSaleStatusesThenShouldTransitionToExpectedOrderStatus() {
        LocalDateTime createdAt = LocalDateTime.of(2025, 1, 30, 13, 45, 0);
        LocalDateTime updatedAt = LocalDateTime.of(2025, 1, 30, 13, 49, 30);
        Order order = Order.invoicePending(Instancio.create(OrderRequest.class), createdAt);

        OrderCallbackRequest processedCallback = Instancio.of(OrderCallbackRequest.class)
                .set(Select.field("status"), SaleStatus.PROCESSED)
                .create();
        order.applyCallback(processedCallback, updatedAt);
        assertEquals(INVOICED, order.getStatus());
        assertEquals(processedCallback.getInvoiceKey(), order.getInvoiceKey());
        assertEquals(processedCallback.getInvoiceNumber(), order.getInvoiceNumber());
        assertEquals(processedCallback.getIssuanceDate(), order.getIssuanceDate());
        assertEquals(processedCallback.getInvoiceBase64(), order.getInvoiceBase64());
        assertEquals(createdAt, order.getCreatedDate());
        assertEquals(updatedAt, order.getUpdatedDate());

        OrderCallbackRequest errorCallback = Instancio.of(OrderCallbackRequest.class)
                .set(Select.field("status"), SaleStatus.ERROR)
                .create();
        order.applyCallback(errorCallback, updatedAt);
        assertEquals(ERROR, order.getStatus());
        assertEquals(errorCallback.getErrorReason(), order.getErrorReason());

        OrderCallbackRequest processingCallback = Instancio.of(OrderCallbackRequest.class)
                .set(Select.field("status"), SaleStatus.IN_PROCESSING)
                .create();
        order.applyCallback(processingCallback, updatedAt);
        assertEquals(INVOICE_PENDING, order.getStatus());
    }
}
