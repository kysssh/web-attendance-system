import { USE_MOCKS } from '../../auth/auth-context'
import { JustificationBadge } from '../../components/ui/Badge'
import { IconButton } from '../../components/ui/Button'
import { CintaJornada } from '../../components/ui/CintaJornada'
import { Avatar, Card, History, Stat } from '../../components/ui/Display'
import { Alert } from '../../components/ui/Field'
import { RowTags } from '../../components/ui/RowTags'
import { POLICY, WORKER_TYPES } from '../../lib/domain'
import { dateDMY, duration, fullName } from '../../lib/format'
import { justificationFor } from '../../mocks/data'
import type { DailyAttendanceRow } from '../../types/api'

/** Panel de detalle de una jornada: cálculos, etiquetas, justificación y correcciones. */
export function JornadaDetail({ row, onClose }: { row: DailyAttendanceRow; onClose: () => void }) {
  const c = row.calculations
  const j = USE_MOCKS ? justificationFor(row.workerId, row.date) : undefined
  return (
    <Card>
      <div className="flex items-start justify-between">
        <div className="flex items-center gap-3">
          <Avatar person={row} />
          <div>
            <b>{fullName(row)}</b>
            <div className="text-help text-muted">{row.workerId}, {WORKER_TYPES[row.workerType].name}</div>
          </div>
        </div>
        <IconButton label="Cerrar detalle" onClick={onClose}>✕</IconButton>
      </div>
      <CintaJornada row={row} width={262} />
      <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
        <Stat label="Entrada" value={<span className="font-mono">{row.entryAt ?? '—'}</span>} />
        <Stat label="Salida" value={<span className="font-mono">{row.exitAt ?? '—'}</span>} />
        {c && row.status === 'CLOSED' && (
          <>
            <Stat label="Trabajado" value={duration(c.workedSeconds)} />
            <Stat label="Normal" value={duration(c.normalSeconds)} />
            <Stat label="Extra reconocida" value={duration(c.recognizedOvertimeSeconds)} tone="ok" />
            <Stat label="Perdido" value={duration(c.lostSeconds)} tone={c.lostSeconds ? 'error' : undefined} />
          </>
        )}
      </div>
      {c && row.status === 'CLOSED' && c.potentialOvertimeSeconds > c.recognizedOvertimeSeconds && (
        <Stat label="Extra no solicitada, no se reconoce" value={duration(c.potentialOvertimeSeconds - c.recognizedOvertimeSeconds)} tone="warning" />
      )}
      {c && c.unworkedAuthorizedSeconds > 0 && <Stat label="No laborado con salida autorizada, sin penalización" value={duration(c.unworkedAuthorizedSeconds)} tone="unworked" />}
      {row.status === 'OPEN' && <Alert tone="warning">La salida sigue pendiente de validación. Los cálculos aparecen al cerrar la jornada.</Alert>}
      {row.status === 'NO_ENTRY' && !row.absent && <Alert tone="info">Aún no se registra la entrada.</Alert>}
      <div><RowTags row={row} justification={j} /></div>
      {j && (
        <div className="flex items-center gap-2 text-label">
          Justificación {j.id} <JustificationBadge status={j.status} />
        </div>
      )}
      {row.corrections.length > 0 && (
        <div>
          <h3 className="mb-1.5 text-sm font-semibold">Historial de correcciones</h3>
          <History
            items={row.corrections.map(
              (k) => {
                const correctedAt = k.correctedAt
                  ? `${dateDMY(k.correctedAt.slice(0, 10))} ${k.correctedAt.slice(11, 16)}`
                  : 'fecha no disponible'
                return `${k.field === 'ENTRY' ? 'Entrada' : 'Salida'}: ${k.previousAt} a ${k.newAt}. Motivo: ${k.reason}. ${correctedAt}.`
              },
            )}
          />
        </div>
      )}
      <p className="text-help text-muted">Incluye el refrigerio de {POLICY.lunchMinutes} min. Valores de la maqueta; los oficiales los calcula el backend.</p>
    </Card>
  )
}
