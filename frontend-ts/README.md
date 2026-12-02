# frontend-ts

Interfaz del Sistema Web de Control de Asistencia (Team Dev 2), hecha con React 19, Vite, TypeScript y Tailwind CSS v4.

## Ejecutar

1. `npm install`
2. `npm run dev` y abrir http://localhost:5173

## Estado

- Usa datos de prueba (`src/mocks/data.ts`); todavía no llama al backend.
- El cliente de la API ya está listo en `src/lib/api.ts`. La URL del backend se toma de `VITE_API_BASE_URL`, con `/api/v1` incluido; el backend desplegado está en `https://web-attendance-backend.onrender.com/api/v1` (ver `.env.example`).
- Inicio de sesión: pantalla propia con usuario y contraseña (`src/features/login`). La sesión vive solo en memoria (`src/auth`); al recargar se vuelve a pedir.
- Modo prototipo (`VITE_USE_MOCKS=true`, por defecto): cuentas de prueba `admin`, `cquispe`, `jsalazar` y `soporte`, todas con la contraseña `Asistencia2026`.
- Con `VITE_USE_MOCKS=false`, el login valida contra `GET /api/v1/session` del backend (HTTP Basic). Las vistas siguen con datos de prueba hasta conectarlas.

## Estructura

- `src/components/ui`: componentes reutilizables (botones, etiquetas, paneles, modales, cinta de jornada).
- `src/features/*`: una carpeta por vista (asistencia, colaboradores, justificaciones, políticas, reporte, mi cuenta).
- `src/auth`: sesión, inicio y cierre de sesión.
- `src/lib`: formato, reglas de dominio, roles y cliente de la API.
- `src/types/api.ts`: tipos del contrato con el backend.
