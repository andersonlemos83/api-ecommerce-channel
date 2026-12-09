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

## Arquivos de cenário e intenção

| Feature | Comportamento principal |
|---|---|
| `start-order-bot.feature` | Entrada HTTP do bot e emissão de respostas |
| `process-order-generation.feature` | Geração de pedido e integrações necessárias |
| `process-order.feature` | Persistência e envio ao checkout, inclusive erros e reprocessamento |
| `process-order-callback.feature` | Aplicação do retorno e envio de nota por e-mail |
| `find-order-by-order-number.feature` | Consulta individual de pedido |
| `find-orders-by-period.feature` | Consulta por período, incluindo validação |

Caminho base: `infrastructure/src/test/resources/features/`. Para qualquer extensão, leia a feature relacionada e o `StepDefs` antes de escolher as colunas da `DataTable`. Os dados e resultados existentes são contratos úteis, mas não devem ser copiados cegamente quando contiverem informações que pareçam pessoais ou de pagamento.

## Catálogo de steps reutilizáveis

### Tempo e preparação

- `que o sistema seja executado na seguinte data e hora`: colunas `Year | Month | Day | Hour | Minute | Second`; use em cenários que dependem do relógio.
- `que existam as Order Document cadastradas`: tabela com `Json` apontando para recursos em `/fixtures/`.
- `que existam "<quantidade>" Order Document cadastradas`: preparação em quantidade conforme o step existente.
- `que seja informado os dados de Order Bot Request`, `Order Finder Request`, `Order Generator Request` ou `Order Callback Request`.
- `que seja informado os dados de Order Request`, `Customer`, `Shopping Cart Item` e `Payment`; também existem steps para dados gerados e CEPs gerados.
- Para `Order Request`, a feature atual usa `Channel Code | Company Code | Store Code | Pos | Order Number | Total Value | Freight Value`. Para itens, usa `Code | Quantity | Value`; para callback, consulte as colunas da feature correspondente.
- `que existam os seguintes responses disponiveis no endpoint findByZipCode` e `... no endpoint authorize-sale`: configure stubs do ViaCEP e do checkout; consulte os exemplos para `Status` e `Response`.

### Ação e verificação

- `Quando iniciar bot de pedidos` / `Quando processar geracao pedido` / `Quando processar pedido` / `Quando processar callback pedido`.
- `Quando consultar pedido por order number "<numero>"` / `Quando consultar pedidos por periodo`.
- `Entao deveria existir as seguintes Order Document na base` / `nao deveria existir nenhum Order Document na base`.
- `deveria receber os dados de Full Order Finder Response`, `... Half Order Finder Response`, quantidade ou ausência de respostas, e dados de `Error Response`.
- `deveria publicar o JSON esperado na fila`, `nao deveria publicar nenhum JSON na fila` ou `deveria publicar a quantidade esperada de mensagens na fila`.
- `deveria enviar para o endpoint authorize-sale os requests esperados` / `nao deveria enviar nenhum request para o endpoint authorize-sale`.
- `deveria enviar os e-mails esperados` / `nao deveria enviar nenhum e-mail`.

A classificação acima descreve a intenção; Gherkin usa `Dado`, `Quando`, `Entao` e `E` conforme a feature. As expressões e assinaturas exatas são definidas nas anotações, inclusive parâmetros entre aspas.

## Ciclo de um cenário

1. `SpringContextStepDefs` cria o contexto Spring de teste. Seu `@DynamicPropertySource` inicia managers de containers em paralelo e registra as propriedades ao final.
2. O `@Before` chama `StepDefs.initializeContext()`: o ambiente é limpo e `transitionDataTable` é recriada. Não coloque estado de cenário permanente em campos estáticos adicionais.
3. Steps preparam o estado e guardam dados de transição. A camada `feature/` dispara o endpoint WebFlux ou a mensagem de entrada; não replique regras de aplicação em steps.
4. `verifier/` verifica a resposta ou os efeitos: documento, mensagem, chamada HTTP e e-mail. Para testar ausência de efeito, verifique explicitamente o efeito ausente.
5. Crie fixtures de recursos quando necessário e mantenha nomes que deixem claro o cenário. `ResourceFixture` carrega texto e normaliza JSON; respeite a semântica de cada DataTable.

## Detalhes de mensageria

`MessagingVerifier` usa `JsonFixture.oneJson(MessagingDataTable)` para encontrar o esperado por nome de fila e chave. Atualmente há um mapa em `JsonFixture` com entrada para `order-queue`; ao acrescentar uma chave testada por esse verifier, acrescente o JSON e a entrada correspondente. A busca esperada deve produzir valor não nulo antes da asserção.

O verifier aguarda a presença de mensagem com Awaitility e depois lê o conteúdo da fila. A leitura de mensagens pode consumi-las: não acrescente polling que as remova em cada tentativa. Para quantidade, o verifier aguarda a contagem esperada. Ao testar ausência, considere o prazo e o significado da ausência para não tirar conclusões prematuras.

## Exemplo de desenho de cenário

Para um novo erro de callback, prepare o relógio, um documento de pedido e o callback com a condição desejada; execute `processar callback pedido`; verifique o documento final e se o e-mail foi ou não enviado. Use um identificador fictício distinto, fixture consistente e dados sintéticos. O caso de uso atual ignora callback cujo status não seja `PROCESSED` ou `ERROR`; consulte o código antes de mudar essa expectativa.

Para nova consulta HTTP, prepare documentos, informe os parâmetros, execute o step de consulta e valide resposta, ordenação ou erro apenas quando essas propriedades fizerem parte do contrato. Cenários de borda devem explicar o efeito externo, não o nome de uma classe interna.

## Checklist e diagnóstico

1. O cenário possui contexto, ação única e resultado verificável? Reutiliza steps existentes?
2. O tempo é controlado e os dados são fictícios? As fixtures são completas e independentes de ordem?
3. As filas, o banco e os stubs foram limpos? Caso haja falha intermitente, verifique readiness e sincronização antes de aumentar tempos arbitrariamente.
4. WireMock usa a porta 9090 e GreenMail a configuração `SMTP_POP3`; verifique conflito de porta em execuções paralelas. Testcontainers devem usar portas de host mapeadas dinamicamente.
5. Verifique JDK, Docker, conectividade das imagens e logs do Surefire. Caso o core não esteja instalado, rode o reactor; não desligue containers ou testes para produzir sucesso artificial.
6. Confirme seleção e resultado no relatório Cucumber e no Surefire; rode o build completo previsto em `AGENTS.md` para alterações funcionais.
