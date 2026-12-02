# web-attendance-system

Backend del Sistema Web de Control de Asistencia. El administrador gestiona fichas, horarios, marcaciones y cuentas. Recursos Humanos tiene acceso de lectura general. Cualquier rol con ficha vinculada puede consultar su información personal.

## Ejecutar el backend

Usa Java 21 y PostgreSQL. Define una contraseña local en `SPRING_DATASOURCE_PASSWORD` y arranca PostgreSQL con Docker Compose desde la raíz del proyecto.

```sh
docker compose up -d --wait postgres
```

Con Compose, usa `SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:55432/attendance` y `SPRING_DATASOURCE_USERNAME=attendance`. En Windows con PostgreSQL portable, ejecuta `.\backend\scripts\Start-LocalPostgres.ps1 -PostgresBin '<ruta-al-bin>'` desde PowerShell.

Para arrancar por primera vez, define `ATTENDANCE_ADMIN_USERNAME` si prefieres un nombre distinto de `admin`. Configura `ATTENDANCE_ADMIN_PASSWORD_HASH` con un hash BCrypt o, en desarrollo, `ATTENDANCE_ADMIN_PASSWORD` con al menos 12 caracteres, letras y algún dígito o símbolo, hasta 72 bytes UTF-8. Las variables solo aprovisionan la primera cuenta administrativa. Una vez creada, gestiona las cuentas mediante la API.

Configura `ATTENDANCE_ALLOWED_ORIGINS` con los orígenes exactos separados por comas. La zona predeterminada es `America/Lima` y se configura con `ATTENDANCE_ZONE`.

```sh
cd backend
./mvnw spring-boot:run
```

