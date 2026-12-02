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

El proyecto usa PostgreSQL 18 de Neon Free en Oregón. Para alojar el backend, usa un Web Service Render Free en la misma región, en un espacio sin método de pago para mantener el presupuesto en S/ 0. El Blueprint `render.yaml` usa `feature/dev1-backend` como origen y `backend/` como contexto Docker. Render asigna `PORT`. `GET /healthz` da 200 después de que Spring Boot aplica las migraciones y termina la inicialización.

Desde la raíz, instala las dependencias del CLI con `npm ci`. Inicia sesión con `neon login` y vincula el proyecto existente con `neon link --org-id org-broad-field-50321993 --project-id shy-glitter-35448170 --branch production`. Ejecuta `neon config plan` para revisar el plan y `neon deploy` para aplicar `neon.ts` y descargar las variables locales. El enlace `.neon` y los archivos `.env` y `.env.local` quedan ignorados por Git.

En Render, configura estas variables desde el panel del servicio.

| Variable | Valor |
| --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<host-directo-de-Neon>/<base>?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory` |
| `SPRING_DATASOURCE_USERNAME` | Rol SQL de Neon con permisos en la base de esta aplicación |
| `SPRING_DATASOURCE_PASSWORD` | Contraseña del rol SQL, guardada en Render |
| `ATTENDANCE_ADMIN_USERNAME` | Nombre de la primera cuenta administrativa. Valor inicial `admin` |
| `ATTENDANCE_ADMIN_PASSWORD_HASH` | Hash BCrypt de la contraseña inicial, guardado en Render |
| `ATTENDANCE_ALLOWED_ORIGINS` | Orígenes exactos separados por comas, por ejemplo `http://localhost:5173,https://frontend.example.com` |

Toma el host, la base, el usuario y la contraseña de `DATABASE_URL_UNPOOLED`, que Neon CLI obtiene para la conexión directa. Usa el host y la base en la URL JDBC y guarda el usuario y la contraseña como secretos separados. Flyway comparte la conexión directa con el pool Hikari de Spring Boot y aplica las migraciones versionadas. Spring Boot inicializa el administrador solo cuando todavía no existen cuentas administrativas. Después puedes retirar el secreto inicial de Render y cambiar las credenciales desde la API.

Para actualizar CORS, edita `ATTENDANCE_ALLOWED_ORIGINS` en el panel de Render, guarda y aplica un despliegue con la configuración actualizada. Cada origen incluye esquema y puerto cuando corresponda, sin ruta ni barra final.

Render muestra el dominio asignado al servicio. Sobre ese dominio HTTPS, la API usa `/api/v1` y Swagger UI usa `/swagger-ui/index.html`.

Referencias oficiales [Render Free](https://render.com/docs/free), [planes de Neon](https://neon.com/docs/introduction/plans) y [TLS en pgJDBC](https://jdbc.postgresql.org/documentation/ssl/).

Consulta el [informe técnico](backend/Documentacion_Sprint_1.pdf), la [guía para frontend](backend/Guia_Integracion_Frontend.pdf), la [auditoría de PostgreSQL](backend/Auditoria_Base_de_Datos.pdf) y el [contrato OpenAPI](backend/openapi.json).
