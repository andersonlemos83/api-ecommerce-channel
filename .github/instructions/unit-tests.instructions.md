---
applyTo: "core/src/test/**/*.java,infrastructure/src/test/**/*Test.java,infrastructure/src/test/**/*Tests.java"
---

# Instruções — Testes Unitários (JUnit 6 + Mockito + Instancio + ArchUnit)

Escopo exclusivo: testes unitários e de arquitetura nos módulos `core` e `infrastructure`. Para testes de aceitação (Cucumber/Testcontainers/WireMock), siga `acceptance-tests.instructions.md`.

## 1. Descoberta de Testes pelo Maven Surefire (REGRA CRÍTICA)
Os dois módulos configuram `maven-surefire-plugin` com:
```xml
<includes>
    <include>**/*AllTests*.java</include>
</includes>
```
**Consequência:** Um novo arquivo `*Test.java` **NÃO será executado** no `mvn test` nem contabilizado no JaCoCo/SonarCloud se não for registrado na hierarquia de Suites (`@Suite` + `@SelectClasses`)!

### Hierarquia de Suites por Módulo
- **`core`:**
  - `AllTests` → `UnitTests` →
    - `ArchitectureTest`
    - `domain/AllDomainUnitTests`
    - `exception/AllExceptionUnitTests`
    - `port/input/AllInputPortUnitTests`
    - `service/AllServiceUnitTests`
    - `util/AllUtilUnitTests`
  - *(Ao criar testes em um novo pacote no `core`, crie uma suite `All<Pacote>UnitTests` e registre-a em `UnitTests`, ou adicione a classe diretamente em `UnitTests`.)*
- **`infrastructure`:**
  - `AllTests` →
    1. `BeforeTests` (`StaticContextTest` — ajusta `TimeZone` default para `America/Fortaleza`; **nunca altere a ordem**)
    2. `UnitTests` (registra todos os testes unitários do módulo: `BeanConfigurationTest`, `ErrorResponseDtoTest`, `OrderInvoicerOutPortImplTest`, `CustomerInvoiceEmailSenderImplTest`, `MessagingProducerImplTest`, `OrderControllerTest`)
    3. `RunCucumberTest` (aceitação)

**Por que as classes de teste são `public`:** Como as Suites `@SelectClasses` ficam em pacotes superiores, toda classe `*Test` precisa ser `public` e anotada com:
```java
@SuppressWarnings("java:S5786") // Public required for JUnit test suite
```
Classes `@Suite` devem usar `@SuppressWarnings("squid:S2187")`.

## 2. Stack e Convenções de Escrita
- **JDK:** Java 25 (ver `.sdkmanrc`).
- **Assertions:** Exclusivamente JUnit Jupiter (`org.junit.jupiter.api.Assertions.*`: `assertEquals`, `assertNull`, `assertTrue`, `assertFalse`, `assertThrows`).
- **Mocks:** `@ExtendWith(MockitoExtension.class)` + `@InjectMocks` no SUT + `@Mock` nas dependências com sufixo `Mock` (ex.: `orderInserterOutPortMock`, `rabbitTemplateMock`, `ecommerceCheckoutClientMock`).
- **Instanciação direta:** Para classes sem dependências externas ou com parâmetros simples (ex.: `ByPeriodOrderFinderValidatorServiceImpl`, `CustomerInvoiceSenderServiceImpl`), instancie no `@BeforeEach void setUp()`.
- **Massa de dados:**
  - Use **Instancio** para objetos complexos onde apenas alguns campos importam:
    ```java
    OrderResponse orderResponse = Instancio.of(OrderResponse.class)
            .set(Select.field("status"), SaleStatus.IN_PROCESSING)
            .create();
    ```
  - Use Lombok `.builder()` quando valores exatos precisarem fechar.
- **Nomenclatura de métodos (padrão BDD camelCase):**
  - `given<Precondicao>When<Acao>Then<ResultadoEsperado>`
  - Ex.: `givenAnNoExistingOrderAndAnInProcessingResponseWhenExecutingTheOrderProcessorThenShouldPersistCreatedAndInvoicePendingOrders`
  - Para testes simples sem pré-condição complexa: `when<Acao>Then<ResultadoEsperado>`.
- **Verificações comportamentais:**
  - Use `ArgumentCaptor.forClass(...)` para validar o estado real dos objetos enviados aos `OutPort`s (status `CREATED`, `INVOICE_PENDING`, `INVOICED`, `ERROR`, `errorReason`, etc.).
  - Valide ausência de efeitos colaterais com `verifyNoInteractions(...)` nos fluxos de curto-circuito (ex.: idempotência quando `isInvoiced()`).
  - Em fluxos de exceção, capture o retorno de `assertThrows(...)` e valide `getMessage()` e interações ocorridas antes da falha.

