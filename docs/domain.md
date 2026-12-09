# Domínio — `api-ecommerce-channel`

## Entidade Principal: `Order`

- **Estados (`OrderStatus`):** `CREATED` → `INVOICE_PENDING` → `INVOICED` | `ERROR`.
- **Transições de estado:** Encapsuladas na própria entidade `Order` (`Order.created(...)`, `Order.invoicePending(...)`, `Order.error(...)`, `order.applyCallback(...)`).
- **Relógio:** Toda captura de data/hora passa por `WatchService` (`RealWatchService` usa `LocalDateTime.now(ZoneId.systemDefault())`).

## Casos de Uso (`core/port/input`)

1. `OrderNumberGeneratorUseCase`: Gera números de pedido em `Flux<OrderBotResponse>` e publica na fila `order-generator-queue`.
2. `OrderGeneratorUseCase`: Gera `ZipCode`, consulta endereço (`AddressFinderOutPort` com cache Redis e `Retry` Resilience4j), monta `OrderRequest` aleatório e publica na `order-queue`.
3. `OrderProcessorUseCase`: Verifica idempotência (`isInvoiced()`), persiste `CREATED`, chama faturamento (`OrderInvoicerOutPort` → `/authorize-sale`) e persiste `INVOICE_PENDING` ou `ERROR` (relançando exceções técnicas inesperadas).
4. `OrderCallbackProcessorUseCase`: Recebe retorno da venda (`PROCESSED` / `ERROR`), atualiza `Order` via `applyCallback(...)` e envia NF-e por e-mail (`CustomerInvoiceSenderService`) quando `INVOICED`.
5. `ByOrderNumberOrderFinderUseCase` e `ByPeriodOrderFinderUseCase`: Consultas reativas no MongoDB com validação de período (`PeriodInvalidException`).
