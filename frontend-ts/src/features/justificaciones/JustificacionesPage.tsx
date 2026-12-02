import { useState } from 'react'
import { Page } from '../../app/Page'
import type { PageProps } from '../../app/types'
import { USE_MOCKS } from '../../auth/auth-context'
import { JustificationBadge, ReadOnlyPill, Tag } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { Avatar, Card, EmptyState, History, PersonCell, Stat } from '../../components/ui/Display'
import { Alert, Field, Select, TextArea } from '../../components/ui/Field'
import { Panel } from '../../components/ui/Panel'
import { useToast } from '../../components/ui/toast-context'
import { POLICY, WORKER_TYPES } from '../../lib/domain'
import { dateDMY, duration, fullName } from '../../lib/format'
import { canEdit } from '../../lib/roles'
import { rowClick, td, th } from '../../lib/table'
import { JUSTIFICATIONS, workerById } from '../../mocks/data'
import type { Justification } from '../../types/api'
import { DocumentCard } from './DocumentCard'

type View = 'review' | 'APPROVED' | 'REJECTED' | 'ALL'
const VIEWS: [View, string][] = [['review', 'Por revisar'], ['APPROVED', 'Aprobadas'], ['REJECTED', 'Rechazadas'], ['ALL', 'Todas']]
const inView = (j: Justification, v: View) => v === 'ALL' || (v === 'review' ? j.status === 'PENDING' || j.status === 'LATE' : j.status === v)

export function JustificacionesPage({ role, roleSwitch }: PageProps) {
  const edit = canEdit(role)
  const [view, setView] = useState<View>('review')
  const source = USE_MOCKS ? JUSTIFICATIONS : []
  const list = source.filter((j) => inView(j, view))
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const selected = list.find((j) => j.id === selectedId) ?? list[0]

  return (
    <Page
      crumb="Gestión / Justificaciones"
      title="Justificaciones"
      lead={edit ? 'Revisa los documentos enviados por los colaboradores y resuelve cada caso.' : 'Consulta de justificaciones y su resolución.'}
      headExtra={!edit && <ReadOnlyPill />}
      roleSwitch={roleSwitch}
      toolbar={
        <>
          <span className="text-help text-muted">Vista</span>
          <Select className="w-full sm:w-[230px]" value={view} onChange={(e) => setView(e.target.value as View)} aria-label="Vista">
            {VIEWS.map(([k, label]) => <option key={k} value={k}>{label} ({source.filter((j) => inView(j, k)).length})</option>)}
          </Select>
          <span className="ml-auto text-help text-muted">Plazo vigente: {POLICY.justificationDeadlineDays} días hábiles desde la incidencia.</span>
        </>
      }
      rail={selected && <JustificationDetail j={selected} edit={edit} />}
      onCloseRail={() => setSelectedId(null)}
    >
      {!USE_MOCKS && <Alert tone="info">Endpoint pendiente en Sprint 2: el módulo de justificaciones aún no está disponible en el backend.</Alert>}
      <Panel id="justificaciones" title="Justificaciones recibidas" grow>
        {list.length === 0 ? (
          <EmptyState title="No hay justificaciones en esta vista" text="Cambia la vista para ver otras." />
        ) : (
          <div className="w-full overflow-x-auto">
            <table className="w-full border-collapse">
            <thead>
              <tr>{['Código', 'Colaborador', 'Incidencia', 'Fecha', 'Enviada', 'Vence', 'Estado'].map((h) => <th key={h} className={th}>{h}</th>)}</tr>
            </thead>
            <tbody>
              {list.map((j) => (
                <tr key={j.id} onClick={() => setSelectedId(j.id)} className={`${rowClick} ${selected?.id === j.id ? 'bg-primary-50' : ''}`}>
                  <td className={`${td} font-mono text-table-number`}>{j.id}</td>
                  <td className={td}><PersonCell person={workerById(j.workerId)} /></td>
                  <td className={td}>{j.kind} {j.kind === 'Tardanza' && duration(j.minutes * 60)}</td>
                  <td className={`${td} font-mono text-table-number`}>{dateDMY(j.date)}</td>
                  <td className={`${td} font-mono text-table-number`}>{j.sentAt.slice(0, 10)}</td>
                  <td className={`${td} font-mono text-table-number`}>{j.dueDate}</td>
                  <td className={td}><JustificationBadge status={j.status} /> {j.admitted && <Tag tone="justified">Admitida</Tag>}</td>
                </tr>
              ))}
            </tbody>
          </table>
          </div>
        )}
      </Panel>
    </Page>
  )
}

function JustificationDetail({ j, edit }: { j: Justification; edit: boolean }) {
  const toast = useToast()
  const w = workerById(j.workerId)
  return (
    <Card>
      <div className="flex items-center gap-3">
        <Avatar person={w} />
        <div>
          <b>{fullName(w)}</b>
          <div className="text-help text-muted">{w.id}, {WORKER_TYPES[w.type].name}</div>
        </div>
      </div>
      <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
        <Stat label="Incidencia" value={j.kind} />
        <Stat label="Tiempo" value={duration(j.minutes * 60)} />
        <Stat label="Fecha" value={<span className="font-mono">{dateDMY(j.date)}</span>} />
        <Stat label="Vence" value={<span className="font-mono">{j.dueDate}</span>} />
      </div>
      <div>
        <h3 className="mb-1 text-[14px] font-semibold">Motivo</h3>
        <p>{j.reason}</p>
      </div>
      <DocumentCard fileName={j.fileName} sentAt={j.sentAt} onView={() => toast('Vista previa', 'Maqueta: el documento se abriría en otra pestaña')} />
      {j.status === 'LATE' && <Alert tone="error">Se envió después del plazo. Debe admitirse antes de evaluarla.</Alert>}
      {j.status === 'REJECTED' && <Alert tone="error">Rechazada: {j.resolutionComment}</Alert>}
      {j.status === 'APPROVED' && <Alert tone="success">Aprobada. La incidencia queda justificada; las horas perdidas se conservan en el registro.</Alert>}
      <div>
        <h3 className="mb-1.5 text-[14px] font-semibold">Historial</h3>
        <History items={j.history} />
      </div>
      {edit && j.status === 'PENDING' && (
        <>
          <Field label="Comentario de la resolución" help="Obligatorio si se rechaza."><TextArea /></Field>
          <div className="flex justify-end gap-2">
            <Button variant="danger" onClick={() => toast('Justificación rechazada', `${j.id}, se notificará al colaborador`)}>Rechazar</Button>
            <Button variant="primary" onClick={() => toast('Justificación aprobada', `${j.id}, incidencia justificada`)}>Aprobar</Button>
          </div>
        </>
      )}
      {edit && j.status === 'LATE' && (
        <div className="flex justify-end gap-2">
          <Button variant="danger" onClick={() => toast('Justificación rechazada', `${j.id}, fuera de plazo`)}>Rechazar</Button>
          <Button variant="primary" onClick={() => toast('Justificación admitida', `${j.id} pasa a revisión`)}>Admitir fuera de plazo</Button>
        </div>
      )}
    </Card>
  )
}
