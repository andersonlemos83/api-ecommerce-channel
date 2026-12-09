# AGENTS.md — `api-ecommerce-channel`

Guia operacional para agentes de IA que trabalham neste repositório.

## Stack & Módulos

- **Java 25** + **Spring Boot 4.2.0** + **Spring Cloud 2026.0.0** + **Maven multi-módulo**.
- **`core`**: Núcleo de domínio em **Java puro** (Ports & Adapters). Proibido depender de `org.springframework..`, `jakarta.persistence..` ou `infrastructure..` (validado por `ArchitectureTest` via ArchUnit).
- **`infrastructure`**: Adaptadores WebFlux (`OrderController`), mensageria RabbitMQ (`spring-boot-starter-rabbitmq` + `@EnableRabbit`), MongoDB (`MongoConfiguration`), Redis cache, e-mail (`JavaMailSender`), clientes HTTP declarativos (`@HttpExchange` + `RestClient` HTTP/1.1) e resiliência (`Resilience4j`).

## Comandos Oficiais

- **Build completo (obrigatório antes de concluir qualquer tarefa):**
  ```powershell
  mvn -U -B clean install "-Dmaven.test.redirectTestOutputToFile=true"
  ```
- **Auditoria de depreciações:**
  ```powershell
  mvn -B clean test-compile "-Dmaven.compiler.showDeprecation=true"
  ```
- **Testes rápidos do `core`:**
  - Windows: `.\scripts\test-fast.ps1`
  - Linux/macOS: `./scripts/test-fast.sh`

## Regras Invioláveis

1. **Surefire e Suites `@Suite`:** O `maven-surefire-plugin` executa `**/*AllTests*.java`. Todo novo `*Test.java` deve ser registrado na suite correspondente (`UnitTests.java` / `All*UnitTests.java`).
2. **Jackson 3 exclusivo:** Use apenas `tools.jackson.databind.*`. Não introduza `com.fasterxml.jackson.databind.*`.
3. **PowerShell no Windows:** Sempre envolva propriedades `-D` com ponto entre aspas duplas (ex.: `"-Dmaven.test.redirectTestOutputToFile=true"`).
4. **JaCoCo e `-DargLine`:** Nunca passe `-DargLine=...` na CLI do Maven; isso sobrescreve `${surefireJacocoAgent}` e zera a cobertura.
5. **Testcontainers & Awaitility:** Use portas dinâmicas (`@DynamicPropertySource`) e `Awaitility` em fluxos assíncronos. Nunca use `Thread.sleep` nem `setPortBindings`.
6. **Segurança:** Nunca versione senhas literais em `.yml`; use variáveis de ambiente.

## Documentação por escopo

Antes de alterar código ou testes, consulte `docs/domain.md` e os guias relevantes em `.github/instructions/`: `architecture-and-code.instructions.md`, `unit-tests.instructions.md` e `acceptance-tests.instructions.md`. Consulte `docs/c4-architecture.md` para a visão geral.

## Fluxo para agentes

- Inspecione o estado do repositório e preserve alterações preexistentes; confirme detalhes no código e nos POMs.
- Para comportamento observável, comece pela aceitação e evolua em ciclos pequenos de testes unitários.
- Execute as verificações pertinentes e o build completo; informe comandos, falhas e bloqueios reais.
- Inspecione os relatórios JaCoCo: o sucesso do Maven não comprova um percentual de cobertura.
- Não exponha segredos, dados pessoais ou dados sensíveis de pagamento em logs ou fixtures.

## Navegação e responsabilidades

| Necessidade | Ponto de partida |
|---|---|
| Contratos HTTP | `infrastructure/.../web/controller/OrderController.java` |
| Regras e estados | `docs/domain.md`, `core/.../domain/order/Order.java` e casos de uso |
| Integração com checkout e ViaCEP | `infrastructure/.../client/` e `adapter/output/` |
| Persistência de pedidos | `infrastructure/.../persistence/` e portas do core |
| Cenários de sistema | `infrastructure/src/test/resources/features/` |
| Testes rápidos e suites | `core/.../AllTests.java`, `UnitTests.java` e `scripts/` |

## Critérios de entrega e cuidados

- Preserve a fronteira `infrastructure → core`: Spring, MongoDB, RabbitMQ e clientes externos ficam na infraestrutura. A regra ArchUnit cobre Spring, JPA e o pacote infrastructure; ela não verifica todos os mecanismos possíveis.
- Para comportamento observável, descreva o comportamento em aceitação e cubra detalhes de regras e colaborações em testes unitários. Confira que novas classes estão na hierarquia selecionada pelo Surefire.
- Execute `mvn -U -B clean install "-Dmaven.test.redirectTestOutputToFile=true"` com JDK 25 e Docker para validar a mudança. Inspecione os relatórios JaCoCo de cada módulo; o POM gera relatórios e não impõe sozinho 100% por `jacoco:check`.
- Não declare cobertura total por causa de um build verde; informe contadores, falhas e validações que não foram possíveis. Não desative testes para contornar problemas.
- Confirme versões e efeitos no código: documentação pode ficar defasada. Nunca conclua que um controle de idempotência é atômico apenas por consultar um status.
- Evite payloads integrais em logs, pois pedidos e callbacks podem conter dados pessoais e sensíveis. Há padrões legados que precisam de atenção; não os reproduza.

## Comandos complementares

```powershell
# Testes e relatório do core
mvn -B -pl core verify "-Dmaven.test.redirectTestOutputToFile=true"
# Testes unitários de infraestrutura; pode exigir core instalado
mvn -B -pl infrastructure test "-Dtest=UnitTests" "-Dmaven.test.redirectTestOutputToFile=true"
# Aceitação isolada; requer Docker e dependências do reactor disponíveis
mvn -B -pl infrastructure test "-Dtest=RunCucumberTest" "-Dmaven.test.redirectTestOutputToFile=true"
```

WireMock usa atualmente porta 9090; GreenMail também abre portas de teste. Evite executar simultaneamente suites que disputem os mesmos recursos. Relatórios de testes ficam em `target/surefire-reports/` e relatórios de cobertura em `target/site/jacoco/`.
