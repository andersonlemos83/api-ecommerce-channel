# AGENTS.md

Guia canônico para agentes de IA e desenvolvedores trabalhando neste repositório.

## Propósito
API de canal de e-commerce em **Java 25** e **Spring Boot 4.2.0**, estruturada em Arquitetura Hexagonal (Ports & Adapters) com WebFlux, MongoDB, RabbitMQ, Redis, JavaMailSender e clientes HTTP declarativos (`@HttpExchange` + `RestClient`).

## Documentação e Instructions Obrigatórios
Antes de alterar código ou testes, consulte o guia específico da área:
- **Domínio e estados:** `docs/domain.md` e `docs/c4-architecture.md`.
- **Código de produção e arquitetura:** `.github/instructions/architecture-and-code.instructions.md` (hexagonal, `BeanConfiguration`, adapters, `@HttpExchange`, Jackson 3 e tratamento de erros).
- **Testes unitários:** `.github/instructions/unit-tests.instructions.md` (suites `AllTests`, Mockito, Instancio, ArchUnit, JaCoCo).
- **Testes de aceitação:** `.github/instructions/acceptance-tests.instructions.md` (Cucumber PT, catálogo de steps, `JsonFixture`, Testcontainers + `@DynamicPropertySource`, `Awaitility`).

## Mapa de Módulos
- `core`: Regras de negócio, entidades de domínio, `UseCase`s (`port/input`) e `OutPort`s (`port/output`). **Java 25 puro** (sem Spring, JPA ou brokers).
- `infrastructure`: Adaptadores WebFlux (`OrderController`), persistência **MongoDB**, mensageria **RabbitMQ**, cache **Redis**, e-mail (**JavaMailSender**) e clientes **RestClient (`@HttpExchange`)**.

## Princípios de Design e Desenvolvimento
1. **Simple Design de Kent Beck (nesta ordem de prioridade):**
   1) Todos os testes passam; 2) Sem duplicação; 3) Expressa claramente a intenção; 4) Mínimo de classes e métodos (nunca sacrifique os 3 primeiros).
2. **SRP (Princípio da Responsabilidade Única):** cada classe/módulo deve ter um único motivo para mudar.
3. **Sem Train Wreck e sem Feature Envy:** aplique *Tell, Don't Ask* e Lei de Demeter — encapsule transições de estado e consultas dentro do domínio (`Order`).
4. **Clean Architecture:** políticas de domínio (`core`) isoladas de mecanismos (web, banco, broker); dependências apontam sempre para o `core` (validado por `ArchitectureTest`).
5. **GOOS (*Outside-In* guiado por testes):** para todo comportamento observável de sistema, comece pelo **teste de aceitação** descrevendo o comportamento externo, implemente em ciclos pequenos de teste unitário (Red → Green → Refactor) e valide o fluxo ponta a ponta.

## Comandos Oficiais
> **Atenção (PowerShell):** Sempre coloque flags `-D` com ponto entre aspas: `"-Dpropriedade=valor"`.

| Camada | Comando | Quando usar |
|---|---|---|
| 1. Rápida (`core`) | `mvn -B -pl core test "-Dmaven.test.redirectTestOutputToFile=true"` | A cada mudança no domínio/regras |
| 2. Verificação (`core`) | `mvn -B -pl core verify "-Dmaven.test.redirectTestOutputToFile=true"` | ArchUnit + JaCoCo no `core` |
| 3. Unitários (`infrastructure`) | `mvn -B -pl infrastructure test "-Dtest=UnitTests" "-Dmaven.test.redirectTestOutputToFile=true"` | Ao mexer em unitários da infra |
| 4. Aceitação (`infrastructure`) | `mvn -B -pl infrastructure test "-Dtest=RunCucumberTest" "-Dmaven.test.redirectTestOutputToFile=true"` | Cenários Cucumber (requer Docker) |
| 5. Validação final (Pronto) | `mvn -U -B clean install "-Dmaven.test.redirectTestOutputToFile=true"` | **Obrigatório** para concluir qualquer feature (requer Docker) |

