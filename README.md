# web-attendance-system

Backend del Sistema Web de Control de Asistencia. El administrador gestiona fichas, horarios, marcaciones y cuentas. Los laboradores pueden consultar su información personal y Recursos Humanos tiene acceso de lectura general.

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

## Verificar

- Ejecuta `./mvnw clean verify` desde `backend/`. En PowerShell, usa `.\mvnw.cmd clean verify`. Si tienes Node.js para Neon CLI, `npm run build` desde la raíz ejecuta la misma verificación de Maven.
- En bases PostgreSQL de prueba separadas y vacías, ejecuta `WorkSchedulePersistenceIT`, `Sprint1MigrationIT`, `AttendanceFlowIT` y `UserAccessIT` con `./mvnw -Dtest=NombreDeLaClase test`. La suite de migración carga V1 a V3, agrega datos de prueba y verifica la actualización pasando por V6 y V7.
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

El equipo frontend debe configurar `VITE_API_BASE_URL=https://web-attendance-backend.onrender.com/api/v1` en su entorno. Para comprobar la integración, solicita `GET /api/v1/session` con HTTP Basic. Las solicitudes de escritura requieren además `X-Attendance-Request: 1`. Render Free puede tardar alrededor de un minuto en responder a la primera solicitud después de un periodo de inactividad. [Render Free](https://render.com/docs/free)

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

El despliegue permite `http://localhost:5173` y `http://127.0.0.1:5173`. Cuando exista una URL del frontend, agrega su origen exacto a `ATTENDANCE_ALLOWED_ORIGINS` en **Render → Environment**, separado por comas de los demás orígenes, y selecciona **Save and deploy**. Cada origen incluye esquema y puerto cuando corresponda, sin ruta ni barra final.

Referencias oficiales [Render Free](https://render.com/docs/free), [planes de Neon](https://neon.com/docs/introduction/plans) y [TLS en pgJDBC](https://jdbc.postgresql.org/documentation/ssl/).

Consulta el [informe técnico](backend/Documentacion_Sprint_1.pdf), la [guía para frontend](backend/Guia_Integracion_Frontend.pdf), la [auditoría de PostgreSQL](backend/Auditoria_Base_de_Datos.pdf) y el [contrato OpenAPI](backend/openapi.json).
