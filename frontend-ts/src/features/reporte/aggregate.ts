import { attendanceBetween, WORKERS } from '../../mocks/data'
import type { RangeSummaryRow } from '../../lib/api'
import type { DailyAttendanceRow, Worker, WorkerType } from '../../types/api'

/** Resumen por colaborador de un rango. Con backend sale de GET /reports?view=summary; con datos de prueba se calcula aquí. */
export interface WorkerTotals {
  worker: Worker
  closed: number
  pending: number
  late: number
  absent: number
  worked: number
  normal: number
  overtime: number
  overtimeNo: number
  lost: number
  unworked: number
  /** Inasistencias y tardanzas ya justificadas (siguen contando en los totales). */
  justifiedAbsent: number
  justifiedLate: number
  rows: DailyAttendanceRow[]
}

export function aggregate(from: string, to: string, type: 'ALL' | WorkerType): WorkerTotals[] {
  const rows = attendanceBetween(from, to)
  return WORKERS.filter((w) => w.active && (type === 'ALL' || w.type === type)).map((worker) => {
    const t: WorkerTotals = { worker, closed: 0, pending: 0, late: 0, absent: 0, worked: 0, normal: 0, overtime: 0, overtimeNo: 0, lost: 0, unworked: 0, justifiedAbsent: 0, justifiedLate: 0, rows: [] }
    for (const r of rows.filter((x) => x.workerId === worker.id)) {
      t.rows.push(r)
      const c = r.calculations
      if (r.absent && c) { t.absent++; t.lost += c.lostSeconds; continue }
      if (r.status !== 'CLOSED' || !c) { t.pending++; continue }
      t.closed++
      if (c.lateSeconds) t.late++
      t.worked += c.workedSeconds
      t.normal += c.normalSeconds
      t.overtime += c.recognizedOvertimeSeconds
      t.overtimeNo += c.potentialOvertimeSeconds - c.recognizedOvertimeSeconds
      t.lost += c.lostSeconds
      t.unworked += c.unworkedAuthorizedSeconds
    }
    return t
  })
}

export const sum = (list: WorkerTotals[], key: keyof Omit<WorkerTotals, 'worker' | 'rows'>) => list.reduce((a, t) => a + t[key], 0)

/** Series del gráfico y la leyenda. Colores validados para daltonismo (skill dataviz). */
export const SERIES = [
  { key: 'normal', label: 'Normal', cls: 'fill-series-normal', swatch: 'bg-series-normal' },
  { key: 'overtime', label: 'Extra reconocida', cls: 'fill-series-extra', swatch: 'bg-series-extra' },
  { key: 'overtimeNo', label: 'Extra no solicitada', cls: 'fill-series-extra-no', swatch: 'bg-series-extra-no' },
  { key: 'lost', label: 'Perdido', cls: 'fill-series-lost', swatch: 'bg-series-lost' },
  { key: 'unworked', label: 'No laborado autorizado', cls: 'fill-series-unworked', swatch: 'bg-series-unworked' },
] as const

/** Convierte una fila de GET /reports?view=summary a la forma que usan la tabla y el gráfico. */
export function fromSummary(r: RangeSummaryRow): WorkerTotals {
  const names = r.firstNames != null ? { firstNames: r.firstNames, lastNames: r.lastNames ?? '' } : { firstNames: r.legacyName ?? '', lastNames: '' }
  return {
    worker: { id: r.workerId, ...names, type: r.workerType, dni: null, active: true },
    closed: r.closedDays,
    pending: r.openDays,
    late: r.lateCount,
    absent: r.absentDays,
    worked: r.workedSeconds,
    normal: r.normalSeconds,
    overtime: r.recognizedOvertimeSeconds,
    overtimeNo: r.unrequestedOvertimeSeconds,
    lost: r.lostSeconds,
    unworked: r.unworkedAuthorizedSeconds,
    justifiedAbsent: r.justifiedAbsences,
    justifiedLate: r.justifiedLateCount,
    rows: [],
  }
}
