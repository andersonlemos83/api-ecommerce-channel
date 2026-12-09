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

## Estrutura dos pacotes

| Área | Onde procurar | Papel |
|---|---|---|
| Domínio | `core/.../domain/` | `Order`, pedidos, callback, bot, consulta e respostas de integrações |
| Entrada | `core/.../port/input/` e `impl/` | Interfaces de casos de uso e sua orquestração |
| Saída | `core/.../port/output/` | Contratos implementados pelos adaptadores externos |
| Serviços | `core/.../service/` | Geração, validação, relógio e envio de nota |
| Composição | `infrastructure/.../configuration/BeanConfiguration.java` | Criação dos serviços e casos de uso puros |
| Borda | `infrastructure/.../web/`, `messaging/listener/`, `adapter/input/` | Entrada HTTP e mensagens, conversão entre DTOs e domínio |
| Integração | `infrastructure/.../adapter/output/`, `client/`, `persistence/`, `email/` | Implementação das portas, acesso externo e armazenamento |

Pacote base: `br.com.alc.ecommerce.channel`. Os diretórios Java usam esse pacote dentro de cada módulo. `core` é isolado de frameworks de infraestrutura, mas utiliza Reactor em contratos reativos e bibliotecas como Lombok: não confunda isolamento arquitetural com ausência total de bibliotecas.

## Encadeamento das operações

1. **Início do bot:** `OrderController.startOrderBot` → `OrderNumberGeneratorInAdapter` → `OrderNumberGeneratorUseCase` → `OrderNumberIntegratorOutPort`. A resposta é um `Flux<OrderBotResponseDto>`, com status HTTP `201` e mídia `text/event-stream`.
2. **Geração:** `OrderGeneratorListener` → `OrderGeneratorInAdapter` → `OrderGeneratorUseCase`. O caso de uso usa geração de CEP, busca de endereço e geração do pedido antes de enviá-lo pela porta correspondente.
3. **Processamento:** `OrderListener` → `OrderProcessorInAdapter` → `OrderProcessorUseCase`. O caso de uso consulta o pedido mais recente, persiste versões e chama a porta de faturamento.
4. **Callback:** `OrderCallbackListener` → `OrderCallbackProcessorInAdapter` → `OrderCallbackProcessorUseCase`. O retorno do checkout atualiza o pedido e, quando faturado, aciona o serviço de envio de nota.
5. **Consultas:** `OrderController` delega aos adaptadores por número ou por período; estes usam as portas de entrada e saída correspondentes. Por número a resposta é `Mono`, e por período é `Flux`.

Ao mudar um contrato, percorra a cadeia completa: DTO e validação na borda, mapeamento no adaptador, porta de entrada, regra de negócio, porta de saída e implementação. Não acrescente camadas quando a alteração não precisar delas. Teste assinaturas reativas por seus sinais e efeitos após inscrição.

## Processamento e callbacks: condições importantes

- `OrderProcessorUseCaseImpl` consulta o pedido mais recente **antes** do bloco de tratamento de erro. Um pedido já `INVOICED` é ignorado; outros casos seguem para processamento.
- O fluxo de processamento persiste `CREATED`, chama `OrderInvoicerOutPort` e, quando a resposta não indica erro, persiste `INVOICE_PENDING`.
- `InvoiceNotIssuedException` e `DefaultOutPortException` no bloco de processamento produzem `Order.error(...)`. Falhas técnicas inesperadas são relançadas. Isso não significa que todos os erros de rede sejam necessariamente técnicos: verifique como o adaptador os traduz.
- O callback é ignorado se o pedido não existir ou se o status não for `PROCESSED` nem `ERROR`. Para os aceitos, a entidade aplica os dados, o pedido é persistido e o e-mail é acionado se o resultado for `INVOICED`.
- `Order.applyCallback` também sabe mapear `IN_PROCESSING` para `INVOICE_PENDING`, mas o caso de uso filtra esse status antes de invocá-lo. Não descreva esse mapeamento interno como um efeito do fluxo de callback atual.
- Uma consulta seguida de inserção não constitui garantia atômica de idempotência. Ao trabalhar em concorrência, avalie mecanismo de persistência, broker e testes específicos.

## Mudanças por fronteira

### Entrada HTTP e mensagens
- Coloque `@Valid` e restrições Jakarta nos DTOs de entrada apropriados; preserve o formato de erro de `EcommerceChannelExceptionHandler` e os códigos e tipos de mídia existentes.
- Controllers e listeners devem delegar aos adaptadores; não acessem MongoDB, RabbitTemplate ou clientes HTTP diretamente.
- Não misture entidades persistidas e DTOs externos com tipos do core. Use `ModelMapper` conforme a composição existente e confira mapeamentos explícitos e testes de serialização.
- Não confunda o `201` do início do bot com confirmação de que todos os pedidos foram faturados; a saída é reativa e o processamento posterior é assíncrono.

### Persistência e serviços externos
- `OrderInserterOutPort` e `MostRecentOrderFinderOutPort` isolam a persistência de estados. Consulte o adaptador e o repositório antes de alterar identidade, ordenação ou histórico dos documentos.
- `AddressFinderOutPortImpl` usa cache e `Retry` Resilience4j em torno da chamada ao ViaCEP; `RetryConfiguration` configura atualmente três tentativas com intervalo de um segundo. Ao alterar essa política, cubra tentativas e exceções observáveis.
- `ClientConfiguration` configura os clientes declarativos usando `RestClient` e HTTP/1.1. Não substitua a configuração por Feign ou altere o protocolo sem verificar compatibilidade com os testes e integrações.
- Trate `RestClientResponseException` na fronteira conforme o adaptador existente; preserve o significado de `DefaultOutPortException` para os casos de uso. Nunca registre corpo de erro externo sem verificar se contém segredos.
- Use `WatchService` para capturar tempo, evitando diferenças entre asserções e o relógio do ambiente. Para novas transições, defina explicitamente se timestamps de criação e atualização devem ser preservados ou substituídos.

## Revisão rápida antes de entregar

1. A regra de negócio está no core e as dependências apontam para dentro?
2. A alteração preserva contratos HTTP, mensagens, estados e erros relevantes? Há cenário de aceitação para comportamento externo novo?
3. Os testes usam relógio, geradores e integrações controlados? Novos testes estão em suites?
4. Alguma serialização ou log pode revelar cartão, token, documento pessoal, endereço ou credencial? O projeto contém logs legados de objetos completos; não os replique.
5. Os relatórios e o resultado do build sustentam o que será comunicado? Falhas anteriores e alterações do usuário devem ser identificadas, não removidas.
