---
applyTo: "infrastructure/src/test/**,infrastructure/src/test/resources/**/*.feature"
---
# Testes de aceitação — Cucumber, WebFlux e containers

## Estrutura

Escreva comportamentos observáveis em Gherkin português em `infrastructure/src/test/resources/features/`. Existem cenários para iniciar bot, gerar e processar pedidos, processar callback e consultar pedidos por número ou período. Reutilize steps, fixtures e verificadores existentes.

- `RunCucumberTest` é selecionado por `infrastructure/AllTests` após `BeforeTests` e `UnitTests`.
- `SpringContextStepDefs` usa `@SpringBootTest` em porta aleatória, `WebTestClient`, perfil `test` e `@DynamicPropertySource`. Managers de MongoDB, RabbitMQ e Redis iniciam em paralelo e registram propriedades.
- `EnvironmentConfigurator` limpa MongoDB, desabilita listeners, limpa as filas `order-generator-queue`, `order-queue` e `sale-callback-queue`, limpa Redis, reseta WireMock e remove e-mails do GreenMail antes dos cenários. Preserve o isolamento.
- `feature/` executa ações; `stepdefs/` traduz Gherkin; `verifier/` verifica resultados; `client/stub/` configura integrações simuladas; `helper/` agrupa managers e fixtures.
- O transformador de DataTables usa `ObjectMapperHelper`; o literal `<empty>` vira string vazia. Confira o comportamento antes de depender de valores vazios ou `null`.

## Catálogo de steps

A grafia completa e os parâmetros estão nas anotações dos `*StepDefs`. Consulte-os antes de criar novos. Há steps para configurar relógio, documentos, bot, pedido, itens, pagamento e callback; simular respostas de `findByZipCode` e `authorize-sale`; iniciar o bot, processar geração, pedido e callback; e consultar por número ou período. Os verificadores cobrem documentos, respostas, mensagens, chamadas HTTP e e-mails.

Use `VirtualWatchService` para tempo determinístico. Controle geradores e serviços externos com os stubs existentes; evite rede externa e dados reais.

## Fixtures e ambiente

Fixtures ficam em `infrastructure/src/test/resources/fixtures/`; `ResourceFixture` carrega recursos. Para mensagens esperadas, confira `JsonFixture` e seu mapeamento por fila e chave. Não use credenciais ou dados pessoais e de pagamento reais.

Não fixe portas de host de Testcontainers: exponha as portas e publique host e porta mapeados por `registerProperties(DynamicPropertyRegistry)`. Não silencie falhas de inicialização. Reuso de containers depende da configuração local e não substitui limpeza dos cenários.

WireMock atualmente usa porta 9090 e GreenMail usa `SMTP_POP3`; conflitos locais podem impedir a execução. Execute suites que compartilham esses serviços sequencialmente. Para efeitos assíncronos use Awaitility com limite explícito; não introduza `Thread.sleep`.

## Execução

```powershell
mvn -B -pl infrastructure test "-Dtest=RunCucumberTest" "-Dmaven.test.redirectTestOutputToFile=true"
mvn -U -B clean install "-Dmaven.test.redirectTestOutputToFile=true"
```

Requer JDK 25, Docker e dependências Maven disponíveis. O módulo isolado pode exigir `core` instalado. Confirme a seleção do cenário e examine `infrastructure/target/surefire-reports` em caso de falha. Não declare uma funcionalidade concluída se os testes ou a verificação de cobertura requerida forem bloqueados.
