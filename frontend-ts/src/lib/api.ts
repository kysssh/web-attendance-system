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
  AttendanceResponse,
  DailyAttendanceRow,
  DailyAttendanceResponse,
  ScheduleRequest,
  Session,
  UserAccount,
  UserRole,
  Worker,
  WorkerRequest,
  WorkerResponse,
  WorkerSchedule,
  WorkerType,
} from '../types/api'

/** Misma variable que el README del backend: incluye /api/v1. Producción: https://web-attendance-backend.onrender.com/api/v1 */
const BASE = (import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api/v1').replace(/\/$/, '')
let authHeader: string | null = null
let onUnauthorized: (() => void) | null = null

/** Backend dd77e57+ devuelve id y workerId; el de Sprint 1 solo username y role. */
interface BackendSessionResponse {
  id?: string
  username: string
  role: UserRole
  workerId?: string | null
}

/** Acepta el contrato nuevo (firstNames, lastNames, legacyName) y el de Sprint 1 (name). */
interface BackendWorkerResponse {
  id: string
  name?: string
  firstNames?: string
  lastNames?: string
  legacyName?: string | null
  type: WorkerType
  dni?: string | null
  active?: boolean
}

/** GET /me/attendance del backend nuevo: una jornada propia, horas en formato HH:mm. */
interface BackendPersonalAttendance {
  /** Nulo en una inasistencia (status NO_ENTRY), desde el Sprint 2. */
  id: string | null
  workerId: string
  workerType: WorkerType
  date: string
  formalStartTime?: string | null
  formalEndTime?: string | null
  toleranceMinutes: number
  entryAt?: string | null
  exitAt?: string | null
  status: 'NO_ENTRY' | 'OPEN' | 'CLOSED'
  absent?: boolean
  justified?: boolean
  earlyDepartureAuthorized: boolean
  overtimeRequested: boolean
  corrected: boolean
  corrections?: { field: 'ENTRY' | 'EXIT'; previousAt: string; newAt: string; reason: string; correctedAt?: string | null }[]
  calculations: Calculation | null
}

function splitFullName(fullName: string): { firstNames: string; lastNames: string } {
  const parts = (fullName ?? '').trim().split(/\s+/).filter(Boolean)
  if (parts.length <= 1) return { firstNames: parts[0] ?? '', lastNames: '' }
  const splitAt = Math.ceil(parts.length / 2)
  return {
    firstNames: parts.slice(0, splitAt).join(' '),
    lastNames: parts.slice(splitAt).join(' '),
  }
}

function formatTime(value?: string | null): string | null {
  return value ? value.slice(0, 5) : null
}

function mapWorker(raw: BackendWorkerResponse | WorkerResponse): Worker {
  const names = raw.firstNames != null
    ? { firstNames: raw.firstNames, lastNames: raw.lastNames ?? '' }
    : splitFullName(('name' in raw ? raw.name : undefined) ?? raw.legacyName ?? '')
  return {
    id: raw.id,
    ...names,
    type: raw.type,
    dni: raw.dni ?? null,
    active: raw.active ?? true,
  }
}

function mapPersonalAttendance(raw: BackendPersonalAttendance, me: Worker | null): DailyAttendanceRow {
  return {
    date: raw.date,
    workerId: raw.workerId,
    firstNames: me?.firstNames ?? '',
    lastNames: me?.lastNames ?? '',
    workerType: raw.workerType,
    formalStartTime: formatTime(raw.formalStartTime),
    formalEndTime: formatTime(raw.formalEndTime),
    toleranceMinutes: raw.toleranceMinutes,
    attendanceId: raw.id,
    entryAt: raw.entryAt ?? null,
    exitAt: raw.exitAt ?? null,
    status: raw.status,
    absent: raw.absent ?? raw.status === 'NO_ENTRY',
    earlyDepartureAuthorized: raw.earlyDepartureAuthorized,
    overtimeRequested: raw.overtimeRequested,
    corrected: raw.corrected,
    corrections: raw.corrections ?? [],
    calculations: raw.calculations,
  }
}

export function mapAttendanceRow(raw: DailyAttendanceResponse | AttendanceResponse, worker?: Worker): DailyAttendanceRow {
  const attendanceId = 'id' in raw ? raw.id : raw.attendanceId
  const firstNames = 'firstNames' in raw ? raw.firstNames : undefined
  const lastNames = 'lastNames' in raw ? raw.lastNames : undefined
  const fallbackName = worker
    ? { firstNames: worker.firstNames, lastNames: worker.lastNames }
    : splitFullName('legacyName' in raw ? raw.legacyName ?? '' : '')
  return {
    date: raw.date,
    workerId: raw.workerId,
    firstNames: firstNames ?? fallbackName.firstNames,
    lastNames: lastNames ?? fallbackName.lastNames,
    workerType: raw.workerType,
    formalStartTime: formatTime(raw.formalStartTime),
    formalEndTime: formatTime(raw.formalEndTime),
    toleranceMinutes: raw.toleranceMinutes,
    attendanceId,
    entryAt: raw.entryAt ?? null,
    exitAt: raw.exitAt ?? null,
    status: raw.status,
    earlyDepartureAuthorized: raw.earlyDepartureAuthorized,
    overtimeRequested: raw.overtimeRequested,
    corrected: raw.corrected,
    corrections: raw.corrections ?? [],
    calculations: raw.calculations,
    ...('absent' in raw && raw.absent !== undefined ? { absent: raw.absent } : {}),
    ...('justified' in raw && raw.justified !== undefined ? { justified: raw.justified } : {}),
    ...('requiresReview' in raw && raw.requiresReview !== undefined ? { requiresReview: raw.requiresReview } : {}),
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

/** Render Free tarda hasta un minuto en despertar; pasado este límite se informa en lugar de esperar sin fin. */
const TIMEOUT_MS = 90_000

export interface ReportQuery {
  from: string
  to: string
  type?: WorkerType
}

/** Fila de GET /reports?view=summary: totales de una ficha en el rango. */
export interface RangeSummaryRow {
  workerId: string
  firstNames?: string
  lastNames?: string
  legacyName?: string | null
  workerType: WorkerType
  closedDays: number
  openDays: number
  absentDays: number
  lateCount: number
  justifiedAbsences: number
  justifiedLateCount: number
  workedSeconds: number
  normalSeconds: number
  recognizedOvertimeSeconds: number
  unrequestedOvertimeSeconds: number
  lostSeconds: number
  unworkedAuthorizedSeconds: number
}

export interface RangeReportSummary {
  from: string
  to: string
  workdays: number
  rows: RangeSummaryRow[]
  totals?: Partial<RangeSummaryRow>
}

export interface DailyReportSummary {
  date: string
  rows: DailyAttendanceResponse[]
  finalizedRows?: number
  pendingRows?: number
}

function reportParams(q: ReportQuery, view: 'summary' | 'detail') {
  const p = new URLSearchParams({ from: q.from, to: q.to, view })
  if (q.type) p.set('type', q.type)
  return p.toString()
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const write = init.method && init.method !== 'GET'
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), TIMEOUT_MS)
  let res: Response
  try {
    res = await fetch(`${BASE}${path}`, {
      ...init,
      signal: controller.signal,
      headers: {
        Accept: 'application/json',
        ...(init.body ? { 'Content-Type': 'application/json' } : {}),
        ...(write ? { 'X-Attendance-Request': '1' } : {}),
        ...(authHeader ? { Authorization: authHeader } : {}),
        ...init.headers,
      },
    })
  } catch (e) {
    clearTimeout(timer)
    if (e instanceof DOMException && e.name === 'AbortError') {
      throw new ApiError(408, 'El servidor no respondió a tiempo. Puede estar activándose; inténtalo otra vez en un minuto.')
    }
    throw new ApiError(0, 'No se pudo conectar con el servidor. Revisa tu conexión e inténtalo otra vez.')
  }
  clearTimeout(timer)
  if (!res.ok) {
    const problem = await res.json().catch(() => null)
    if (res.status === 401 && path !== '/session') onUnauthorized?.()
    throw new ApiError(res.status, problem?.detail ?? `Error ${res.status}`)
  }
  return res.status === 204 ? (undefined as T) : res.json()
}

/** Descarga un archivo (XLSX o CSV) con las credenciales y lo guarda con el nombre de Content-Disposition. */
async function download(path: string, fallbackName: string): Promise<string> {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), TIMEOUT_MS)
  try {
    let res: Response
    try {
      res = await fetch(`${BASE}${path}`, { signal: controller.signal, headers: { Accept: '*/*', ...(authHeader ? { Authorization: authHeader } : {}) } })
    } catch {
      throw new ApiError(0, 'No se pudo descargar el archivo. Revisa tu conexión e inténtalo otra vez.')
    }
    if (!res.ok) {
      const problem = await res.json().catch(() => null)
      if (res.status === 401) onUnauthorized?.()
      throw new ApiError(res.status, problem?.detail ?? `Error ${res.status}`)
    }
    const disposition = res.headers.get('Content-Disposition') ?? ''
    const name = /filename\*?=(?:UTF-8'')?"?([^";]+)"?/i.exec(disposition)?.[1] ?? fallbackName
    // El límite de tiempo sigue activo mientras se lee el cuerpo: un servidor que se detiene a mitad no deja la descarga colgada.
    let blob: Blob
    try {
      blob = await res.blob()
    } catch {
      throw new ApiError(408, 'La descarga se interrumpió. Inténtalo otra vez.')
    }
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = decodeURIComponent(name)
    a.click()
    setTimeout(() => URL.revokeObjectURL(url), 1000)
    return a.download
  } finally {
    clearTimeout(timer)
  }
}

