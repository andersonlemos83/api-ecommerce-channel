---
applyTo: "core/src/test/**/*.java,infrastructure/src/test/**/*Test.java,infrastructure/src/test/**/*Tests.java"
---
# Testes unitários e de arquitetura

## Descoberta e suites

O Surefire dos módulos seleciona `**/*AllTests*.java`. Registre todo novo `*Test.java` na hierarquia de suites para que participe do build normal, ainda que ele passe quando executado isoladamente.

- `core/AllTests` → `UnitTests` → `ArchitectureTest`, `AllDomainUnitTests`, `AllExceptionUnitTests`, `AllInputPortUnitTests`, `AllServiceUnitTests` e `AllUtilUnitTests`.
- `infrastructure/AllTests` → `BeforeTests`, `UnitTests`, `RunCucumberTest`. Preserve a ordem: `BeforeTests` prepara o contexto estático.
- `ArchitectureTest` verifica as dependências das classes de produção do core de Spring, JPA e infraestrutura. Ao alterar suites, confirme sua execução nos relatórios.
- Classes selecionadas de outros pacotes precisam ser acessíveis; mantenha visibilidade e supressões Sonar conforme as convenções existentes.

## Escrita de testes

- Use JUnit Jupiter e `MockitoExtension` quando utilizar mocks. Para classes sem dependências externas, instancie diretamente. Prefira nomes que expressem situação, ação e resultado.
- Cubra resultados e efeitos relevantes: fluxo feliz, limites e erros de negócio ou técnicos. Não escreva testes que apenas reproduzam detalhes privados da implementação.
- Use `ArgumentCaptor` para examinar estado enviado às portas quando isso for parte da regra; `verifyNoInteractions` é útil quando a ausência de efeitos é importante.
- Em fluxos reativos, verifique elementos, conclusão e erro com as ferramentas de teste disponíveis. Evite depender de tempo real ou de inscrição implícita.
- Use Instancio ou builders conforme o cenário; explicite valores monetários, estados e datas importantes. Use somente dados fictícios.
- Mocke `WatchService` ou use relógio virtual. Testes unitários não devem precisar de `Thread.sleep`, Docker, WireMock ou `@SpringBootTest`.
- Veja `OrderTest`, testes de casos de uso do core, `OrderControllerTest` e `MessagingProducerImplTest` para exemplos locais.

## Cobertura e comandos

JaCoCo usa `${surefireJacocoAgent}` no Surefire. Nunca passe `-DargLine=...`; inspecione `<módulo>/target/site/jacoco/index.html` após `verify`. Os POMs geram relatórios: sucesso do Maven não prova sozinho um percentual de cobertura nem a aprovação do Quality Gate remoto.

```powershell
mvn -B -pl core test "-Dmaven.test.redirectTestOutputToFile=true"
mvn -B -pl core verify "-Dmaven.test.redirectTestOutputToFile=true"
mvn -B -pl core test "-Dtest=OrderTest" "-Dmaven.test.redirectTestOutputToFile=true"
mvn -B -pl infrastructure test "-Dtest=UnitTests" "-Dmaven.test.redirectTestOutputToFile=true"
```

No PowerShell, coloque propriedades com ponto entre aspas. O módulo isolado pode exigir `core` instalado previamente. Confira a contagem e falhas em `target/surefire-reports`. Após mudanças funcionais, execute também o build completo exigido em `AGENTS.md` e relate bloqueios.

## Suítes do core em detalhe

A hierarquia de `UnitTests` reúne classes por responsabilidade:

| Suite | O que cobre |
|---|---|
| `AllDomainUnitTests` | Comportamento da entidade, como `OrderTest` |
| `AllExceptionUnitTests` | Exceções de domínio e de porta |
| `AllInputPortUnitTests` | Implementações dos casos de uso |
| `AllServiceUnitTests` | Serviços de geração, validação, relógio e nota |
| `AllUtilUnitTests` | Utilitários como data e serialização |
| `ArchitectureTest` | Regra ArchUnit de fronteira do core |

Ao criar um teste em um pacote existente, adicione-o à suite que já representa aquela responsabilidade. Para um pacote novo, registre uma suite coesa ou a classe diretamente em `UnitTests`. Confira o XML de Surefire e o número de testes executados; um build verde com zero testes para a classe desejada não valida sua mudança.

## Cenários de referência: processamento de pedido

