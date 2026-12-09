package br.com.alc.ecommerce.channel.core.domain.order;

import br.com.alc.ecommerce.channel.core.domain.callback.OrderCallbackRequest;
import lombok.*;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Function;

import static br.com.alc.ecommerce.channel.core.domain.order.OrderStatus.*;

@Data
@Builder
@ToString
@NoArgsConstructor
@AllArgsConstructor
public final class Order implements Serializable {

    private String id;

    private OrderRequest orderRequest;
    private String invoiceKey;
    private String invoiceNumber;
    private LocalDateTime issuanceDate;
    private String invoiceBase64;

    private OrderStatus status;
    private String errorReason;
    private LocalDateTime createdDate;
    private LocalDateTime updatedDate;

    public static Order created(OrderRequest orderRequest, LocalDateTime now) {
        return baseBuilder(orderRequest, now)
                .status(CREATED)
                .errorReason(null)
                .build();
    }

    public static Order invoicePending(OrderRequest orderRequest, LocalDateTime now) {
        return baseBuilder(orderRequest, now)
                .status(INVOICE_PENDING)
                .errorReason(null)
                .build();
    }

    public static Order error(OrderRequest orderRequest, String errorReason, LocalDateTime now) {
        return baseBuilder(orderRequest, now)
                .status(ERROR)
                .errorReason(errorReason)
                .build();
    }

    private static OrderBuilder baseBuilder(OrderRequest orderRequest, LocalDateTime now) {
        return Order.builder()
                .orderRequest(orderRequest)
                .createdDate(now)
                .updatedDate(now);
    }

    public Order applyCallback(OrderCallbackRequest orderCallbackRequest, LocalDateTime now) {
        this.invoiceKey = orderCallbackRequest.getInvoiceKey();
        this.invoiceNumber = orderCallbackRequest.getInvoiceNumber();
        this.issuanceDate = orderCallbackRequest.getIssuanceDate();
        this.invoiceBase64 = orderCallbackRequest.getInvoiceBase64();
        this.status = resolveCallbackStatus(orderCallbackRequest.getStatus());
        this.errorReason = orderCallbackRequest.getErrorReason();
        this.updatedDate = now;
        return this;
    }

    private OrderStatus resolveCallbackStatus(SaleStatus saleStatus) {
        return switch (saleStatus) {
            case PROCESSED -> INVOICED;
            case ERROR -> ERROR;
            case IN_PROCESSING -> INVOICE_PENDING;
        };
    }

    public String fetchOrderNumber() {
        return fetchFromOrderRequest(OrderRequest::getOrderNumber);
    }

    public BigDecimal fetchTotalValue() {
        return fetchFromOrderRequest(OrderRequest::getTotalValue);
    }

    public String fetchCustomerEmail() {
        return fetchFromOrderRequest(OrderRequest::fetchCustomerEmail);
    }

    private <T> T fetchFromOrderRequest(Function<OrderRequest, T> extractor) {
        return Optional.ofNullable(orderRequest)
                .map(extractor)
                .orElse(null);
    }

    public boolean isInvoiced() {
        return INVOICED.equals(status);
    }
}
