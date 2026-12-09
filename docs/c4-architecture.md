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
