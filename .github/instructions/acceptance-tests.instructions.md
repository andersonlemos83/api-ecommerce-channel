---
applyTo: "**/cucumber/**,**/testcontainers/**,**/helper/fixture/**,**/helper/manager/**,**/client/stub/**,**/*.feature"
---

# Instruções — Testes de Aceitação (Cucumber + Spring Boot + Testcontainers)

Escopo exclusivo: testes de aceitação do módulo `infrastructure`.

## 1. Arquitetura do Módulo
O módulo `infrastructure` executa testes de aceitação ponta a ponta com containers reais e stubs HTTP/SMTP:

| Aspecto | Configuração no `infrastructure` |
|---|---|
| Banco / Manager | MongoDB (`MongoDbManager` / `ContainerManagerMongoDB`, replica set nativo) |
| Mensageria / Manager | RabbitMQ (`RabbitMqManager` / `ContainerManagerRabbitMQ`) |
| Cache / HTTP Stub | Redis (`RedisManager` / `ContainerManagerRedis`) + WireMock (`:9090`) |
| E-mail / SMTP | GreenMail (`GreenMailConfig` / `EmailVerifier`) |
| Filas | `order-generator-queue`, `order-queue`, `sale-callback-queue` |

## 2. Anatomia do Pacote `cucumber/`
Base: `infrastructure/src/test/java/br/com/alc/ecommerce/channel/infrastructure/cucumber/`
- `RunCucumberTest`: Suite JUnit Platform (`@Suite`, `@IncludeEngines("cucumber")`, `cucumber.properties`).
- `SpringContextStepDefs`: `@CucumberContextConfiguration`, `@SpringBootTest(webEnvironment = RANDOM_PORT)`, `@AutoConfigureWebTestClient`, `@ActiveProfiles("test")`.
  - Inicia os containers em paralelo dentro de `@DynamicPropertySource static void containerProperties(DynamicPropertyRegistry)` e chama `registerProperties(registry)` em cada manager.
  - Define `@DefaultParameterTransformer` / `@DefaultDataTableEntryTransformer` / `@DefaultDataTableCellTransformer` usando `ObjectMapperHelper.getInstance()` (Jackson 3: `tools.jackson.databind.*`).
  - Converte a string literal `"<empty>"` para `""`; célula em branco vira `null`.
  - `@Before` chama `super.initializeContext()`.
- `stepdefs/StepDefs`: Classe base herdada por todos os `*StepDefs`. Mantém o estado do cenário em `protected static TransitionDataTable transitionDataTable` e injeta `EnvironmentConfigurator`.
- `configurator/EnvironmentConfigurator`: Executado antes de **cada** cenário (`initializeContext()`):
  1. Dropa coleções no MongoDB (`mongoDbManager.cleanDatabase()`).
  2. Desabilita todos os listeners do RabbitMQ e limpa as filas (`order-generator-queue`, `order-queue`, `sale-callback-queue`).
  3. Limpa o cache Redis, executa `wireMockServer.resetAll()` e `greenMail.purgeEmailFromAllMailboxes()`.
- `feature/`: Ações de entrada (`StartOrderBotFeature`, `FindOrderByOrderNumberFeature`, `FindOrdersByPeriodFeature` via `WebTestClientFactory`; `ProcessOrderFeature`, `ProcessOrderGenerationFeature`, `ProcessOrderCallbackFeature` via `RabbitMqManager`).
- `context/OrderDocumentContext`: Pré-popula `OrderDocument` via `OrderRepositoryHelper`.
- `datatable/`: POJOs de entrada/saída Gherkin (`@Data @Builder @NoArgsConstructor @AllArgsConstructor`).
- `verifier/`: Asserções finais com `Awaitility` (`OrderDocumentVerifier`, `MessagingVerifier`, `EmailVerifier`, `EcommerceCheckoutClientVerifier`, `ErrorResponseVerifier`, `OrderBotResponseVerifier`, `OrderFinderResponseVerifier`).
- `client/stub/`: `ViaCepClientStub` e `EcommerceCheckoutClientStub` configuram stubs no `WireMockServer`.

## 3. Catálogo de Steps Reutilizáveis (`# language: pt`)
Reutilize os steps existentes antes de criar novos. Arquivos ficam em `infrastructure/src/test/resources/features/` (`start-order-bot.feature`, `find-order-by-order-number.feature`, `find-orders-by-period.feature`, `process-order.feature`, `process-order-generation.feature`, `process-order-callback.feature`).

**Cenario de Fundo (obrigatório para datas determinísticas via `VirtualWatchService`):**
- `Dado que o sistema seja executado na seguinte data e hora` (`Year | Month | Day | Hour | Minute | Second`)