En PowerShell desde `backend/`, usa `.\mvnw.cmd spring-boot:run`. Flyway aplica las migraciones al iniciar. Abre Swagger UI y autoriza con la cuenta administrativa. [Swagger UI local](http://127.0.0.1:8080/swagger-ui/index.html)

Valida las credenciales con `GET /api/v1/session` y HTTP Basic. Crea cuentas mediante `POST /api/v1/users` con `username`, `password`, `role` y el `workerId` de una ficha existente para `WORKER`. Envía `X-Attendance-Request: 1` en las solicitudes de escritura. Usa HTTPS para acceder al backend desde otro equipo.

## Contrato PC4

| Operación | Solicitud y resultado |
| --- | --- |
| `GET /api/v1/session` | Devuelve `id`, `username`, `role` y `workerId`. El vínculo puede ser `null`. |
| `GET /api/v1/me`, `/api/v1/me/schedule`, `/api/v1/me/attendance` y `/api/v1/me/attendance/{id}` | Disponibles para los tres roles con ficha. La ficha se obtiene de la cuenta autenticada. Sin ficha, devuelven `404` con el detalle `La cuenta no tiene una ficha vinculada`. El detalle de una asistencia ajena devuelve `404`. |
| `PATCH /api/v1/users/{id}/worker` | Solo para el administrador. Envía `{"workerId":"<UUID>"}` o `{"workerId":null}` para desvincular una cuenta administrativa o de RR. HH. Devuelve la cuenta actualizada con `200`, `400` al intentar desvincular una cuenta `WORKER`, `404` si falta la cuenta o ficha y `409` si la ficha pertenece a otra cuenta. |
| `PATCH /api/v1/me/password` | Para los tres roles, con o sin ficha. Envía `currentPassword` y `newPassword` junto con HTTP Basic vigente. Devuelve `204` en caso de éxito y `400` si la clave actual es incorrecta, la nueva es inválida o ambas son iguales. Usa la nueva clave en la siguiente solicitud Basic. |

Los primeros cinco fallos consecutivos de HTTP Basic reciben el mismo `401` para usuario inexistente, clave incorrecta y cuenta inactiva. A partir del quinto fallo, las solicitudes siguientes reciben `429` durante 15 minutos. `Retry-After` indica los segundos restantes y está expuesto a los orígenes CORS autorizados. El límite se aplica a todas las solicitudes Basic y usa el nombre de usuario normalizado. Un acceso válido antes del bloqueo limpia el contador. Las solicitudes ya bloqueadas conservan el vencimiento original.

Los intentos viven en la memoria de la instancia Render, con un máximo de 4 096 nombres de usuario y caducidad de 15 minutos. Si se llena un segmento, responde `429` a nuevas identidades hasta que haya espacio. Los contadores se reinician al reemplazar el proceso. Las cuentas, los vínculos y los hashes BCrypt se conservan en PostgreSQL. La base garantiza el vínculo único y actualiza la contraseña solo si coincide el hash vigente. Flyway conserva las migraciones V1 a V7 y aplica V8 para el Sprint 2.

## Contrato del Sprint 2

Todas las rutas llevan el prefijo `/api/v1`. Usa HTTP Basic. Envía `X-Attendance-Request: 1` en escrituras. Las fechas usan `YYYY-MM-DD`.

| Operación | Acceso y contrato |
| --- | --- |
| `GET /policies` | ADMINISTRATOR y HUMAN_RESOURCES. Refrigerio, plazo de justificación, tamaño máximo de adjunto y umbrales de horas extra. |
| `GET /me/justifications`, `GET /me/justifiable` | Cuenta con ficha. La segunda operación admite `from` y `to` en un intervalo inclusivo de hasta 90 días. Por defecto consulta los últimos 90 días hasta hoy. |
| `POST /me/justifications` | Cuenta con ficha. Formulario multipart con `date`, `kind` (`LATE_ARRIVAL` o `ABSENCE`), `reason` y `file`. Devuelve 201. Admite PDF sin cifrado, JPG o PNG de hasta 5 MiB e imágenes de hasta 25 megapíxeles. |
| `GET /justifications` | ADMINISTRATOR y HUMAN_RESOURCES. Filtros opcionales `status`, `from`, `to` y `workerId`. |
| `GET /justifications/{id}` y `GET /justifications/{id}/document` | ADMINISTRATOR, HUMAN_RESOURCES o propietario. El adjunto se descarga con `Content-Disposition`. |
| `PATCH /justifications/{id}/admit` | ADMINISTRATOR. Pasa una solicitud `LATE` a `PENDING`. |
| `PATCH /justifications/{id}/decision` | ADMINISTRATOR. Recibe `{"decision":"APPROVE","comment":"Verificado"}`. `REJECT` requiere comentario. |
| `GET /reports` y `GET /reports.xlsx` | ADMINISTRATOR y HUMAN_RESOURCES. Requieren `from` y `to`. Admiten `type` y `view=summary\|detail`. El máximo es de 366 días inclusivos. El Excel usa minutos numéricos y celdas de fecha. |
| `GET /attendance.xlsx` | ADMINISTRATOR y HUMAN_RESOURCES. Requiere `date`. |

La jornada se considera inasistencia al consultar una fecha anterior al día operativo cuando la ficha estaba activa, tenía horario y carece de marcaciones. Se usa el calendario de lunes a viernes de la interfaz, sin feriados configurados. El plazo vence al terminar el tercer día hábil posterior a la incidencia. Se permite presentar después del vencimiento. La admisión, aprobación y el rechazo se registran en PostgreSQL con responsable y fecha. Se permite volver a presentar una incidencia rechazada. Aprobar conserva la incidencia y añade el indicador `justified`.

`/attendance`, `/reports/daily`, el detalle del reporte por rango y el historial personal añaden `absent` y `justified`. El historial personal conserva los campos PC4 y usa `id=null` en las inasistencias, sin crear marcaciones ficticias. El CSV diario conserva sus columnas. La migración V8 añade metadatos y adjuntos `bytea` sin modificar las tablas existentes.

## Verificar

- Ejecuta `./mvnw clean verify` desde `backend/`. En PowerShell, usa `.\mvnw.cmd clean verify`. Si tienes Node.js para Neon CLI, `npm run build` desde la raíz ejecuta la misma verificación de Maven.
- En bases PostgreSQL de prueba separadas y vacías, ejecuta `WorkSchedulePersistenceIT`, `Sprint1MigrationIT`, `AttendanceFlowIT`, `UserAccessIT` y `Sprint2IT` con `./mvnw -Dtest=NombreDeLaClase test`. La suite de migración carga V1 a V3, agrega datos de prueba y verifica la actualización a través de V8. La prueba del Sprint 2 cubre permisos, plazos, admisión y resolución, adjuntos, reportes y Excel.
- Con otra base descartable, ejecuta `python backend/scripts/demo_sprint1.py` desde la raíz a partir de las 17:40 de Lima. Usa `--username` para indicar la cuenta si corresponde. Tras reiniciar Spring Boot y PostgreSQL, repite el comando con `--verify-only` y el mismo directorio de salida.

## Despliegue gratuito

El backend está alojado en Render Free y usa PostgreSQL 18 de Neon Free. Ambos servicios están en Oregón. El servicio toma el código de `feature/dev1-backend` y usa `backend/` como contexto Docker, según `render.yaml`. Los despliegues desde Git se inician desde **Manual Deploy** en Render. `GET /healthz` da 200 después de que Spring Boot aplica las migraciones y termina la inicialización.

| Recurso | URL |
| --- | --- |
| Backend | [web-attendance-backend.onrender.com](https://web-attendance-backend.onrender.com) |
| Base de la API para frontend | [web-attendance-backend.onrender.com/api/v1](https://web-attendance-backend.onrender.com/api/v1) |
| Swagger UI | [Swagger UI](https://web-attendance-backend.onrender.com/swagger-ui/index.html) |
| Contrato OpenAPI | [OpenAPI JSON](https://web-attendance-backend.onrender.com/v3/api-docs) |
| Estado del servicio | [Health check](https://web-attendance-backend.onrender.com/healthz) |

El equipo frontend debe configurar `VITE_API_BASE_URL=https://web-attendance-backend.onrender.com/api/v1` en su entorno. En `frontend-ts`, `VITE_USE_MOCKS=false` conecta el inicio de sesión con el backend. El primer acceso después de un periodo de inactividad puede demorar mientras Render y Spring Boot arrancan. [Render Free](https://render.com/docs/free)

Desde la raíz, instala las dependencias del CLI con `npm ci`. Inicia sesión con `neon login` y vincula el proyecto existente con `neon link --org-id org-broad-field-50321993 --project-id shy-glitter-35448170 --branch production`. Ejecuta `neon config plan` para revisar el plan y `neon deploy` para aplicar `neon.ts` y descargar las variables locales. El enlace `.neon` y los archivos `.env` y `.env.local` quedan ignorados por Git.

En Render, configura estas variables desde el panel del servicio.

| Variable | Valor |
| --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<host-directo-de-Neon>/<base>?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory` |
| `SPRING_DATASOURCE_USERNAME` | Rol SQL de Neon con permisos en la base de esta aplicación |
| `SPRING_DATASOURCE_PASSWORD` | Contraseña del rol SQL, guardada en Render |
| `ATTENDANCE_ADMIN_USERNAME` | Nombre de la primera cuenta administrativa. Valor inicial `admin` |
| `ATTENDANCE_ADMIN_PASSWORD_HASH` | Hash BCrypt, necesario solo al crear el administrador inicial en una base vacía |
| `ATTENDANCE_ALLOWED_ORIGINS` | Orígenes exactos separados por comas, por ejemplo `http://localhost:5173,https://frontend.example.com` |

Toma el host, la base, el usuario y la contraseña de `DATABASE_URL_UNPOOLED`, que Neon CLI obtiene para la conexión directa. Usa el host y la base en la URL JDBC y guarda el usuario y la contraseña como secretos separados. Flyway comparte la conexión directa con el pool Hikari de Spring Boot y aplica las migraciones versionadas. Spring Boot inicializa el administrador solo cuando todavía no existen cuentas administrativas. Después puedes retirar el secreto inicial de Render y cambiar las credenciales desde la API.

El despliegue permite `http://localhost:5173`, `http://127.0.0.1:5173` y `https://web-attendance-system-five.vercel.app`. Para añadir otro origen, actualiza `ATTENDANCE_ALLOWED_ORIGINS` en **Render → Environment**, separado por comas de los demás orígenes, y selecciona **Save and deploy**. Cada origen incluye esquema y puerto cuando corresponda, sin ruta ni barra final.

Referencias oficiales [Render Free](https://render.com/docs/free), [planes de Neon](https://neon.com/docs/introduction/plans) y [TLS en pgJDBC](https://jdbc.postgresql.org/documentation/ssl/).

Consulta la [documentación técnica del Sprint 2](backend/Documentacion_Sprint_2.pdf), la [guía de integración del Sprint 2](backend/Guia_Integracion_Frontend_Sprint_2.pdf), el [informe técnico del Sprint 1](backend/Documentacion_Sprint_1.pdf), la [guía para frontend](backend/Guia_Integracion_Frontend.pdf), la [auditoría de PostgreSQL](backend/Auditoria_Base_de_Datos.pdf) y el [contrato OpenAPI](backend/openapi.json).