const json = (method: string, body: unknown): RequestInit => ({ method, body: JSON.stringify(body) })

export const api = {
  /** "Iniciar sesión": adapta { username, role } del backend v1 al contrato Session de la UI. */
  session: async (): Promise<Session> => {
    const raw = await request<BackendSessionResponse>('/session')
    return {
      id: raw.id ?? raw.username,
      username: raw.username,
      role: raw.role,
      workerId: raw.workerId ?? null,
    }
  },

  // Mi cuenta: toda cuenta con ficha vinculada (backend 946e6c6). 404 si la cuenta no tiene ficha.
  me: async (): Promise<Worker> => mapWorker(await request<BackendWorkerResponse>('/me')),
  mySchedule: () => request<WorkerSchedule>('/me/schedule'),
  /** Jornadas propias en un intervalo inclusivo de hasta 90 días. */
  myAttendance: async (from: string, to: string, me: Worker | null = null): Promise<DailyAttendanceRow[]> => {
    const list = await request<BackendPersonalAttendance[]>(`/me/attendance?from=${from}&to=${to}`)
    return list.map((item) => mapPersonalAttendance(item, me))
  },
  /** PATCH /me/password: 204 si cambia; 400 si la contraseña actual no coincide o la nueva no cumple las reglas. */
  changeMyPassword: (currentPassword: string, newPassword: string) => request<void>('/me/password', json('PATCH', { currentPassword, newPassword })),

  // Cuentas de acceso (solo Administrador, backend 946e6c6).
  users: () => request<UserAccount[]>('/users'),
  createUser: (body: { username: string; password: string; role: UserRole; workerId: string | null }) => request<UserAccount>('/users', json('POST', body)),
  resetPassword: (id: string, password: string) => request<UserAccount>(`/users/${id}/password`, json('PATCH', { password })),
  setUserActive: (id: string, active: boolean) => request<UserAccount>(`/users/${id}/status`, json('PATCH', { active })),
  /** Vincula una ficha libre o la quita (null) en cuentas ADMINISTRATOR o HUMAN_RESOURCES. 409 si la ficha ya tiene cuenta. */
  linkWorker: (id: string, workerId: string | null) => request<UserAccount>(`/users/${id}/worker`, json('PATCH', { workerId })),

  workerSchedule: (id: string) => request<WorkerSchedule>(`/workers/${id}/schedule`),
  updateWorkerSchedule: (id: string, body: ScheduleRequest) => request<WorkerSchedule>(`/workers/${id}/schedule`, json('PUT', body)),
  workerScheduleHistory: (id: string) => request<WorkerSchedule[]>(`/workers/${id}/schedule/history`),

  // Fichas de colaboradores.
  workers: async (): Promise<Worker[]> => {
    const list = await request<WorkerResponse[]>('/workers')
    return list.map(mapWorker)
  },
  createWorker: async (body: WorkerRequest): Promise<Worker> => mapWorker(await request<WorkerResponse>('/workers', json('POST', body))),
  updateWorker: async (id: string, body: WorkerRequest): Promise<Worker> =>
    mapWorker(await request<WorkerResponse>(`/workers/${id}`, json('PUT', body))),

  // Asistencia diaria y marcaciones administrativas.
  attendanceOn: async (date: string): Promise<DailyAttendanceRow[]> => {
    const list = await request<DailyAttendanceResponse[]>(`/attendance?date=${encodeURIComponent(date)}`)
    return list.map((item) => mapAttendanceRow(item))
  },
  checkIn: async (worker: Worker, at: string): Promise<DailyAttendanceRow> => {
    const updated = await request<AttendanceResponse>('/attendance/check-in', json('POST', { workerId: worker.id, at }))
    return mapAttendanceRow(updated, worker)
  },
  checkOut: async (
    attendanceId: string,
    body: { at: string; earlyDepartureAuthorized: boolean; overtimeRequested: boolean },
    worker: Worker,
  ): Promise<DailyAttendanceRow> => {
    const updated = await request<AttendanceResponse>('/attendance/check-out', json('POST', { attendanceId, ...body }))
    return mapAttendanceRow(updated, worker)
  },
  correctMark: async (
    id: string,
    body: { field: 'ENTRY' | 'EXIT'; at: string; reason: string },
    worker: Worker,
  ): Promise<DailyAttendanceRow> => {
    const updated = await request<AttendanceResponse>(`/attendance/${id}/marks`, json('PATCH', body))
    return mapAttendanceRow(updated, worker)
  },
  // Reportes (Administrador y RR.HH.). El rango admite hasta 366 días.
  reportSummary: (q: ReportQuery) => request<RangeReportSummary>(`/reports?${reportParams(q, 'summary')}`),
  reportDetail: async (q: ReportQuery): Promise<DailyAttendanceRow[]> => {
    const res = await request<{ rows: DailyAttendanceResponse[] }>(`/reports?${reportParams(q, 'detail')}`)
    return res.rows.map((r) => mapAttendanceRow(r))
  },
  dailyReport: (date: string) => request<DailyReportSummary>(`/reports/daily?date=${date}`),
  downloadReportXlsx: (q: ReportQuery, view: 'summary' | 'detail') =>
    download(`/reports.xlsx?${reportParams(q, view)}`, `reporte-${view}-${q.from}_${q.to}.xlsx`),
  downloadDailyCsv: (date: string) => download(`/reports/daily.csv?date=${date}`, `reporte-diario-${date}.csv`),
}