**Dado / E (Setup):**
- `Dado que seja informado os dados de Order Bot Request` (`Order Quantity`)
- `Dado que seja informado os dados de Order Finder Request` (`Start Period Date | End Period Date | Page Number | Page Size`)
- `Dado que seja informado os dados de Order Generator Request` (`Order Number`)
- `Dado que seja informado os dados de Order Request` (`Channel Code | Company Code | Store Code | Pos | Order Number | Total Value | Freight Value`)
- `Dado que seja informado os dados de Order Callback Request` (`Order Number | Invoice Key | Invoice Number | Issuance Date | Invoice Base64 | Status | Error Reason`)
- `E que seja informado os dados de Customer` / `Shopping Cart Item` / `Payment`
- `E que existam as Order Document cadastradas` (`Json`) ou `E que existam "<qty>" Order Document cadastradas`
- `E que existam os seguintes responses disponiveis no endpoint findByZipCode` (`Key | Status | Response`)
- `E que existam os seguintes responses disponiveis no endpoint authorize-sale` (`Status | Response`)

**Quando (Execução):**
- `Quando iniciar bot de pedidos`
- `Quando consultar pedido por order number "<orderNumber>"`
- `Quando consultar pedidos por periodo`
- `Quando processar pedido`
- `Quando processar geracao pedido`
- `Quando processar callback pedido`

**Entao / E (Verificação):**
- `Entao deveria receber "<qty>" Order Bot Response`
- `Entao deveria receber os dados de Full Order Finder Response` (`Json`)
- `Entao deveria receber os dados de Half Order Finder Response` / `Entao nao deveria receber nenhum Half Order Finder Response` / `Entao deveria receber "<qty>" Half Order Finder Response`
- `Entao deveria receber os dados de Error Response` (`Http Status | Message`)
- `Entao deveria existir as seguintes Order Document na base` (`Json`) / `E nao deveria existir nenhum Order Document na base`
- `E deveria enviar para o endpoint authorize-sale os requests esperados` (`Request`) / `E nao deveria enviar nenhum request para o endpoint authorize-sale`
- `E deveria publicar o JSON esperado na fila` / `E nao deveria publicar nenhum JSON na fila` / `E deveria publicar a quantidade esperada de mensagens na fila`
- `E deveria enviar os e-mails esperados` / `E nao deveria enviar nenhum e-mail`

## 4. Fixtures e `JsonFixture`
Arquivos em `infrastructure/src/test/resources/fixtures/`:
- `JsonRequestDataTable.getRequest()`, `JsonResponseDataTable.getResponse()`, `DocumentDataTable.getJson()` e campos de `EmailDataTable` carregam automaticamente qualquer valor que comece com `/fixtures/` via `ResourceFixture`.
- **Atenção:** `MessagingVerifier` busca o JSON esperado em `JsonFixture.oneJson(MessagingDataTable)`. Ao criar um cenário com novo `Order Number`/`Json Key`:
  1. Crie o JSON esperado em `infrastructure/src/test/resources/fixtures/`.
  2. Registre a entrada no bloco `static` de `JsonFixture`.

## 5. Regras Invioláveis (NUNCA faça)
1. **Nunca** fixe portas de host (`setPortBindings`) em Testcontainers; use `withExposedPorts(...)` e publique host/porta/URL em `registerProperties(DynamicPropertyRegistry)`.
2. **Nunca** adicione `@AfterAll` chamando `stop()` nos containers; deixe o Ryuk gerenciar o ciclo de vida ao encerrar a JVM.
3. **Nunca** engula exceções em `AbstractContainerManager.start()`; sempre relance `IllegalStateException`.
4. **Nunca** use `Thread.sleep` em testes; use `Awaitility` (`atMost` + `pollInterval` + `untilAsserted`).
5. **Nunca** use assertions do JUnit 4 (`org.junit.Assert.*`) — use JUnit Jupiter (`org.junit.jupiter.api.Assertions.*`, regra Sonar `java:S8715`).
6. **Nunca** deixe parâmetro de exceção sem uso nomeado: use `catch (Exception _)` (`java:S7467`).
7. **Nunca** substitua method reference por lambda simples (`java:S1612`).
8. **Nunca** use dados reais de cartão, CPF/CNPJ reais ou credenciais em `.feature` ou `fixtures/`.
9. **Nunca** remova o reset de ambiente do `@Before`; cenários devem ser 100% isolados e independentes de ordem.

## 6. Checklist — Novo Cenário de Aceitação
1. Escolha um `Order Number` único.
2. Adicione o cenário no `.feature` correspondente em `infrastructure/src/test/resources/features/`.
3. Crie os arquivos em `infrastructure/src/test/resources/fixtures/` e registre em `JsonFixture.java` (se validar publicação em fila).
4. Se precisar de novos steps: herde de `StepDefs`, use `@AllArgsConstructor` para injeção Spring, anote com `io.cucumber.java.pt.*`, delegue lógica para `feature/` ou `verifier/`.
5. Rode a suíte de aceitação e confirme 0 falhas.

## 7. Execução (PowerShell / Bash)
> **PowerShell:** Sempre coloque flags `-D` com ponto entre aspas. Requer Docker e JDK 25.

```powershell
# infrastructure (MongoDB + RabbitMQ + Redis + WireMock + GreenMail)
mvn -B -pl infrastructure test "-Dtest=RunCucumberTest" "-Dmaven.test.redirectTestOutputToFile=true"
```

Logs completos: `infrastructure/target/surefire-reports/io.cucumber.junit.platform.engine.CucumberTestEngine-output.txt`.
Relatório HTML: `infrastructure/target/cucumber-reports/cucumber-report.html`.