Scripts prontos: `.\scripts\test-fast.ps1` (Windows) ou `./scripts/test-fast.sh` (Linux/macOS).

## Definição de Pronto (Critérios Obrigatórios)
Uma feature **só é considerada concluída** quando atender **todos** os critérios abaixo:
1. **`mvn -U -B clean install` passando 100%** (zero falhas ou erros nos módulos `core` e `infrastructure`).
2. **Cobertura de 100%:** inspecione os relatórios JaCoCo após `mvn -U -B clean install`; os POMs geram relatórios, mas não configuram uma regra `jacoco:check` que imponha esse percentual.
3. **Teste de aceitação obrigatório** para todo comportamento observável do sistema.
4. Todos os novos `*Test.java` registrados nas Suites (`All*UnitTests` / `UnitTests`), pois o Surefire executa apenas `**/*AllTests*.java`.
5. Nenhuma violação de ArchUnit ou SonarCloud introduzida.

## Regras Invioláveis (NUNCA faça)
1. **Nunca** importe `org.springframework.*`, `jakarta.persistence.*` ou `infrastructure.*` dentro do `core`.
2. **Nunca** dê uma feature por concluída sem rodar `mvn -U -B clean install` com todos os testes passando, nem desabilite testes/checks para forçar sucesso.
3. **Nunca** introduza *Train Wreck* ou *Feature Envy*; encapsule comportamento no domínio (`Order`).
4. **Nunca** fixe portas de host (`setPortBindings`) no Testcontainers; use portas dinâmicas com `@DynamicPropertySource`.
5. **Nunca** use `Thread.sleep` em testes; use `Awaitility`.
6. **Nunca** use assertions do JUnit 4 (`org.junit.Assert.*`); use JUnit Jupiter (`org.junit.jupiter.api.Assertions.*`).
7. **Nunca** use `LocalDateTime.now()` em regras de negócio; injete `WatchService`.
8. **Nunca** passe `-DargLine=...` na CLI (sobrescreve `${surefireJacocoAgent}` configurado nos `pom.xml`).
9. **Nunca** versione senhas literais em `.yml` ou exponha dados sensíveis em logs ou fixtures.

## Fluxo para agentes
- Inspecione `git status` e preserve alterações preexistentes; não reverta nem sobrescreva trabalho alheio.
- Consulte os guias por escopo e confirme detalhes no código e nos POMs: exemplos e documentação podem ficar defasados.
- Comece por testes de aceitação para comportamento observável, implemente em ciclos pequenos e execute as verificações pertinentes.
- Relate comandos executados, resultados e bloqueios reais. Se Docker, JDK, rede ou cobertura impedirem a validação final, não declare a feature concluída.

## Armadilhas Conhecidas e Manutenção
- **PowerShell:** `-Dpropriedade.com.ponto=valor` sem aspas quebra o parse do Maven. Use aspas.
- **JDK 25:** Se `mvn` falhar com `release version 25 not supported`, aponte `JAVA_HOME` para o JDK 25 (ver `.sdkmanrc`).
- **Logs grandes:** Use `-Dmaven.test.redirectTestOutputToFile=true`; logs completos ficam em `target/surefire-reports/*-output.txt`.
- **WireMock / GreenMail:** WireMock usa porta `9090` e GreenMail abre portas de teste; evite executar suites que disputem os mesmos recursos simultaneamente.
- **ArchUnit:** `ArchitectureTest` está registrado em `UnitTests`. Use versão compatível com Java 25 (`1.4.1` ou superior).
- **Golden Example:** `OrderProcessorUseCaseImpl` e `OrderProcessorUseCaseImplTest`.
- **Exceções e lambdas:** Use `catch (Exception _)` (`java:S7467`) e method references (`java:S1612`).
- **Manutenção:** Se alterar comandos, estrutura de módulos, instructions ou convenções, atualize este `AGENTS.md` no mesmo PR.
