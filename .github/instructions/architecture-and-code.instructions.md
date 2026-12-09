---
applyTo: "**/*.java"
---
- Mantenha `core` 100% livre de Spring, JPA e `infrastructure` (validado por `ArchitectureTest`).
- Use `tools.jackson.databind.*` (Jackson 3) e nunca `com.fasterxml.jackson.databind.*`.
- Encapsule transições de estado na entidade de domínio `Order`.
- Use `WatchService` para timestamps e `DateUtil` para formatação de datas.
