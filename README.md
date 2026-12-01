# web-attendance-system

Backend del Sistema Web de Control de Asistencia. En el primer avance, Team Dev 1 configuró el horario formal, modeló trabajadores y asistencias en Java y verificó el cálculo de salida anticipada.

## Ejecutar

Requiere Java 21. Desde la raíz del repositorio, ejecuta en PowerShell.

```powershell
Set-Location .\backend
Set-ExecutionPolicy -Scope Process -ExecutionPolicy RemoteSigned -Force
.\scripts\Enter-DevEnvironment.ps1
.\mvnw.cmd clean verify
```

En macOS y Linux, con Java 21 activo, ejecuta `sh ./mvnw clean verify` desde `backend/`. La compilación y la suite habitual funcionan sin PostgreSQL. El arranque con persistencia requiere una instancia configurada.

Con las dependencias en caché, ejecuta la demostración desde `backend/`.

```powershell
.\mvnw.cmd -o -B -ntp '-Dtest=EarlyDepartureDemoTest' test
```

El escenario de prueba muestra **60 minutos perdidos** para una salida a las 16:00 con horario formal de 08:00 a 17:00.

## Documentación

- [Documentación del backend](backend/Documentacion_Backend.pdf) con arquitectura, UML, patrones, SOLID y verificación PostgreSQL.
- [Avance del Sprint 1](backend/Avance_Sprint_1.pdf) con la demostración, resultados y pendientes.
