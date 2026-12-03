import { duration, toMinutes } from '../../lib/format'
import type { DailyAttendanceRow, Justification } from '../../types/api'
import { Tag } from './Badge'

/** Etiquetas de una jornada: tardanza, tolerancia, salida anticipada, corrección, extras y justificación. */
export function RowTags({ row, justification }: { row: DailyAttendanceRow; justification?: Justification }) {
  const c = row.calculations
  const tags = []
  if (row.absent) tags.push(<Tag key="abs" tone="late">Inasistencia</Tag>)
  if (row.entryAt && c?.lateSeconds) tags.push(<Tag key="late" tone="late">Tardanza {duration(c.lateSeconds)}</Tag>)
  else if (row.entryAt && row.formalStartTime) {
    const diff = toMinutes(row.entryAt) - toMinutes(row.formalStartTime)
    if (diff > 0 && diff <= row.toleranceMinutes) tags.push(<Tag key="tol" tone="tolerance">En tolerancia {diff} min</Tag>)
  }
  if (row.corrected) tags.push(<Tag key="fix" tone="fixed">Corregida</Tag>)
  if (justification?.status === 'APPROVED' || row.justified) tags.push(<Tag key="just" tone="justified">Justificada</Tag>)
  if (c && row.status === 'CLOSED') {
    if (c.recognizedOvertimeSeconds) tags.push(<Tag key="ot" tone="overtime">HE solicitada {duration(c.recognizedOvertimeSeconds)}</Tag>)
    else if (c.potentialOvertimeSeconds) tags.push(<Tag key="otno" tone="overtimeNo">HE no solicitada {duration(c.potentialOvertimeSeconds)}</Tag>)
    if (c.unworkedAuthorizedSeconds) tags.push(<Tag key="early" tone="early">Salida anticipada autorizada</Tag>)
    else if (c.lostSeconds - c.lateSeconds > 0) tags.push(<Tag key="earlyno" tone="late">Salida anticipada {duration(c.lostSeconds - c.lateSeconds)}</Tag>)
  }
  return tags.length ? <>{tags}</> : <span className="text-help text-muted">—</span>
}
