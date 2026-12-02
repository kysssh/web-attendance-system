import { useState } from 'react'
import { Page } from '../../app/Page'
import type { PageProps } from '../../app/types'
import { USE_MOCKS } from '../../auth/auth-context'
import { JustificationBadge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { Card, EmptyState, History, Stat } from '../../components/ui/Display'
import { Alert } from '../../components/ui/Field'
import { Panel } from '../../components/ui/Panel'
import { POLICY } from '../../lib/domain'
import { dateDMY, duration } from '../../lib/format'
import { rowClick, td, th } from '../../lib/table'
import { JUSTIFICATIONS } from '../../mocks/data'
import { DocumentCard } from '../justificaciones/DocumentCard'
import { UploadDialog } from './UploadDialog'

export function MisJustificacionesPage({ personId, roleSwitch }: PageProps) {
  const list = USE_MOCKS ? JUSTIFICATIONS.filter((j) => j.workerId === personId) : []
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [upload, setUpload] = useState(false)
  const j = list.find((x) => x.id === selectedId) ?? list[0]

  return (
    <Page
      crumb="Mi cuenta / Mis justificaciones"
      title="Mis justificaciones"
      lead={`Sube el documento dentro de ${POLICY.justificationDeadlineDays} días hábiles. Fuera de plazo, queda a criterio del Administrador.`}
      roleSwitch={roleSwitch}
      toolbar={
        <>
          <Button variant="primary" disabled={!USE_MOCKS} onClick={() => setUpload(true)}>Nueva justificación</Button>
          <span className="ml-auto text-help text-muted">Documentos PDF, JPG o PNG, hasta {POLICY.maxFileMb} MB.</span>
        </>
      }
      rail={
        j && (
          <Card>
            <h2 className="text-section-title">{j.id}</h2>
            <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
              <Stat label="Incidencia" value={j.kind} />
              <Stat label="Fecha" value={<span className="font-mono">{dateDMY(j.date)}</span>} />
            </div>
            <p>{j.reason}</p>
            <DocumentCard fileName={j.fileName} sentAt={j.sentAt} />
            {j.status === 'PENDING' && <Alert tone="warning">En revisión por el Administrador.</Alert>}
            {j.status === 'APPROVED' && <Alert tone="success">Aprobada. La incidencia figura como justificada.</Alert>}
            {j.status === 'REJECTED' && <Alert tone="error">Rechazada: {j.resolutionComment}</Alert>}
            {j.status === 'LATE' && <Alert tone="error">Enviada fuera de plazo. Espera la decisión del Administrador.</Alert>}
            <History items={j.history} />
          </Card>
        )
      }
      onCloseRail={() => setSelectedId(null)}
    >
      {!USE_MOCKS && <Alert tone="info">Endpoint pendiente en Sprint 2: el módulo de justificaciones aún no está disponible en el backend.</Alert>}
      <Panel id="mis-justificaciones" title="Mis justificaciones" grow>
        {list.length === 0 ? (
          <EmptyState title="Aún no has enviado justificaciones" text="Cuando tengas una tardanza o inasistencia, podrás justificarla desde Mis horas." />
        ) : (
          <div className="w-full overflow-x-auto">
            <table className="w-full border-collapse">
            <thead>
              <tr>{['Código', 'Incidencia', 'Fecha', 'Documento', 'Enviada', 'Estado'].map((h) => <th key={h} className={th}>{h}</th>)}</tr>
            </thead>
            <tbody>
              {list.map((x) => (
                <tr key={x.id} onClick={() => setSelectedId(x.id)} className={`${rowClick} ${j?.id === x.id ? 'bg-primary-50' : ''}`}>
                  <td className={`${td} font-mono text-table-number`}>{x.id}</td>
                  <td className={td}>{x.kind} {duration(x.minutes * 60)}</td>
                  <td className={`${td} font-mono text-table-number`}>{dateDMY(x.date)}</td>
                  <td className={td}>{x.fileName}</td>
                  <td className={`${td} font-mono text-table-number`}>{x.sentAt.slice(0, 10)}</td>
                  <td className={td}><JustificationBadge status={x.status} /></td>
                </tr>
              ))}
            </tbody>
          </table>
          </div>
        )}
      </Panel>
      {upload && <UploadDialog personId={personId} onClose={() => setUpload(false)} />}
    </Page>
  )
}
