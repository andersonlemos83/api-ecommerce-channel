# Arquitetura C4 — `api-ecommerce-channel`

```mermaid
flowchart LR
    Client["Cliente / Bot"] -->|HTTP WebFlux| Controller["OrderController"]
    Controller --> Core["Módulo Core (Java Puro)"]
    Core -->|OutPort| Mongo["MongoDB (OrderDocument)"]
    Core -->|OutPort| Rabbit["RabbitMQ (order-generator / order / sale-callback)"]
    Core -->|OutPort + Retry + Redis| ViaCep["ViaCEP (@HttpExchange / RestClient)"]
    Core -->|OutPort + CircuitBreaker| Checkout["api-ecommerce-checkout (@HttpExchange / RestClient)"]
    Core -->|OutPort| Mail["SMTP / JavaMailSender"]
```

## Contexto e interfaces

O consumidor inicia a geração e consulta pedidos pela API. O serviço integra-se ao ViaCEP para endereços, ao `api-ecommerce-checkout` para autorização/faturamento, ao RabbitMQ para o processamento assíncrono e a um servidor SMTP para envio de nota. MongoDB guarda pedidos; Redis é usado no cache de consultas de endereço.

| Interface | Operação observável |
|---|---|
| `POST /order/start-bot` | Inicia a geração e produz respostas SSE (`201`) |
| `GET /order/{orderNumber}` | Consulta individual, resposta JSON reativa |
| `GET /order/paginated` | Consulta por período, resposta SSE reativa |
| Filas RabbitMQ | Geração de pedido, processamento e retorno do checkout |

Confira DTOs, validações e configurações no código antes de alterar contratos; o diagrama é uma visão simplificada, não especificação completa das integrações.

## Componentes e direção de dependência

```mermaid
flowchart LR
    HTTP[OrderController] --> Input[Adaptadores de entrada]
    Listener[Listeners RabbitMQ] --> Input
    Input --> UC[Casos de uso core]
    UC --> Service[Serviços e domínio core]
    UC --> Ports[Portas de saída core]
    Service --> Ports
    Ports -. implementadas por .-> Outputs[Adaptadores de saída]
    Outputs --> Mongo[(MongoDB)]
    Outputs --> Rabbit[RabbitMQ]
    Outputs --> Web[ViaCEP e checkout]
    Outputs --> SMTP[SMTP]
    Outputs --> Redis[(Redis)]
```

As setas entre os blocos representam colaboração em tempo de execução. As dependências de código apontam para o core: a infraestrutura implementa as interfaces de saída e conecta implementações por `BeanConfiguration`. Controllers e listeners não devem acessar diretamente repositórios ou clientes externos.

## Sequência resumida de processamento

```mermaid
sequenceDiagram
    participant R as RabbitMQ
    participant C as Channel
    participant M as MongoDB
    participant X as Checkout
    participant E as SMTP
    R->>C: pedido
    C->>M: consulta pedido mais recente
    C->>M: persiste CREATED
    C->>X: solicita autorização
    C->>M: persiste INVOICE_PENDING ou ERROR
    X-->>R: callback da venda
    R->>C: callback
    C->>M: aplica e persiste resultado
    opt resultado INVOICED
        C->>E: envia nota
    end
```

O fluxo mostrado é simplificado: o pedido já faturado interrompe o processamento, callbacks de status não aceito são ignorados e falhas podem interromper a sequência. Consulte `docs/domain.md` e os casos de uso para detalhes.
