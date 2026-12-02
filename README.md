# web-attendance-system

Sistema de control de asistencia. El Sprint 1 incorpora un turno formal compartido, registro de trabajadores, marcación con cierre administrativo y cálculos visibles en React.

## Ejecutar en desarrollo

Usa Java 21, Node compatible con `frontend/package.json`, pnpm y PostgreSQL. Configura `SPRING_DATASOURCE_PASSWORD` en la sesión y levanta PostgreSQL con `docker compose up -d --wait postgres` desde la raíz. En Windows también puedes usar los binarios portables y `backend/scripts/Start-LocalPostgres.ps1`.

Define `SPRING_DATASOURCE_URL` como `jdbc:postgresql://127.0.0.1:55432/attendance`, `SPRING_DATASOURCE_USERNAME` como `attendance` y una `ATTENDANCE_ADMIN_PASSWORD` local de al menos 12 caracteres. Arranca el backend con `./mvnw spring-boot:run` desde `backend/`. En PowerShell, activa Java con `.\scripts\Enter-DevEnvironment.ps1` y usa `.\mvnw.cmd spring-boot:run`.

En otra terminal, desde `frontend/`, ejecuta `pnpm install --frozen-lockfile` y `pnpm dev`. Abre [la interfaz](http://127.0.0.1:5173) e ingresa como `admin`. Las credenciales de trabajador se generan al registrarlo.

## Verificación

- Ejecuta `./mvnw clean verify` desde `backend/` y `pnpm test` y `pnpm build` desde `frontend/`.
- Ejecuta `WorkSchedulePersistenceIT` y `AttendanceFlowIT` por separado con `-Dtest=NombreDeLaPrueba`, cada una sobre una base PostgreSQL de pruebas vacía.
- Con el backend conectado a otra base de pruebas vacía, instala Chromium con `pnpm exec playwright install chromium` o configura `ATTENDANCE_BROWSER` con la ruta a Chrome. Desde `frontend/`, define `ATTENDANCE_ADMIN_PASSWORD` y un identificador de ejecución en `ATTENDANCE_E2E_RUN`. Ejecuta `pnpm test:e2e`. Tras reiniciar Spring Boot y PostgreSQL, comprueba los datos con `pnpm test:e2e --after-restart` y el mismo identificador.
- Consulta la guía de integración del frontend en la página 11 del [informe técnico del Sprint 1](backend/Documentacion_Sprint_1.pdf). El [contrato OpenAPI](backend/openapi.json) y [Swagger UI](http://127.0.0.1:8080/swagger-ui/index.html) detallan las operaciones.

`ATTENDANCE_OVERTIME_RECOGNITION` admite `PENDING`, `FULL` y `EXCESS`. Los resultados sujetos a aprobación muestran su estado provisional.
