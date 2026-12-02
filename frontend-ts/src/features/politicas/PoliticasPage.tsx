import { useState } from 'react'
import { Page } from '../../app/Page'
import type { PageProps } from '../../app/types'
import { WorkerTypeBadge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { PersonCell } from '../../components/ui/Display'
import { Alert, Field, Input } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { Panel } from '../../components/ui/Panel'
import { useToast } from '../../components/ui/toast-context'
import { POLICY, WORKER_TYPES } from '../../lib/domain'
import { dateDMY } from '../../lib/format'
import { td, tdWrap, th } from '../../lib/table'
import { scheduleOf, TODAY, WORKERS } from '../../mocks/data'
import type { Worker, WorkerType } from '../../types/api'

/** Solo Administrador. El horario es individual y con vigencia (PUT /workers/{id}/schedule). */
export function PoliticasPage({ roleSwitch }: PageProps) {
  const toast = useToast()
  const [assigning, setAssigning] = useState<Worker | null>(null)
  return (
    <Page crumb="Gestión / Horarios y políticas" title="Horarios y políticas" lead="Cada colaborador tiene un horario asignado que se mantiene hasta que registres un cambio." roleSwitch={roleSwitch}>
      <Panel id="horarios" title="Horario asignado por colaborador" grow>
        <table className="w-full border-collapse">
          <thead>
            <tr>{['Colaborador', 'Tipo', 'Entrada', 'Salida', 'Tolerancia', 'Vigente desde', 'Acción'].map((h) => <th key={h} className={th}>{h}</th>)}</tr>
          </thead>
          <tbody>
            {WORKERS.filter((w) => w.active).map((w) => {
              const s = scheduleOf(w.id)
              return (
                <tr key={w.id}>
                  <td className={td}><PersonCell person={w} /></td>
                  <td className={td}><WorkerTypeBadge type={w.type} /></td>
                  <td className={`${td} font-mono text-table-number`}>{s.startTime}</td>
                  <td className={`${td} font-mono text-table-number`}>{s.endTime}</td>
                  <td className={`${td} font-mono text-table-number`}>{s.toleranceMinutes} min</td>
                  <td className={`${td} font-mono text-table-number`}>{dateDMY(s.effectiveFrom)}</td>
                  <td className={td}><Button variant="ghost" size="sm" onClick={() => setAssigning(w)}>Asignar nuevo horario</Button></td>
                </tr>
              )
            })}
          </tbody>
        </table>
      </Panel>
      <div className="grid shrink-0 gap-4 xl:grid-cols-2">
        <Panel id="politicas-generales" title="Refrigerio y justificaciones">
          <div className="flex flex-col gap-3.5 p-[18px]">
            <div className="grid grid-cols-2 gap-3.5">
              <Field label="Refrigerio" help="Regla fija, una vez por jornada."><Input readOnly className="font-mono" value={`${POLICY.lunchMinutes} min`} /></Field>
              <Field label="Plazo para justificar" required help="En días hábiles desde la incidencia."><Input className="font-mono" defaultValue={POLICY.justificationDeadlineDays} /></Field>
            </div>
            <Alert tone="info">Pasado el plazo, el colaborador puede enviar la justificación, pero queda "Fuera de plazo" hasta que la admitas o la rechaces.</Alert>
            <div className="flex justify-end"><Button variant="primary" onClick={() => toast('Políticas guardadas', 'Maqueta: no se guardan datos')}>Guardar políticas</Button></div>
          </div>
        </Panel>
        <Panel id="reglas-extras" title="Reglas de horas extras por tipo">
          <table className="w-full border-collapse">
            <thead><tr><th className={th}>Tipo</th><th className={th}>Se cuentan</th></tr></thead>
            <tbody>
              {(Object.keys(WORKER_TYPES) as WorkerType[]).map((t) => (
                <tr key={t}><td className={td}><WorkerTypeBadge type={t} /></td><td className={tdWrap}>{WORKER_TYPES[t].rule}, solo si se solicitaron.</td></tr>
              ))}
            </tbody>
          </table>
        </Panel>
      </div>
      {assigning && (
        <Modal
          open
          title="Asignar nuevo horario"
          subtitle="Se crea una nueva versión; las jornadas cerradas conservan el horario con el que se registraron."
          onClose={() => setAssigning(null)}
          footer={
            <>
              <Button onClick={() => setAssigning(null)}>Cancelar</Button>
              <Button variant="primary" onClick={() => { setAssigning(null); toast('Horario asignado', 'Maqueta: no se guardan datos') }}>Asignar horario</Button>
            </>
          }
        >
          <div className="grid grid-cols-3 gap-3.5">
            <Field label="Entrada" required><Input className="font-mono" defaultValue={scheduleOf(assigning.id).startTime} /></Field>
            <Field label="Salida" required><Input className="font-mono" defaultValue={scheduleOf(assigning.id).endTime} /></Field>
            <Field label="Tolerancia (min)" required><Input className="font-mono" defaultValue={scheduleOf(assigning.id).toleranceMinutes} /></Field>
          </div>
          <Field label="Vigente desde" required help="Hoy o una fecha futura."><Input type="date" className="font-mono" defaultValue={TODAY} min={TODAY} /></Field>
          <Alert tone="warning">La salida debe ser posterior a la entrada. No se consideran turnos nocturnos.</Alert>
        </Modal>
      )}
    </Page>
  )
}
