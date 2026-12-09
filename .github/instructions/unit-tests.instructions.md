---
applyTo: "**/*Test.java"
---
- Use JUnit Jupiter (`org.junit.jupiter.api.Assertions.*`) e `@ExtendWith(MockitoExtension.class)`.
- Registre todo novo `*Test.java` na suite `@Suite` correspondente (`UnitTests.java` / `All*UnitTests.java`).
- Prefira `ArgumentCaptor` para validar transições de estado e campos críticos.
