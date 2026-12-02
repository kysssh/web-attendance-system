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
import { api, ApiError } from '../../lib/api'
import { TERM, WORKER_TYPES } from '../../lib/domain'
import { canEdit } from '../../lib/roles'
import { td, th } from '../../lib/table'
import { scheduleOf, WORKERS } from '../../mocks/data'
import type { Worker, WorkerRequest, WorkerType } from '../../types/api'

async function saveWorker(worker: Worker | null, body: WorkerRequest): Promise<Worker> {
  return worker
    ? api.updateWorker(worker.id, body)
    : api.createWorker(body)
}

export function ColaboradoresPage({ role, roleSwitch }: PageProps) {
  const edit = canEdit(role)
  const [workers, setWorkers] = useState<Worker[]>(() => (USE_MOCKS ? WORKERS : []))
  const [loading, setLoading] = useState(!USE_MOCKS)
  const [error, setError] = useState('')
  const [query, setQuery] = useState('')
  const [type, setType] = useState<'ALL' | WorkerType>('ALL')
  const [editing, setEditing] = useState<Worker | 'new' | null>(null)

  useEffect(() => {
    if (USE_MOCKS) return
    let active = true
    api.workers()
      .then((list) => {
        if (!active) return
        setWorkers(list)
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
          <Input className="w-full sm:w-70" placeholder="Buscar por nombre, identificador o DNI" value={query} onChange={(e) => setQuery(e.target.value)} />
          <Select className="w-full sm:w-42.5" value={type} onChange={(e) => setType(e.target.value as 'ALL' | WorkerType)} aria-label="Tipo">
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
                  const s = USE_MOCKS ? scheduleOf(w.id) : null
                  return (
                    <tr key={w.id} className={w.active ? '' : 'text-subtle'}>
                      <td className={td}><PersonCell person={w} /></td>
                      <td className={`${td} font-mono text-table-number`}>{w.dni ?? '—'}</td>
                      <td className={td}><WorkerTypeBadge type={w.type} /></td>
                      <td className={`${td} font-mono text-table-number`}>{s ? `${s.startTime.slice(0, 5)}–${s.endTime.slice(0, 5)}` : 'Configurar por colaborador'}</td>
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
          onSaved={(saved) => {
            setWorkers((list) => editing === 'new' ? [...list, saved] : list.map((item) => item.id === saved.id ? saved : item))
            setEditing(null)
          }}
        />
      )}
    </Page>
  )
}

function WorkerDialog({
  worker,
  onClose,
  onSaved,
}: {
  worker: Worker | null
  onClose: () => void
  onSaved: (worker: Worker) => void
}) {
  const toast = useToast()
  const [firstNames, setFirstNames] = useState(worker?.firstNames ?? '')
  const [lastNames, setLastNames] = useState(worker?.lastNames ?? '')
  const [type, setType] = useState<WorkerType | ''>(worker?.type ?? '')
  const [dni, setDni] = useState(worker?.dni ?? '')
  const [active, setActive] = useState(worker?.active ?? true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const save = async () => {
    if (!firstNames.trim() || !lastNames.trim() || !type) {
      setError('Completa nombres, apellidos y tipo de colaborador.')
      return
    }
    if (dni.trim() && !/^\d{8}$/.test(dni.trim())) {
      setError('El DNI debe contener exactamente 8 dígitos.')
      return
    }
    const body: WorkerRequest = {
      firstNames: firstNames.trim(),
      lastNames: lastNames.trim(),
      type,
      ...(dni.trim() ? { dni: dni.trim() } : {}),
      active,
    }
    if (USE_MOCKS) {
      const saved: Worker = worker
        ? { ...worker, ...body, dni: body.dni ?? worker.dni, active: body.active ?? worker.active }
        : { id: `W-${Date.now()}`, ...body, dni: body.dni ?? null, active: body.active ?? true }
      onSaved(saved)
      toast(worker ? 'Colaborador actualizado' : 'Colaborador registrado', `${saved.firstNames} ${saved.lastNames}`.trim())
      return
    }
    setBusy(true)
    setError('')
    try {
      const saved = await saveWorker(worker, body)
      onSaved(saved)
      toast(worker ? 'Colaborador actualizado' : 'Colaborador registrado', `${saved.firstNames} ${saved.lastNames}`.trim())
    } catch (e) {
      if (e instanceof ApiError && e.status === 400) {
        setError(`Datos inválidos. Revisa nombres, apellidos, tipo y DNI. ${e.message}`)
      } else if (e instanceof ApiError && e.status === 409) {
        setError(`Conflicto: ya existe una ficha con esos datos o no se puede aplicar el estado solicitado. ${e.message}`)
      } else {
        setError(e instanceof Error ? e.message : 'No se pudo guardar el colaborador.')
      }
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open
      title={worker ? 'Editar colaborador' : 'Registrar colaborador'}
      subtitle={worker ? 'Actualiza los datos, el tipo o el estado de la ficha.' : 'Registra la ficha con los datos del colaborador.'}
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
        <Select value={String(active)} onChange={(e) => setActive(e.target.value === 'true')} disabled={busy}>
          <option value="true">Activo</option>
          <option value="false">Inactivo</option>
        </Select>
      </Field>
      <p className="text-help text-muted"><span className="text-error-700">*</span> Obligatorio</p>
    </Modal>
  )
}
