/**
 * Cliente HTTP del backend. Las vistas todavía usan src/mocks/data.ts; al conectar una vista,
 * reemplazar la función del mock por la de aquí con la misma forma de datos.
 *
 * Autenticación: HTTP Basic (backend dd77e57). Las credenciales viven solo en memoria; al recargar
 * la página se vuelve a pedir el inicio de sesión. Si el backend pasa a token (Bearer), solo cambia
 * `setCredentials` y la cabecera de `request`.
 */
import type { DailyAttendanceRow, Session, UserAccount, UserRole, Worker, WorkerSchedule } from '../types/api'

/** Misma variable que el README del backend: incluye /api/v1. Producción: https://web-attendance-backend.onrender.com/api/v1 */
const BASE = (import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api/v1').replace(/\/$/, '')
let authHeader: string | null = null
let onUnauthorized: (() => void) | null = null

export function setCredentials(username: string, password: string) {
  const bytes = new TextEncoder().encode(`${username}:${password}`)
  authHeader = `Basic ${btoa(String.fromCharCode(...bytes))}`
}

export function clearCredentials() {
  authHeader = null
}

/** El proveedor de sesión se registra aquí para cerrar la sesión si el backend responde 401. */
export function handleUnauthorized(callback: (() => void) | null) {
  onUnauthorized = callback
}

export class ApiError extends Error {
  readonly status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const write = init.method && init.method !== 'GET'
  let res: Response
  try {
    res = await fetch(`${BASE}${path}`, {
      ...init,
      headers: {
        Accept: 'application/json',
        ...(init.body ? { 'Content-Type': 'application/json' } : {}),
        ...(write ? { 'X-Attendance-Request': '1' } : {}),
        ...(authHeader ? { Authorization: authHeader } : {}),
        ...init.headers,
      },
    })
  } catch {
    throw new ApiError(0, 'No se pudo conectar con el servidor. Revisa tu conexión e inténtalo otra vez.')
  }
  if (!res.ok) {
    const problem = await res.json().catch(() => null)
    if (res.status === 401 && path !== '/session') onUnauthorized?.()
    throw new ApiError(res.status, problem?.detail ?? `Error ${res.status}`)
  }
  return res.status === 204 ? (undefined as T) : res.json()
}

const json = (method: string, body: unknown): RequestInit => ({ method, body: JSON.stringify(body) })

export const api = {
  /** "Iniciar sesión": valida las credenciales y devuelve rol y ficha vinculada. */
  session: () => request<Session>('/session'),

  // Mi cuenta: toda cuenta con ficha vinculada (pendiente en el backend para ADMINISTRATOR y HUMAN_RESOURCES).
  me: () => request<Worker>('/me'),
  mySchedule: () => request<WorkerSchedule>('/me/schedule'),
  myAttendance: (from: string, to: string) => request<DailyAttendanceRow[]>(`/me/attendance?from=${from}&to=${to}`),
  /** Propuesto: PATCH /api/v1/me/password con la contraseña actual (aún no existe). */
  changeMyPassword: (currentPassword: string, newPassword: string) => request<void>('/me/password', json('PATCH', { currentPassword, newPassword })),

  // Cuentas de acceso (solo Administrador).
  users: () => request<UserAccount[]>('/users'),
  createUser: (body: { username: string; password: string; role: UserRole; workerId: string | null }) => request<UserAccount>('/users', json('POST', body)),
  resetPassword: (id: string, password: string) => request<void>(`/users/${id}/password`, json('PATCH', { password })),
  setUserActive: (id: string, active: boolean) => request<UserAccount>(`/users/${id}/status`, json('PATCH', { active })),
  /** Propuesto: PATCH /api/v1/users/{id}/worker para vincular o cambiar la ficha (aún no existe). */
  linkWorker: (id: string, workerId: string | null) => request<UserAccount>(`/users/${id}/worker`, json('PATCH', { workerId })),

  workers: () => request<Worker[]>('/workers'),
  attendanceOn: (date: string) => request<DailyAttendanceRow[]>(`/attendance?date=${date}`),
  checkIn: (workerId: string, at?: string) => request('/attendance/check-in', json('POST', { workerId, at })),
  checkOut: (attendanceId: string, body: { at?: string; earlyDepartureAuthorized: boolean; overtimeRequested: boolean }) =>
    request('/attendance/check-out', json('POST', { attendanceId, ...body })),
  correctMark: (id: string, body: { field: 'ENTRY' | 'EXIT'; at: string; reason: string }) => request(`/attendance/${id}/marks`, json('PATCH', body)),
  dailyReportCsvUrl: (date: string) => `${BASE}/reports/daily.csv?date=${date}`,
}
