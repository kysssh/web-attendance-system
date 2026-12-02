# frontend-ts

Interfaz del Sistema Web de Control de Asistencia (Team Dev 2), hecha con React 19, Vite, TypeScript y Tailwind CSS v4.

## Ejecutar

1. `npm install`
2. `npm run dev` y abrir http://localhost:5173

## Estado

- Usa datos de prueba (`src/mocks/data.ts`); todavía no llama al backend.
- El cliente de la API ya está listo en `src/lib/api.ts`. La URL del backend se toma de `VITE_API_URL` (ver `.env.example`).
- El selector "Ver como" simula los perfiles Administrador, RR.HH. y Colaborador hasta que exista el inicio de sesión.

## Estructura

- `src/components/ui`: componentes reutilizables (botones, etiquetas, paneles, modales, cinta de jornada).
- `src/features/*`: una carpeta por vista (asistencia, colaboradores, justificaciones, políticas, reporte, mi cuenta).
- `src/lib`: formato, reglas de dominio, roles y cliente de la API.
- `src/types/api.ts`: tipos del contrato con el backend.
