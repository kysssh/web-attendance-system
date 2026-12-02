import { attendanceBetween, WORKERS } from '../../mocks/data'
import type { DailyAttendanceRow, Worker, WorkerType } from '../../types/api'

/** Resumen por colaborador de un rango. Equivale a GET /api/v1/reports?groupBy=worker (cambio 10, pendiente en el backend). */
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
  rows: DailyAttendanceRow[]
}

export function aggregate(from: string, to: string, type: 'ALL' | WorkerType): WorkerTotals[] {
  const rows = attendanceBetween(from, to)
  return WORKERS.filter((w) => w.active && (type === 'ALL' || w.type === type)).map((worker) => {
    const t: WorkerTotals = { worker, closed: 0, pending: 0, late: 0, absent: 0, worked: 0, normal: 0, overtime: 0, overtimeNo: 0, lost: 0, unworked: 0, rows: [] }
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
