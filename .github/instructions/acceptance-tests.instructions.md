---
applyTo: "infrastructure/src/test/**"
---
- Use Testcontainers com portas dinâmicas (`@DynamicPropertySource`) e `.withReuse(true)`.
- Use `Awaitility` para asserções assíncronas em mensageria, banco e WireMock; nunca use `Thread.sleep`.
