---
applyTo: "core/src/main/**,infrastructure/src/main/**"
---

# Instruções — Código de Produção e Arquitetura Hexagonal

Escopo exclusivo: código de produção (`src/main/**`) nos módulos `core` e `infrastructure`.

## 1. Arquitetura Hexagonal (Ports & Adapters)
O projeto separa regras de negócio da infraestrutura em 2 módulos Maven (Java 25 + Spring Boot 4.2.0):

| Módulo | Responsabilidade | Stack |
|---|---|---|
| `core` | Domínio, UseCases (`port/input`), OutPorts (`port/output`), Services e Exceções | **Java 25 puro** (Lombok, Jackson 3, Apache Commons, Log4j2, Datafaker, Reactor Core) |
| `infrastructure` | Adaptadores de entrada/saída, configurações Spring, DTOs, persistência e brokers | Spring Boot 4.2.0, **WebFlux**, **MongoDB**, **RabbitMQ**, **Redis**, **JavaMailSender**, RestClient (`@HttpExchange`), ModelMapper, Springdoc |

### Regra de Dependência
```text
infrastructure  ───▶  core
```
- O `core` **nunca** conhece Spring (`org.springframework.*`), JPA (`jakarta.persistence.*`), brokers ou classes de `infrastructure.*`. `ArchitectureTest` verifica Spring, JPA e o pacote de infraestrutura e está registrado em `UnitTests` / `AllTests`.
- UseCases e Services do `core` **não levam `@Service`/`@Component`**: eles são registrados manualmente em `BeanConfiguration` com `@Lazy @Bean`.

## 2. Mapa de Pacotes e Fluxos
### `core` (`br.com.alc.ecommerce.channel.core`)
- `domain/`: Modelos de domínio puros (`order/`, `address/`, `bot/`, `callback/`, `customerinvoice/`, `finder/`, `generator/`). `Order` contém factory methods de estado (`Order.created(...)`, `Order.invoicePending(...)`, `Order.error(...)`, `order.applyCallback(...)`) e predicados (`isInvoiced()`).
- `port/input/` + `impl/`: Interfaces `*UseCase` e implementações `public final class *UseCaseImpl` (`OrderNumberGeneratorUseCase`, `OrderGeneratorUseCase`, `OrderProcessorUseCase`, `OrderCallbackProcessorUseCase`, `ByOrderNumberOrderFinderUseCase`, `ByPeriodOrderFinderUseCase`).
- `port/output/`: Contratos `*OutPort` (`AddressFinderOutPort`, `ByOrderNumberOrderFinderOutPort`, `ByPeriodOrderFinderFinderOutPort`, `CustomerInvoiceSenderOutPort`, `MostRecentOrderFinderOutPort`, `OrderInserterOutPort`, `OrderIntegratorOutPort`, `OrderInvoicerOutPort`, `OrderNumberIntegratorOutPort`).
- `service/`: Serviços de domínio (`CustomerInvoiceSenderService`, `OrderGeneratorService`, `OrderNumberGeneratorService`, `ZipCodeGeneratorService`, `ByPeriodOrderFinderValidatorService`, `WatchService`).
- `exception/`: Exceções de domínio/integração (`DefaultOutPortException`, `InvoiceNotIssuedException`, `OrderNotFoundException`, `PeriodInvalidException`, `ZipCodeNotFoundException`).
- `util/`: `ObjectMapperUtil`, `DateUtil`.

### `infrastructure` (`br.com.alc.ecommerce.channel.infrastructure`)
- **Fluxo REST reativo:** `web/controller/OrderController` (`@Valid`) → `adapter/input/*InAdapter` (converte DTO ↔ Domain com `ModelMapper`) → `*UseCase` → `adapter/output/*OutPortImpl` → `OrderReactiveRepository` / `MessagingProducer`.
- **Fluxo assíncrono:** `messaging/listener/` (`OrderGeneratorListener`, `OrderListener`, `OrderCallbackListener`) → `adapter/input/*InAdapter` → `*UseCase` → `OutPort`s (`persistence/`, `client/ViaCepClient`, `client/EcommerceCheckoutClient`, `email/CustomerInvoiceEmailSender`, `MessagingProducer`).
- `configuration/`: `BeanConfiguration`, `CacheConfiguration` (Redis), `ClientConfiguration` (`@HttpExchange` + `RestClient` HTTP/1.1), `MongoConfiguration` (conversores `BigInteger` ↔ `String`), `RetryConfiguration` (`Resilience4j`), `MonitoringConfiguration`, `InfoConfiguration` e `RabbitConfiguration` (`@EnableRabbit`).
- `dto/`: DTOs anotados com `@Schema` (OpenAPI) e Jakarta Validation (`@NotNull`, `@Min`, `@Max`, `@Valid`).
- `web/handler/EcommerceChannelExceptionHandler`: `@ControllerAdvice` padronizando erros de validação e domínio.

