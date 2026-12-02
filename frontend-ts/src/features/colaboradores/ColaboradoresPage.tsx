import { useState } from 'react'
import { Page } from '../../app/Page'
import type { PageProps } from '../../app/types'
import { Badge, ReadOnlyPill, WorkerTypeBadge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { Kpi, KpiRow, PersonCell } from '../../components/ui/Display'
import { Field, Input, Select } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { HideWhenMax, Panel } from '../../components/ui/Panel'
import { useToast } from '../../components/ui/toast-context'
import { TERM, WORKER_TYPES } from '../../lib/domain'
import { canEdit } from '../../lib/roles'
import { td, th } from '../../lib/table'
import { scheduleOf, WORKERS } from '../../mocks/data'
import type { Worker, WorkerType } from '../../types/api'

export function ColaboradoresPage({ role, roleSwitch }: PageProps) {
  const edit = canEdit(role)
  const [query, setQuery] = useState('')
  const [type, setType] = useState<'ALL' | WorkerType>('ALL')
  const [editing, setEditing] = useState<Worker | 'new' | null>(null)
  const active = WORKERS.filter((w) => w.active)
  const visible = WORKERS.filter(
    (w) => (type === 'ALL' || w.type === type) && `${w.id} ${w.lastNames} ${w.firstNames} ${w.dni}`.toLowerCase().includes(query.toLowerCase()),
  )
  const countOf = (t: WorkerType) => active.filter((w) => w.type === t).length

  return (
    <Page
      crumb={`Gestión / ${TERM.people}`}
      title={TERM.people}
      lead={edit ? 'Ficha de cada colaborador y su tipo, que define las reglas de horas extras.' : 'Consulta de fichas. Los cambios los hace el Administrador.'}
      headExtra={!edit && <ReadOnlyPill />}
      roleSwitch={roleSwitch}
      toolbar={
        <>
          <Input className="w-[280px]" placeholder="Buscar por nombre, identificador o DNI" value={query} onChange={(e) => setQuery(e.target.value)} />
          <Select className="w-[170px]" value={type} onChange={(e) => setType(e.target.value as 'ALL' | WorkerType)} aria-label="Tipo">
            <option value="ALL">Todos los tipos</option>
            {Object.entries(WORKER_TYPES).map(([k, t]) => <option key={k} value={k}>{t.name}</option>)}
          </Select>
          {edit && <Button variant="primary" className="ml-auto" onClick={() => setEditing('new')}>Registrar colaborador</Button>}
        </>
      }
    >
      <HideWhenMax>
        <KpiRow>
          <Kpi label="Activos" value={active.length} note={`${WORKERS.length - active.length} inactivo`} />
          {(Object.keys(WORKER_TYPES) as WorkerType[]).map((t) => (
            <Kpi key={t} label={`${WORKER_TYPES[t].name}s`} value={countOf(t)} note={WORKER_TYPES[t].rule.split(' (')[0]} />
          ))}
        </KpiRow>
      </HideWhenMax>
      <Panel id="colaboradores" title="Fichas" grow>
        <table className="w-full border-collapse">
          <thead>
            <tr>
              <th className={th}>Colaborador</th><th className={th}>DNI</th><th className={th}>Tipo</th><th className={th}>Horario asignado</th><th className={th}>Estado</th>
              {edit && <th className={th}>Acción</th>}
            </tr>
          </thead>
          <tbody>
            {visible.map((w) => {
              const s = scheduleOf(w.id)
              return (
                <tr key={w.id} className={w.active ? '' : 'text-subtle'}>
                  <td className={td}><PersonCell person={w} /></td>
                  <td className={`${td} font-mono text-table-number`}>{w.dni}</td>
                  <td className={td}><WorkerTypeBadge type={w.type} /></td>
                  <td className={`${td} font-mono text-table-number`}>{s.startTime}–{s.endTime}</td>
                  <td className={td}>
                    <Badge className={w.active ? 'border-success-200 bg-success-50 text-success-700' : 'border-border bg-[#F1F3F6] text-[#3D4A5C]'}>{w.active ? 'Activo' : 'Inactivo'}</Badge>
                  </td>
                  {edit && <td className={td}><Button variant="ghost" size="sm" onClick={() => setEditing(w)}>Editar</Button></td>}
                </tr>
              )
            })}
          </tbody>
        </table>
      </Panel>
      {editing && <WorkerDialog worker={editing === 'new' ? null : editing} onClose={() => setEditing(null)} />}
    </Page>
  )
}

function WorkerDialog({ worker, onClose }: { worker: Worker | null; onClose: () => void }) {
  const toast = useToast()
  return (
    <Modal
      open
      title={worker ? 'Editar colaborador' : 'Registrar colaborador'}
      subtitle={worker ? 'Los cambios se ven al consultar la ficha.' : 'Se crea también su cuenta personal para consultar sus horas.'}
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose}>Cancelar</Button>
          <Button variant="primary" onClick={() => { onClose(); toast(worker ? 'Cambios guardados' : 'Colaborador registrado', 'Maqueta: no se guardan datos') }}>Guardar</Button>
        </>
      }
    >
      <Field label="Identificador"><Input readOnly className="font-mono" value={worker?.id ?? 'Se asigna al guardar'} /></Field>
      <div className="grid grid-cols-2 gap-3.5">
        <Field label="Nombres" required><Input defaultValue={worker?.firstNames} /></Field>
        <Field label="Apellidos" required><Input defaultValue={worker?.lastNames} /></Field>
      </div>
      <div className="grid grid-cols-2 gap-3.5">
        <Field label="Tipo" required help="Define desde cuándo se cuentan las horas extras.">
          <Select defaultValue={worker?.type ?? ''}>
            {!worker && <option value="" disabled>Selecciona</option>}
            {Object.entries(WORKER_TYPES).map(([k, t]) => <option key={k} value={k}>{t.name}</option>)}
          </Select>
        </Field>
        <Field label="DNI"><Input className="font-mono" defaultValue={worker?.dni ?? ''} placeholder="8 dígitos" /></Field>
      </div>
      <Field label="Estado">
        <Select defaultValue={worker && !worker.active ? 'false' : 'true'}>
          <option value="true">Activo</option>
          <option value="false">Inactivo</option>
        </Select>
      </Field>
      <p className="text-help text-muted"><span className="text-error-700">*</span> Obligatorio</p>
    </Modal>
  )
}
