/**
 * Cliente HTTP del backend. Las vistas todavía usan src/mocks/data.ts; al conectar una vista,
 * reemplazar la función del mock por la de aquí con la misma forma de datos.
 *
 * Autenticación: HTTP Basic (backend dd77e57). Las credenciales viven solo en memoria; al recargar
 * la página se vuelve a pedir el inicio de sesión. Si el backend pasa a token (Bearer), solo cambia
 * `setCredentials` y la cabecera de `request`.
 */
import type {
  Calculation,
  DailyAttendanceRow,
  Session,
  UserAccount,
  UserRole,
  Worker,
  WorkerSchedule,
  WorkerType,
} from '../types/api'

/** Misma variable que el README del backend: incluye /api/v1. Producción: https://web-attendance-backend.onrender.com/api/v1 */
const BASE = (import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api/v1').replace(/\/$/, '')
let authHeader: string | null = null
let onUnauthorized: (() => void) | null = null

interface BackendSessionResponse {
  username: string
  role: UserRole
}

export interface BackendScheduleResponse {
  startTime: string
  endTime: string
}

interface BackendWorkerResponse {
  id: string
  firstNames?: string
  lastNames?: string
  dni?: string | null
  active?: boolean
  name?: string
  type: WorkerType
}

export interface BackendWorkerRegistrationResponse extends BackendWorkerResponse {
  initialPassword: string
}

interface BackendCalculationsResponse {
  presenceSeconds: number
  computableSeconds: number
  lunchDeductionSeconds: number
  lunchStatus: string
  earlyDepartureSeconds: number
  potentialOvertimeSeconds: number
  recognizedOvertimeSeconds: number | null
  overtimeStatus: string
  overtimePolicy: string
}

interface BackendAttendanceResponse {
  id: string
  workerId: string
  firstNames?: string
  lastNames?: string
  workerType: WorkerType
  formalStartTime: string
  formalEndTime: string
  entryAt: string
  exitAt: string | null
  calculations: BackendCalculationsResponse | null
}

function splitFullName(fullName?: string): { firstNames: string; lastNames: string } {
  const parts = (fullName ?? '').trim().split(/\s+/).filter(Boolean)
  if (parts.length <= 1) return { firstNames: parts[0] ?? '', lastNames: '' }
  const splitAt = Math.ceil(parts.length / 2)
  return {
    firstNames: parts.slice(0, splitAt).join(' '),
    lastNames: parts.slice(splitAt).join(' '),
  }
}

function mapWorker(raw: BackendWorkerResponse): Worker {
  const legacyName = splitFullName(raw.name)
  return {
    id: raw.id,
    firstNames: raw.firstNames ?? legacyName.firstNames,
    lastNames: raw.lastNames ?? legacyName.lastNames,
    type: raw.type,
    dni: raw.dni ?? null,
    active: raw.active ?? true,
  }
}

function mapCalculations(raw: BackendCalculationsResponse | null): Calculation | null {
  if (!raw) return null
  const recognized = raw.recognizedOvertimeSeconds ?? 0
  return {
    presenceSeconds: raw.presenceSeconds,
    workedSeconds: raw.computableSeconds,
    normalSeconds: Math.max(0, raw.computableSeconds - recognized),
    lunchDeductionSeconds: raw.lunchDeductionSeconds,
    lateSeconds: 0,
    lostSeconds: raw.earlyDepartureSeconds,
    unworkedAuthorizedSeconds: 0,
    potentialOvertimeSeconds: raw.potentialOvertimeSeconds,
    recognizedOvertimeSeconds: recognized,
  }
}

export function mapAttendanceRow(raw: BackendAttendanceResponse, worker?: Worker): DailyAttendanceRow {
  const fallbackName = worker
    ? { firstNames: worker.firstNames, lastNames: worker.lastNames }
    : splitFullName(raw.workerId)
  return {
    date: raw.entryAt.slice(0, 10),
    workerId: raw.workerId,
    firstNames: raw.firstNames ?? fallbackName.firstNames,
    lastNames: raw.lastNames ?? fallbackName.lastNames,
    workerType: raw.workerType,
    formalStartTime: raw.formalStartTime.slice(0, 5),
    formalEndTime: raw.formalEndTime.slice(0, 5),
    toleranceMinutes: 0,
    attendanceId: raw.id,
    entryAt: raw.entryAt.slice(11, 16),
    exitAt: raw.exitAt ? raw.exitAt.slice(11, 16) : null,
    status: raw.exitAt ? 'CLOSED' : 'OPEN',
    earlyDepartureAuthorized: false,
    overtimeRequested: (raw.calculations?.recognizedOvertimeSeconds ?? 0) > 0,
    corrected: false,
    corrections: [],
    calculations: mapCalculations(raw.calculations),
  }
}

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
  /** "Iniciar sesión": adapta { username, role } del backend v1 al contrato Session de la UI. */
  session: async (): Promise<Session> => {
    const raw = await request<BackendSessionResponse>('/session')
    return {
      id: raw.username,
      username: raw.username,
      role: raw.role,
      workerId: raw.role === 'WORKER' ? raw.username : null,
    }
  },

  // Mi cuenta (endpoints /me pendientes en Sprint 2; checkInSelf disponible en Sprint 1 para WORKER).
  me: () => request<Worker>('/me'),
  mySchedule: () => request<WorkerSchedule>('/me/schedule'),
  myAttendance: (from: string, to: string) => request<DailyAttendanceRow[]>(`/me/attendance?from=${from}&to=${to}`),
  /** Propuesto: PATCH /api/v1/me/password con la contraseña actual (aún no existe). */
  changeMyPassword: (currentPassword: string, newPassword: string) => request<void>('/me/password', json('PATCH', { currentPassword, newPassword })),
  checkInSelf: () => request<BackendAttendanceResponse>('/attendance/check-in', { method: 'POST' }),

  // Cuentas de acceso (pendiente en Sprint 2).
  users: () => request<UserAccount[]>('/users'),
  createUser: (body: { username: string; password: string; role: UserRole; workerId: string | null }) => request<UserAccount>('/users', json('POST', body)),
  resetPassword: (id: string, password: string) => request<void>(`/users/${id}/password`, json('PATCH', { password })),
  setUserActive: (id: string, active: boolean) => request<UserAccount>(`/users/${id}/status`, json('PATCH', { active })),
  /** Propuesto: PATCH /api/v1/users/{id}/worker para vincular o cambiar la ficha (aún no existe). */
  linkWorker: (id: string, workerId: string | null) => request<UserAccount>(`/users/${id}/worker`, json('PATCH', { workerId })),

  // Horario formal global (GET/POST/PUT /api/v1/schedule).
  schedule: () => request<BackendScheduleResponse>('/schedule'),
  createSchedule: (body: BackendScheduleResponse) => request<BackendScheduleResponse>('/schedule', json('POST', body)),
  updateSchedule: (body: BackendScheduleResponse) => request<BackendScheduleResponse>('/schedule', json('PUT', body)),

  // Colaboradores (GET/POST /api/v1/workers).
  workers: async (): Promise<Worker[]> => {
    const list = await request<BackendWorkerResponse[]>('/workers')
    return list.map(mapWorker)
  },
  createWorker: async (body: { firstNames: string; lastNames: string; type: WorkerType }): Promise<{ worker: Worker; initialPassword: string }> => {
    const name = `${body.firstNames.trim()} ${body.lastNames.trim()}`.trim()
    const created = await request<BackendWorkerRegistrationResponse>('/workers', json('POST', { name, type: body.type }))
    return { worker: mapWorker(created), initialPassword: created.initialPassword }
  },

  // Asistencia (GET /api/v1/attendance y POST /api/v1/attendance/check-out).
  attendanceList: async (workersById?: Map<string, Worker>): Promise<DailyAttendanceRow[]> => {
    const list = await request<BackendAttendanceResponse[]>('/attendance')
    return list.map((item) => mapAttendanceRow(item, workersById?.get(item.workerId)))
  },
  attendanceOn: (date: string) => request<DailyAttendanceRow[]>(`/attendance?date=${date}`),
  checkIn: (workerId: string, at?: string) => request('/attendance/check-in', json('POST', { workerId, at })),
  checkOut: async (attendanceId: string, worker?: Worker): Promise<DailyAttendanceRow> => {
    const updated = await request<BackendAttendanceResponse>('/attendance/check-out', json('POST', { attendanceId }))
    return mapAttendanceRow(updated, worker)
  },
  correctMark: (id: string, body: { field: 'ENTRY' | 'EXIT'; at: string; reason: string }) => request(`/attendance/${id}/marks`, json('PATCH', body)),
  dailyReportCsvUrl: (date: string) => `${BASE}/reports/daily.csv?date=${date}`,
}