## 3. Clientes HTTP Nativos (`@HttpExchange`) & Resiliência
- **Proibido OpenFeign e `spring-retry`:**
  - `ViaCepClient` e `EcommerceCheckoutClient` usam `@HttpExchange`, `@GetExchange` / `@PostExchange`.
  - Beans registrados em `ClientConfiguration` via `HttpServiceProxyFactory` + `RestClientAdapter` com `JdkClientHttpRequestFactory` forçando **`HttpClient.Version.HTTP_1_1`**.
  - `EcommerceCheckoutClient` usa `@CircuitBreaker(name = "ecommerce-checkout-circuitbreaker")`.
  - `AddressFinderOutPortImpl` usa `io.github.resilience4j.retry.Retry` (`RetryConfiguration`) via `retry.executeSupplier(...)` e encapsula `RestClientResponseException` em `DefaultOutPortException`.
  - `OrderInvoicerOutPortImpl` trata `HttpClientErrorException.BadRequest` lançando `DefaultOutPortException` e `RestClientException` retornando `SaleStatus.ERROR`.

## 4. Regras de Domínio, Erros e Resiliência
- **Estados e Idempotência (`OrderProcessorUseCaseImpl` — Golden Example):**
  - `INVOICED`: não reprocessa; encerra imediatamente.
  - `ERROR` ou inexistente: persiste `CREATED`, chama `OrderInvoicerOutPort` e persiste `INVOICE_PENDING` (ou `ERROR` em falha de negócio/integração).
- **Erros de negócio/integração vs erros técnicos:**
  - Erros esperados (`InvoiceNotIssuedException`, `DefaultOutPortException`) são capturados no UseCase e gravam `Order.error(...)`.
  - Erros técnicos inesperados (`Exception`) são logados e **relançados**.
- **Erros HTTP de validação (`EcommerceChannelExceptionHandler`):**
  - Formato obrigatório: `"O campo <field> <defaultMessage>"`, ordenado alfabeticamente, sem duplicatas, unido por `", "` e finalizado com `"."` em `ErrorResponseDto`.
- **Tempo determinístico:** Nunca chame `LocalDateTime.now()` em regras de negócio — injete `WatchService` (`watchService.nowLocalDateTime()`).

## 5. Convenções de Código e Qualidade (Java 25 + SonarCloud)
- **Lombok:** Prefira `@AllArgsConstructor` (injeção por construtor), `@Builder`, `@Data`, `@NoArgsConstructor`, `@Log4j2`. Evite injeção de campo (`@Autowired` em atributo).
- **Jackson 3:** Use `tools.jackson.databind.*` para `ObjectMapper`, `JsonMapper`, `ValueDeserializer`, `@JsonDeserialize`; anotações de serialização (`@JsonInclude`, `@JsonFormat`) continuam em `com.fasterxml.jackson.annotation.*`.
- **Logs:** nunca serialize objetos completos que possam conter dados pessoais ou sensíveis de pagamento. Registre apenas dados necessários e seguros.
- **Regras SonarCloud:**
  - `java:S7467`: Use `catch (Exception _)` para parâmetros de exceção não utilizados.
  - `java:S1612`: Substitua lambdas simples por method references.
  - `java:S1128`: Remova imports não utilizados.
  - Classes `impl` de UseCases devem ser `public final class`.

## 6. Regras Invioláveis (NUNCA faça)
1. **Nunca** importe `org.springframework.*`, `jakarta.persistence.*` ou `infrastructure.*` dentro de `core`.
2. **Nunca** acesse `OrderRepository`, `OrderReactiveRepository`, `RabbitTemplate` ou `RestClient` direto de um `Controller`, `Listener` ou `UseCase` — passe sempre pelos `InAdapter`s e `OutPort`s.
3. **Nunca** exponha documentos MongoDB (`OrderDocument`) ou DTOs de infraestrutura na assinatura de interfaces do `core`.
4. **Nunca** use `LocalDateTime.now()` no `core` (use `WatchService`).
5. **Nunca** logue dados sensíveis de pagamento (PAN, CVV, tokens) nem commite `.env` ou credenciais literais em `.yml`.

## 7. Checklist — Nova Feature / UseCase
1. Defina/atualize domínio, exceções, `OutPort` e `UseCase` no `core` (Java puro) usando `OrderProcessorUseCaseImpl` como referência.
2. Registre os novos beans do `core` (`@Lazy @Bean`) em `BeanConfiguration` na `infrastructure`.
3. Implemente `InAdapter`, `OutPortImpl`, DTOs e endpoints/listeners na `infrastructure`.
4. Valide com `mvn -B -pl core verify` (ArchUnit + testes unitários) antes de rodar `infrastructure`.
