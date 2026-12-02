import { useEffect, useState } from 'react'
import { Page } from '../../app/Page'
import type { PageProps } from '../../app/types'
import { USE_MOCKS } from '../../auth/auth-context'
import { Badge, ReadOnlyPill, WorkerTypeBadge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { Kpi, KpiRow, PersonCell } from '../../components/ui/Display'
import { Alert, Field, Input, Select } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { HideWhenMax, Panel } from '../../components/ui/Panel'
import { useToast } from '../../components/ui/toast-context'
import { api, ApiError, type BackendScheduleResponse } from '../../lib/api'
import { TERM, WORKER_TYPES } from '../../lib/domain'
import { canEdit } from '../../lib/roles'
import { td, th } from '../../lib/table'
import { scheduleOf, WORKERS } from '../../mocks/data'
import type { Worker, WorkerType } from '../../types/api'

export function ColaboradoresPage({ role, roleSwitch }: PageProps) {
  const edit = canEdit(role)
  const [workers, setWorkers] = useState<Worker[]>(() => (USE_MOCKS ? WORKERS : []))
  const [globalSchedule, setGlobalSchedule] = useState<BackendScheduleResponse | null>(null)
  const [loading, setLoading] = useState(!USE_MOCKS)
  const [error, setError] = useState('')
  const [query, setQuery] = useState('')
  const [type, setType] = useState<'ALL' | WorkerType>('ALL')
  const [editing, setEditing] = useState<Worker | 'new' | null>(null)
  const [createdCredentials, setCreatedCredentials] = useState<{ worker: Worker; initialPassword: string } | null>(null)

  useEffect(() => {
    if (USE_MOCKS) return
    let active = true
    Promise.all([
      api.workers(),
      api.schedule().catch((e) => (e instanceof ApiError && e.status === 404 ? null : Promise.reject(e))),
    ])
      .then(([list, schedule]) => {
        if (!active) return
        setWorkers(list)
        setGlobalSchedule(schedule)
      })
      .catch((e) => {
        if (!active) return
        setError(e instanceof Error ? e.message : 'No se pudieron cargar los colaboradores.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [])

  const active = workers.filter((w) => w.active)
  const visible = workers.filter(
    (w) => (type === 'ALL' || w.type === type) && `${w.id} ${w.lastNames} ${w.firstNames} ${w.dni ?? ''}`.toLowerCase().includes(query.toLowerCase()),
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
          <Input className="w-full sm:w-[280px]" placeholder="Buscar por nombre, identificador o DNI" value={query} onChange={(e) => setQuery(e.target.value)} />
          <Select className="w-full sm:w-[170px]" value={type} onChange={(e) => setType(e.target.value as 'ALL' | WorkerType)} aria-label="Tipo">
            <option value="ALL">Todos los tipos</option>
            {Object.entries(WORKER_TYPES).map(([k, t]) => <option key={k} value={k}>{t.name}</option>)}
          </Select>
          {edit && <Button variant="primary" className="w-full sm:ml-auto sm:w-auto" onClick={() => setEditing('new')}>Registrar colaborador</Button>}
        </>
      }
    >
      <HideWhenMax>
        <KpiRow>
          <Kpi label="Activos" value={active.length} note={`${workers.length - active.length} inactivo`} />
          {(Object.keys(WORKER_TYPES) as WorkerType[]).map((t) => (
            <Kpi key={t} label={`${WORKER_TYPES[t].name}s`} value={countOf(t)} note={WORKER_TYPES[t].rule.split(' (')[0]} />
          ))}
        </KpiRow>
      </HideWhenMax>
      {error && <Alert tone="error">{error}</Alert>}
      <Panel id="colaboradores" title="Fichas" grow>
        {loading ? (
          <p className="p-6 text-muted">Cargando colaboradores…</p>
        ) : (
          <div className="w-full overflow-x-auto">
            <table className="w-full border-collapse">
              <thead>
                <tr>
                  <th className={th}>Colaborador</th><th className={th}>DNI</th><th className={th}>Tipo</th><th className={th}>Horario asignado</th><th className={th}>Estado</th>
                  {edit && <th className={th}>Acción</th>}
                </tr>
              </thead>
              <tbody>
                {visible.map((w) => {
                  const s = USE_MOCKS ? scheduleOf(w.id) : globalSchedule
                  return (
                    <tr key={w.id} className={w.active ? '' : 'text-subtle'}>
                      <td className={td}><PersonCell person={w} /></td>
                      <td className={`${td} font-mono text-table-number`}>{w.dni ?? '—'}</td>
                      <td className={td}><WorkerTypeBadge type={w.type} /></td>
                      <td className={`${td} font-mono text-table-number`}>{s ? `${s.startTime.slice(0, 5)}–${s.endTime.slice(0, 5)}` : 'Sin configurar'}</td>
                      <td className={td}>
                        <Badge className={w.active ? 'border-success-200 bg-success-50 text-success-700' : 'border-border bg-[#F1F3F6] text-[#3D4A5C]'}>{w.active ? 'Activo' : 'Inactivo'}</Badge>
                      </td>
                      {edit && <td className={td}><Button variant="ghost" size="sm" onClick={() => setEditing(w)}>Editar</Button></td>}
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
      </Panel>
      {editing && (
        <WorkerDialog
          worker={editing === 'new' ? null : editing}
          onClose={() => setEditing(null)}
          onCreated={(created) => {
            setWorkers((list) => [...list, created.worker])
            setCreatedCredentials(created)
          }}
        />
      )}
      {createdCredentials && (
        <Modal
          open
          title="Credenciales iniciales del colaborador"
          subtitle="La contraseña inicial se muestra una sola vez."
          onClose={() => setCreatedCredentials(null)}
          footer={<Button variant="primary" onClick={() => setCreatedCredentials(null)}>Entendido</Button>}
        >
          <Alert tone="info">Comparte el identificador y la contraseña inicial con el trabajador para que pueda marcar su entrada.</Alert>
          <Field label="ID de trabajador"><Input readOnly className="font-mono" value={createdCredentials.worker.id} /></Field>
          <Field label="Contraseña inicial"><Input readOnly className="font-mono" value={createdCredentials.initialPassword} /></Field>
        </Modal>
      )}
    </Page>
  )
}

function WorkerDialog({
  worker,
  onClose,
  onCreated,
}: {
  worker: Worker | null
  onClose: () => void
  onCreated: (created: { worker: Worker; initialPassword: string }) => void
}) {
  const toast = useToast()
  const [firstNames, setFirstNames] = useState(worker?.firstNames ?? '')
  const [lastNames, setLastNames] = useState(worker?.lastNames ?? '')
  const [type, setType] = useState<WorkerType | ''>(worker?.type ?? '')
  const [dni, setDni] = useState(worker?.dni ?? '')
  const [active, setActive] = useState(worker && !worker.active ? 'false' : 'true')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const save = async () => {
    if (USE_MOCKS) {
      onClose()
      toast(worker ? 'Cambios guardados' : 'Colaborador registrado', 'Maqueta: no se guardan datos')
      return
    }
    if (worker) {
      setError('La edición de colaboradores existentes aún está pendiente en el backend (Sprint 2).')
      return
    }
    if (!firstNames.trim() || !lastNames.trim() || !type) {
      setError('Completa nombres, apellidos y tipo de colaborador.')
      return
    }
    setBusy(true)
    setError('')
    try {
      const created = await api.createWorker({ firstNames, lastNames, type })
      onClose()
      onCreated(created)
      toast('Colaborador registrado', `${created.worker.firstNames} ${created.worker.lastNames}`.trim())
    } catch (e) {
      setError(e instanceof Error ? e.message : 'No se pudo registrar el colaborador.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open
      title={worker ? 'Editar colaborador' : 'Registrar colaborador'}
      subtitle={worker ? 'Los cambios se ven al consultar la ficha.' : 'Se crea también su cuenta personal para consultar sus horas.'}
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose} disabled={busy}>Cancelar</Button>
          <Button variant="primary" onClick={save} disabled={busy}>{busy ? 'Guardando…' : 'Guardar'}</Button>
        </>
      }
    >
      {error && <Alert tone="error">{error}</Alert>}
      <Field label="Identificador"><Input readOnly className="font-mono" value={worker?.id ?? 'Se asigna al guardar'} /></Field>
      <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2">
        <Field label="Nombres" required><Input value={firstNames} onChange={(e) => setFirstNames(e.target.value)} disabled={busy} /></Field>
        <Field label="Apellidos" required><Input value={lastNames} onChange={(e) => setLastNames(e.target.value)} disabled={busy} /></Field>
      </div>
      <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2">
        <Field label="Tipo" required help="Define desde cuándo se cuentan las horas extras.">
          <Select value={type} onChange={(e) => setType(e.target.value as WorkerType)} disabled={busy}>
            {!worker && <option value="" disabled>Selecciona</option>}
            {Object.entries(WORKER_TYPES).map(([k, t]) => <option key={k} value={k}>{t.name}</option>)}
          </Select>
        </Field>
        <Field label="DNI"><Input className="font-mono" value={dni} onChange={(e) => setDni(e.target.value)} placeholder="8 dígitos" disabled={busy} /></Field>
      </div>
      <Field label="Estado">
        <Select value={active} onChange={(e) => setActive(e.target.value)} disabled={busy}>
          <option value="true">Activo</option>
          <option value="false">Inactivo</option>
        </Select>
      </Field>
      <p className="text-help text-muted"><span className="text-error-700">*</span> Obligatorio</p>
    </Modal>
  )
}
