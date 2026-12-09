---
applyTo: "core/src/main/**,infrastructure/src/main/**"
---
# Código de produção e arquitetura

## Limites e módulos

O projeto usa Java 25 e Spring Boot 4.2. `core` contém domínio, casos de uso e portas; `infrastructure` contém adaptadores, configuração Spring e integrações. A dependência aponta da infraestrutura para o core. Preserve essas fronteiras ao criar funcionalidades; não exponha DTOs, documentos MongoDB ou objetos Spring nos contratos do core.

`ArchitectureTest` está registrado em `core/UnitTests` e proíbe dependências das classes de produção do core de Spring, JPA e do pacote de infraestrutura. Não conclua que ele verifica todos os bancos ou brokers: confira também dependências Maven e imports.

## Fluxos principais

- `OrderController`: `POST /order/start-bot` produz SSE, `GET /order/{orderNumber}` retorna JSON e `GET /order/paginated` produz SSE. Os métodos delegam a adaptadores de entrada.
- `OrderNumberGeneratorUseCase` gera números; `OrderGeneratorUseCase` gera pedidos. `OrderGeneratorListener` e `OrderListener` consomem RabbitMQ e delegam aos adaptadores.
- `OrderProcessorUseCase` trata a persistência e o envio para o checkout. `OrderCallbackListener` encaminha o retorno a `OrderCallbackProcessorUseCase`; o fluxo pode enviar nota fiscal por e-mail.
- As consultas usam `OrderRepository` e `OrderReactiveRepository` para MongoDB. Preserve contratos reativos `Flux` e `Mono`; evite bloquear ou fazer `subscribe()` internamente sem necessidade comprovada.
- `ViaCepClient` e `EcommerceCheckoutClient` usam `@HttpExchange`, configurado em `ClientConfiguration`. Redis, retry e circuit breaker pertencem à infraestrutura; consulte as implementações antes de alterar suas políticas.

## Regras de implementação

- Leia `docs/domain.md`, o caso de uso e os testes relevantes antes de alterar estados ou efeitos. Não suponha que uma leitura de status garanta exclusão mútua em concorrência.
- Encapsule transições e comportamento coeso em `Order`; evite lógica de domínio em DTOs, controllers e adaptadores. Prefira Simple Design e responsabilidades claras.
- Use `WatchService` para tempo de negócio e relógio virtual ou mocks nos testes. Não chame `LocalDateTime.now()` em regras de negócio.
- Preserve a distinção entre falhas esperadas e erros técnicos; não capture exceções para silenciar falhas ou retornar sucesso.
- Use injeção por construtor e `BeanConfiguration` para conectar o core. Use Jackson 3 `tools.jackson.databind`; anotações como `@JsonProperty` permanecem em `com.fasterxml.jackson.annotation`.
- Não exponha credenciais, dados pessoais ou dados sensíveis de pagamento em logs. Não serialize payloads completos quando puderem contê-los.
- Para comportamento observável comece pelo teste de aceitação, complemente com testes unitários e valide com os comandos de `AGENTS.md`.
