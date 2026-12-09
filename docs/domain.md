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

## Glossário

- **OrderRequest:** dados do pedido recebido ou gerado, incluindo cliente, carrinho e pagamentos.
- **Order:** representação do processamento do pedido e dos dados da nota, status e motivo de erro.
- **OrderDocument:** representação persistida no MongoDB, pertencente à infraestrutura.
- **OrderCallbackRequest:** resultado da venda enviado pelo checkout, com status e dados de nota ou erro.
- **OrderBotRequest / Response:** entrada do bot e respostas reativas associadas a números de pedido.

## Processamento de pedido

```mermaid
stateDiagram-v2
    [*] --> CREATED : inicia processamento
    CREATED --> INVOICE_PENDING : checkout aceitou
    CREATED --> ERROR : erro esperado de faturamento
    INVOICE_PENDING --> INVOICED : callback PROCESSED
    INVOICE_PENDING --> ERROR : callback ERROR
    ERROR --> CREATED : novo processamento
```

O diagrama apresenta os fluxos principais, não uma máquina de estados restritiva: o código verifica especificamente se o registro mais recente está `INVOICED` antes de iniciar novo processamento. Não infira que todos os outros status são bloqueados ou que haja exclusão mútua entre consumidores concorrentes.

`OrderProcessorUseCaseImpl` consulta o pedido mais recente por número. Se estiver faturado, encerra sem chamar novamente o faturamento. Caso contrário, persiste `CREATED`, envia ao checkout e persiste `INVOICE_PENDING` quando a resposta não indica erro. `InvoiceNotIssuedException` e `DefaultOutPortException` tratadas no processamento resultam em `ERROR`; erros técnicos inesperados são propagados. A consulta inicial ocorre antes desse bloco de tratamento.

## Retorno do checkout

| Condição | Comportamento de `OrderCallbackProcessorUseCaseImpl` |
|---|---|
| Pedido inexistente | Ignora o callback; não persiste nem envia nota |
| Status diferente de `PROCESSED` ou `ERROR` | Ignora o callback, inclusive `IN_PROCESSING` |
| `PROCESSED` | Aplica dados da nota, muda para `INVOICED`, persiste e aciona envio de nota |
| `ERROR` | Aplica motivo e dados recebidos, muda para `ERROR` e persiste; não envia nota |

A entidade `Order.applyCallback` tem mapeamento de `IN_PROCESSING` para `INVOICE_PENDING`, mas o caso de uso atual filtra esse status antes de chamá-la. A atualização preserva `createdDate` da instância e altera `updatedDate`; os métodos de criação recebem explicitamente o instante do `WatchService`. O código atual não estabelece que callbacks duplicados sejam deduplicados: não prometa envio único de e-mail sem investigar e testar esse requisito.

## Consultas e fontes de referência

As consultas por número e por período usam portas reativas; a consulta por período passa por validação específica. Veja `ByOrderNumberOrderFinderUseCaseImpl`, `ByPeriodOrderFinderUseCaseImpl` e suas features para detalhes do contrato.

Referências principais:

- `core/src/main/java/br/com/alc/ecommerce/channel/core/domain/order/Order.java` e `OrderTest`.
- `OrderProcessorUseCaseImpl` e `OrderCallbackProcessorUseCaseImpl` em `core/.../port/input/impl/`, com os respectivos testes.
- `infrastructure/src/test/resources/features/process-order.feature` e `process-order-callback.feature` para resultados observáveis.

Ao mudar uma transição, avalie a entidade, os casos de uso, o adaptador de persistência, os dados enviados ao checkout e os cenários de aceitação. Use dados fictícios e relógio controlado.
