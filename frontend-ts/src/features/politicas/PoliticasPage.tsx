import { useEffect, useState } from 'react'
import { Page } from '../../app/Page'
import type { PageProps } from '../../app/types'
import { USE_MOCKS } from '../../auth/auth-context'
import { WorkerTypeBadge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { PersonCell } from '../../components/ui/Display'
import { Alert, Field, Input } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { Panel } from '../../components/ui/Panel'
import { useToast } from '../../components/ui/toast-context'
import { api, ApiError, type BackendScheduleResponse } from '../../lib/api'
import { POLICY, WORKER_TYPES } from '../../lib/domain'
import { dateDMY } from '../../lib/format'
import { td, tdWrap, th } from '../../lib/table'
import { scheduleOf, TODAY, WORKERS } from '../../mocks/data'
import type { Worker, WorkerType } from '../../types/api'

/** Solo Administrador. Conecta el horario formal global (GET/POST/PUT /api/v1/schedule) en Sprint 1. */
export function PoliticasPage({ roleSwitch }: PageProps) {
  const toast = useToast()
  const [workers, setWorkers] = useState<Worker[]>(() => (USE_MOCKS ? WORKERS : []))
  const [globalSchedule, setGlobalSchedule] = useState<BackendScheduleResponse | null>(null)
  const [startTime, setStartTime] = useState('08:00')
  const [endTime, setEndTime] = useState('17:00')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [assigning, setAssigning] = useState<Worker | null>(null)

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
        if (schedule) {
          setStartTime(schedule.startTime.slice(0, 5))
          setEndTime(schedule.endTime.slice(0, 5))
        }
      })
      .catch((e) => {
        if (!active) return
        setError(e instanceof Error ? e.message : 'No se pudo cargar el horario vigente.')
      })
    return () => {
      active = false
    }
  }, [])

  const saveGlobalSchedule = async () => {
    if (USE_MOCKS) {
      toast('Horario guardado', 'Maqueta: no se guardan datos')
      return
    }
    if (startTime >= endTime) {
      setError('La hora de salida debe ser posterior a la entrada en el mismo día.')
      return
    }
    setBusy(true)
    setError('')
    try {
      const payload = { startTime: startTime.slice(0, 5), endTime: endTime.slice(0, 5) }
      const saved = globalSchedule ? await api.updateSchedule(payload) : await api.createSchedule(payload)
      setGlobalSchedule(saved)
      setStartTime(saved.startTime.slice(0, 5))
      setEndTime(saved.endTime.slice(0, 5))
      toast('Horario formal guardado', `${saved.startTime.slice(0, 5)} a ${saved.endTime.slice(0, 5)}`)
    } catch (e) {
      setError(e instanceof Error ? e.message : 'No se pudo guardar el horario.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Page crumb="Gestión / Horarios y políticas" title="Horarios y políticas" lead="Define el horario formal vigente y consulta las reglas aplicables por tipo de colaborador." roleSwitch={roleSwitch}>
      {error && <Alert tone="error">{error}</Alert>}
      {!USE_MOCKS && (
        <Panel id="horario-global" title="Horario formal global (Backend Sprint 1)">
          <div className="flex flex-col gap-3.5 p-[18px]">
            <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2">
              <Field label="Hora de entrada" required>
                <Input type="time" step="60" className="font-mono" value={startTime} onChange={(e) => setStartTime(e.target.value)} disabled={busy} />
              </Field>
              <Field label="Hora de salida" required>
                <Input type="time" step="60" className="font-mono" value={endTime} onChange={(e) => setEndTime(e.target.value)} disabled={busy} />
              </Field>
            </div>
            <Alert tone="info">
              {globalSchedule
                ? `Horario vigente compartido: ${globalSchedule.startTime.slice(0, 5)} a ${globalSchedule.endTime.slice(0, 5)}.`
                : 'Aún no hay un horario formal configurado en el servidor.'}
            </Alert>
            <div className="flex justify-end">
              <Button variant="primary" className="w-full sm:w-auto" onClick={saveGlobalSchedule} disabled={busy}>
                {busy ? 'Guardando…' : globalSchedule ? 'Actualizar horario' : 'Crear horario'}
              </Button>
            </div>
          </div>
        </Panel>
      )}
      <Panel id="horarios" title="Horario asignado por colaborador" grow>
        <div className="w-full overflow-x-auto">
          <table className="w-full border-collapse">
            <thead>
              <tr>{['Colaborador', 'Tipo', 'Entrada', 'Salida', 'Tolerancia', 'Vigente desde', 'Acción'].map((h) => <th key={h} className={th}>{h}</th>)}</tr>
            </thead>
            <tbody>
              {workers.filter((w) => w.active).map((w) => {
                const s = USE_MOCKS ? scheduleOf(w.id) : null
                const entry = s ? s.startTime : globalSchedule ? globalSchedule.startTime.slice(0, 5) : '—'
                const exit = s ? s.endTime : globalSchedule ? globalSchedule.endTime.slice(0, 5) : '—'
                return (
                  <tr key={w.id}>
                    <td className={td}><PersonCell person={w} /></td>
                    <td className={td}><WorkerTypeBadge type={w.type} /></td>
                    <td className={`${td} font-mono text-table-number`}>{entry}</td>
                    <td className={`${td} font-mono text-table-number`}>{exit}</td>
                    <td className={`${td} font-mono text-table-number`}>{s ? `${s.toleranceMinutes} min` : '0 min'}</td>
                    <td className={`${td} font-mono text-table-number`}>{s ? dateDMY(s.effectiveFrom) : 'Global'}</td>
                    <td className={td}>
                      <Button variant="ghost" size="sm" onClick={() => setAssigning(w)} disabled={!USE_MOCKS}>
                        {USE_MOCKS ? 'Asignar nuevo horario' : 'Horario global'}
                      </Button>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      </Panel>
      <div className="grid shrink-0 grid-cols-1 gap-4 xl:grid-cols-2">
        <Panel id="politicas-generales" title="Refrigerio y justificaciones">
          <div className="flex flex-col gap-3.5 p-[18px]">
            <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2">
              <Field label="Refrigerio" help="Regla fija, una vez por jornada."><Input readOnly className="font-mono" value={`${POLICY.lunchMinutes} min`} /></Field>
              <Field label="Plazo para justificar" required help="En días hábiles desde la incidencia."><Input className="font-mono" defaultValue={POLICY.justificationDeadlineDays} /></Field>
            </div>
            <Alert tone="info">Pasado el plazo, el colaborador puede enviar la justificación, pero queda "Fuera de plazo" hasta que la admitas o la rechaces.</Alert>
            <div className="flex justify-end"><Button variant="primary" className="w-full sm:w-auto" onClick={() => toast('Políticas guardadas', USE_MOCKS ? 'Maqueta: no se guardan datos' : 'Pendiente en Sprint 2')}>Guardar políticas</Button></div>
          </div>
        </Panel>
        <Panel id="reglas-extras" title="Reglas de horas extras por tipo">
          <div className="w-full overflow-x-auto">
            <table className="w-full border-collapse">
              <thead><tr><th className={th}>Tipo</th><th className={th}>Se cuentan</th></tr></thead>
              <tbody>
                {(Object.keys(WORKER_TYPES) as WorkerType[]).map((t) => (
                  <tr key={t}><td className={td}><WorkerTypeBadge type={t} /></td><td className={tdWrap}>{WORKER_TYPES[t].rule}, solo si se solicitaron.</td></tr>
                ))}
              </tbody>
            </table>
          </div>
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
          <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-3">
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
