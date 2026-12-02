# Instrucciones del backend

- **Arquitectura.** Organiza el código por módulo funcional y separa dominio, aplicación e infraestructura. Mantén el dominio independiente de Spring, HTTP y JPA.
- **SOLID.** Separa responsabilidades, usa interfaces con las operaciones que sus consumidores necesitan y conserva el contrato de cada puerto. Prefiere la composición para ampliar el comportamiento e inyecta las dependencias por constructor.
- **Patrones.** Usa Repository y Adapter para separar la persistencia del dominio, Service Layer para coordinar casos de uso y objetos de valor para proteger invariantes. Introduce cada patrón cuando resuelva una necesidad concreta.
- **Convenciones.** Usa Java 21 y Maven Wrapper. Justifica los cambios de dependencias, representa horas y duraciones con `java.time` y evoluciona el esquema con migraciones versionadas.
- **Pruebas.** Desde `backend/`, ejecuta `.\mvnw.cmd clean verify` en PowerShell o `sh ./mvnw clean verify` en macOS y Linux. Mantén las pruebas unitarias independientes de PostgreSQL y reporta por separado las pruebas de integración ejecutadas.
- **Git.** Trabaja en la rama asignada y conserva los cambios ajenos. Requiere autorización explícita para commits, pushes o merges. Revisa `git status`, `git diff` y `git diff --check` antes de entregar. Mantén las credenciales, herramientas locales y cachés fuera de Git.

El [README](../README.md) describe cómo activar el entorno. La [documentación técnica](Documentacion_Sprint_1.pdf) registra la arquitectura y el uso del backend. La [guía de integración](Guia_Integracion_Frontend.pdf) explica los contratos que consume el frontend.
