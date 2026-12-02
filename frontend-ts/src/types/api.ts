/**
 * Tipos que reflejan el contrato de la API (backend/openapi.json, rama feature/dev1-backend, commit dd77e57).
 * Si el backend cambia un campo, se cambia aquí primero.
 */

export type WorkerType = 'ADMINISTRATIVE' | 'TEACHER' | 'LABORER'
export type AttendanceStatus = 'NO_ENTRY' | 'OPEN' | 'CLOSED'
export type UserRole = 'ADMINISTRATOR' | 'HUMAN_RESOURCES' | 'WORKER'

export interface Worker {
  id: string
  firstNames: string
  lastNames: string
  type: WorkerType
  dni: string | null
  active: boolean
}

export interface Calculation {
  presenceSeconds: number
  workedSeconds: number
  normalSeconds: number
  lunchDeductionSeconds: number
  lateSeconds: number
  lostSeconds: number
  unworkedAuthorizedSeconds: number
  potentialOvertimeSeconds: number
  recognizedOvertimeSeconds: number
}

export interface Correction {
  id?: string
  field: 'ENTRY' | 'EXIT'
  previousDate?: string
  previousAt: string
  newDate?: string
  newAt: string
  reason: string
  correctedAt?: string | null
  correctedBy?: string
  correctedByUserId?: string | null
}

export interface WorkerRequest {
  firstNames: string
  lastNames: string
  type: WorkerType
  dni?: string
  active?: boolean
}

export interface WorkerResponse {
  id: string
  firstNames: string
  lastNames: string
  type: WorkerType
  dni?: string
  active: boolean
  legacyName?: string
}

export interface ScheduleRequest {
  startTime: string
  endTime: string
  toleranceMinutes: number
  effectiveFrom: string
}

export type ScheduleResponse = WorkerSchedule
export type CalculationResponse = Calculation
export type CorrectionResponse = Correction

export interface AttendanceResponse {
  id: string
  workerId: string
  workerType: WorkerType
  date: string
  scheduleId?: string
  formalStartTime?: string | null
  formalEndTime?: string | null
  toleranceMinutes: number
  entryAt?: string | null
  exitAt?: string | null
  status: AttendanceStatus
  earlyDepartureAuthorized: boolean
  overtimeRequested: boolean
  corrected: boolean
  corrections: CorrectionResponse[]
  calculations: CalculationResponse | null
  absent?: boolean
  justified?: boolean
}

export interface DailyAttendanceResponse {
  date: string
  workerId: string
  firstNames?: string
  lastNames?: string
  legacyName?: string
  workerType: WorkerType
  scheduleId?: string
  formalStartTime?: string | null
  formalEndTime?: string | null
  toleranceMinutes: number
  attendanceId: string | null
  attendanceIds?: string[]
  entryAt?: string | null
  exitAt?: string | null
  status: AttendanceStatus
  earlyDepartureAuthorized: boolean
  overtimeRequested: boolean
  corrected: boolean
  requiresReview?: boolean
  calculations: CalculationResponse | null
  absent?: boolean
  justified?: boolean
  corrections?: CorrectionResponse[]
}

/** Una fila de GET /api/v1/attendance?date= (una por colaborador activo). */
export interface DailyAttendanceRow {
  date: string
  workerId: string
  firstNames: string
  lastNames: string
  workerType: WorkerType
  formalStartTime: string | null
  formalEndTime: string | null
  toleranceMinutes: number
  attendanceId: string | null
  entryAt: string | null
  exitAt: string | null
  status: AttendanceStatus
  earlyDepartureAuthorized: boolean
  overtimeRequested: boolean
  corrected: boolean
  corrections: Correction[]
  /** Solo en esta maqueta: inasistencia confirmada (pendiente de definir en el backend). */
  absent?: boolean
  justified?: boolean
  requiresReview?: boolean
  calculations: Calculation | null
}

export interface WorkerSchedule {
  id?: string
  workerId: string
  startTime: string
  endTime: string
  toleranceMinutes: number
  effectiveFrom: string
  superseded?: boolean
}

/** Aún no existe en el backend (cambio 11 de la guía). Se usa con datos de prueba. */
export type JustificationStatus = 'PENDING' | 'LATE' | 'APPROVED' | 'REJECTED'
export interface Justification {
  id: string
  workerId: string
  date: string
  kind: 'Tardanza' | 'Inasistencia'
  minutes: number
  reason: string
  fileName: string
  sentAt: string
  dueDate: string
  status: JustificationStatus
  admitted?: boolean
  resolutionComment?: string
  history: string[]
}

/** Respuesta de GET /api/v1/session. `workerId` es la ficha vinculada; si existe, la cuenta tiene "Mi cuenta". */
export interface Session {
  id: string
  username: string
  role: UserRole
  workerId: string | null
}

/** Respuesta de GET /api/v1/users (solo Administrador). */
export interface UserAccount {
  id: string
  username: string
  role: UserRole
  active: boolean
  workerId: string | null
  createdAt: string
}