`core/src/test/java/br/com/alc/ecommerce/channel/core/port/input/impl/OrderProcessorUseCaseImplTest.java` é uma referência para casos de uso com efeitos em portas. Ao evoluí-lo, considere os contratos abaixo e verifique quais deles são relevantes para a mudança:

1. Pedido anterior `INVOICED`: encerrar antes de nova persistência ou chamada ao faturamento.
2. Pedido sem registro anterior: persistir `CREATED`, enviar à porta de faturamento e persistir `INVOICE_PENDING` quando aceito.
3. Pedido em estado de erro: verificar o reprocessamento e os novos efeitos.
4. Retorno de erro ou exceção de integração esperada: persistir `ERROR` com o motivo adequado.
5. Falha técnica inesperada: propagar a exceção, sem assumir que não houve efeito antes da falha.

Capture argumentos das chamadas a `OrderInserterOutPort` para examinar os estados e os campos relevantes. Se a ordem for parte do comportamento, use `InOrder` ou examine a sequência capturada. Evite verificar todas as chamadas internas quando isso não protege um contrato relevante.

## Cenários de referência: callback e consultas

Em `OrderCallbackProcessorUseCaseImplTest`, considere pedido ausente, status `IN_PROCESSING` ignorado, status `PROCESSED` com atualização e envio de nota, e status `ERROR` com atualização sem envio. A falha na consulta inicial pode ocorrer antes da atualização; uma falha após persistir pode deixar efeitos parciais. Não invente garantias de atomicidade ou deduplicação.

Em testes de `ByOrderNumberOrderFinderUseCase` e `ByPeriodOrderFinderUseCase`, verifique os sinais de `Mono`/`Flux`, inclusive vazio ou erro quando forem relevantes. Para período inválido, confirme que a validação ocorre antes da consulta externa se essa for a regra testada. Use o padrão reativo já presente no projeto e confira o que dispara a assinatura.

## Convenções, dados e mocks

- Use `given...When...Then...` ou nomes equivalentes que expliquem o comportamento. Um nome deve continuar útil quando a implementação mudar.
- Instancio ajuda a preencher campos irrelevantes, mas fixe campos que influenciam a regra; use builder para estados, valores monetários e datas que precisam ser exatos.
- `@Mock` representa uma porta ou serviço colaborador; `@InjectMocks` é apropriado quando torna a composição clara. Prefira construtores explícitos quando facilitarem o entendimento.
- Para exceções, `assertThrows` pode verificar tipo e mensagem quando a mensagem faz parte do contrato. Além do erro, valide os efeitos ocorridos ou ausentes que importam ao usuário.
- Ao testar código de infraestrutura, mantenha `@SpringBootTest` e containers nos testes de integração/aceitação. A suite de unidade da infraestrutura contém `BeanConfigurationTest`, `ErrorResponseDtoTest`, `CustomerInvoiceEmailSenderImplTest`, `MessagingProducerImplTest` e `OrderControllerTest`.
- Para `ErrorResponseDtoTest`, confira os dois formatos de status aceitos pelo deserializador e erros de entrada relevantes antes de acrescentar casos.
- Prefira `org.junit.jupiter.api.Assertions.*`; ao migrar JUnit 4, lembre que a mensagem das assertions Jupiter normalmente aparece por último.

## Diagnóstico de execução e cobertura

1. Confirme `java -version` e `mvn -version`: ambos precisam apontar para JDK 25. `.sdkmanrc` registra a versão pretendida, mas não altera automaticamente o Java ativo em todos os shells.
2. Se o módulo de infraestrutura isolado não resolver o `core`, instale os artefatos locais por um build apropriado do reactor. Não interprete falha de resolução como falha da regra de negócio.
3. Um comando com `-Dtest=<Classe>` restringe a seleção e é útil para desenvolvimento, mas não substitui a seleção pela suite no CI.
4. `test` executa testes; `verify` também alcança a geração do relatório JaCoCo. Abra o HTML ou CSV para conferir contadores de instruções, linhas e branches.
5. Cobertura de instruções, linhas e branches são métricas distintas. Identifique branches não cobertos antes de afirmar 100%; o relatório e o código definem o escopo das classes medidas.
6. Logs redirecionados ficam em `target/surefire-reports/*-output.txt`. Resuma erros sem reproduzir dados de fixtures ou credenciais.
7. Para alterações observáveis, testes unitários complementam, mas não substituem, cenários Cucumber e o build completo.

Não desabilite testes, plugins ou verificações para obter uma execução verde. Se houver bloqueio de ambiente, apresente o comando, o motivo e a parte não validada.
