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
