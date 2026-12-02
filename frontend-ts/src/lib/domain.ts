import type { AttendanceStatus, JustificationStatus, WorkerType } from '../types/api'

/** Términos de la interfaz en un solo lugar: cambiar aquí si el equipo elige otra palabra. */
export const TERM = { person: 'colaborador', people: 'Laboradores' } as const

export const WORKER_TYPES: Record<
  WorkerType,
  { code: string; name: string; symbol: string; overtimeThresholdMin: number; rule: string; badge: string }
> = {
  ADMINISTRATIVE: {
    code: 'ADM',
    name: 'Administrativo',
    symbol: '●',
    overtimeThresholdMin: 120,
    rule: 'Desde 2 h después de la salida (al llegar a 2 h se cuentan completas)',
    badge: 'bg-adm-bg text-adm-text border-primary-200',
  },
  TEACHER: {
    code: 'DOC',
    name: 'Docente',
    symbol: '◆',
    overtimeThresholdMin: 1,
    rule: 'Desde el primer minuto después de la salida',
    badge: 'bg-doc-bg text-doc-text border-[#DCCDEB]',
  },
  LABORER: {
    code: 'OBR',
    name: 'Obrero',
    symbol: '■',
    overtimeThresholdMin: 180,
    rule: 'Desde 3 h después de la salida (al llegar a 3 h se cuentan completas)',
    badge: 'bg-obr-bg text-obr-text border-warning-200',
  },
}

export type DayState = AttendanceStatus | 'ABSENT'

export const DAY_STATE: Record<DayState, { label: string; badge: string }> = {
  NO_ENTRY: { label: 'Sin entrada', badge: 'bg-[#F1F3F6] text-[#3D4A5C] border-border' },
  OPEN: { label: 'Salida pendiente', badge: 'bg-warning-50 text-warning-800 border-warning-200' },
  CLOSED: { label: 'Cerrada', badge: 'bg-success-50 text-success-700 border-success-200' },
  ABSENT: { label: 'Inasistencia', badge: 'bg-error-50 text-error-700 border-error-200' },
}

export const JUSTIFICATION_STATE: Record<JustificationStatus, { label: string; badge: string }> = {
  PENDING: { label: 'Pendiente', badge: 'bg-warning-50 text-warning-800 border-warning-200' },
  LATE: { label: 'Fuera de plazo', badge: 'bg-error-50 text-error-700 border-error-200' },
  APPROVED: { label: 'Aprobada', badge: 'bg-success-50 text-success-700 border-success-200' },
  REJECTED: { label: 'Rechazada', badge: 'bg-[#F1F3F6] text-[#3D4A5C] border-border' },
}

export const POLICY = { lunchMinutes: 45, justificationDeadlineDays: 3, maxFileMb: 5 } as const