## 3. Golden Example (`OrderProcessorUseCaseImplTest`)
Use `core/src/test/java/br/com/alc/ecommerce/channel/core/port/input/impl/OrderProcessorUseCaseImplTest.java` como referência canônica. Ele demonstra os cenários típicos de um UseCase:
1. Idempotência (`INVOICED`): `verifyNoInteractions` nos demais mocks.
2. Fluxo feliz (`IN_PROCESSING` no checkout): valida ordem das chamadas (`CREATED` → `INVOICE_PENDING`) e payload capturado.
3. Erro de negócio/integração (`SaleStatus.ERROR` ou `DefaultOutPortException`): grava `Order` com status `ERROR` e `errorReason`.
4. Erro técnico inesperado (`IllegalStateException` / `RuntimeException`): relança a exceção via `assertThrows` sem persistir `ERROR`.

## 4. Diferenças entre Módulos nos Testes Unitários
- **`core` (Java puro):**
  - Zero Spring, zero JPA, zero Docker. Roda em poucos segundos.
  - `ArchitectureTest` (ArchUnit `1.4.1`) proíbe dependências de `org.springframework..`, `jakarta.persistence..` e `br.com.alc.ecommerce.channel.infrastructure..`; a suite `UnitTests` o executa. O ArchUnit `1.4.0` não suporta bytecode Java 25.
- **`infrastructure`:**
  - `OrderControllerTest` usa `@WebFluxTest({OrderController.class, ErrorResponseVerifier.class})` + `WebTestClient` + `@MockitoBean`.
  - Para testes de deserialização JSON (ex.: `ErrorResponseDtoTest`), use `JsonMapper.builder().build()` (Jackson 3: `tools.jackson.databind.*`).
  - **Nunca** use `@SpringBootTest` em teste unitário.

## 5. Cobertura (JaCoCo) e Regras SonarCloud
- O agente JaCoCo é injetado no `<argLine>${surefireJacocoAgent} -Xms512M -Xmx2G -Xss4M</argLine>` dos `pom.xml`. **Nunca** passe `-DargLine=...` na CLI ao rodar cobertura, pois sobrescreve `${surefireJacocoAgent}`.
- Ao alterar código de produção, cubra **todos os branches novos** (incluindo `catch` de erro técnico, valores `null`, strings com/sem delimitador em deserializers) e inspecione os relatórios.
- Regras Sonar obrigatórias em testes:
  - `java:S8715`: Nunca importe `org.junit.Assert.*` (JUnit 4).
  - `java:S5786`: Mantenha `@SuppressWarnings("java:S5786")` em classes `public` de teste.
  - `java:S7467`: Use `catch (Exception _)` para exceções não utilizadas.
  - `java:S1612`: Prefira method reference a lambda simples.
  - `java:S1128`: Remova imports não utilizados.

## 6. Regras Invioláveis (NUNCA faça)
1. **Nunca** crie um `*Test.java` sem registrá-lo na Suite (`All*UnitTests` / `UnitTests`) correspondente.
2. **Nunca** importe `org.springframework.*`, `jakarta.persistence.*` ou `infrastructure.*` dentro de `core`.
3. **Nunca** suba containers Docker, Testcontainers, WireMock ou `@SpringBootTest` em testes unitários.
4. **Nunca** dependa de relógio real (`LocalDateTime.now()`) em asserções — mocke `WatchService`.
5. **Nunca** use `Thread.sleep` em testes unitários.
6. **Nunca** inclua dados sensíveis reais (PAN, CVV, CPF/CNPJ reais, tokens) em fixtures ou builders.
7. **Nunca** altere a ordem de `BeforeTests.class` em `AllTests` de `infrastructure`.

## 7. Checklist — Novo Teste Unitário
1. Crie `<ClasseAlvo>Test.java` no mesmo pacote da classe testada em `src/test/java/`.
2. Use `@SuppressWarnings("java:S5786")` em classes públicas; adicione `@ExtendWith(MockitoExtension.class)` quando usar mocks Mockito.
3. Cubra fluxo feliz, casos de borda (`null`, vazio, limites) e exceções (negócio e técnicas).
4. Registre a classe na Suite correspondente (`All*UnitTests` no `core` ou `UnitTests` na infra).
5. Execute a validação rápida e confirme 0 falhas e 0 warnings de compilação.

## 8. Execução Rápida (PowerShell / Bash)
> **PowerShell:** Sempre coloque flags `-D` com ponto entre aspas. Requer JDK 25.

```powershell
# Suíte completa do core (camada 1 - segundos, sem Docker)
.\scripts\test-fast.ps1
# ou diretamente:
mvn -B -pl core test "-Dmaven.test.redirectTestOutputToFile=true"

# Classe específica (útil durante desenvolvimento; ainda exige registro na Suite para CI!)
mvn -B -pl core test "-Dtest=OrderProcessorUseCaseImplTest" "-Dmaven.test.redirectTestOutputToFile=true"

# Apenas unitários de infrastructure (sem subir Cucumber/Docker)
mvn -B -pl infrastructure test "-Dtest=UnitTests" "-Dmaven.test.redirectTestOutputToFile=true"

# Verificação completa do core com relatório JaCoCo
mvn -B -pl core verify "-Dmaven.test.redirectTestOutputToFile=true"
```

Relatórios JaCoCo: `<módulo>/target/site/jacoco/index.html`.
Logs redirecionados: `<módulo>/target/surefire-reports/*-output.txt`.
