import { useEffect, useState } from 'react'
import { Page } from '../../app/Page'
import type { PageProps } from '../../app/types'
import { USE_MOCKS } from '../../auth/auth-context'
import { WorkerTypeBadge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { PersonCell } from '../../components/ui/Display'
import { Alert, Field, Input, Select } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { Panel } from '../../components/ui/Panel'
import { useToast } from '../../components/ui/toast-context'
import { api, ApiError } from '../../lib/api'
import { POLICY, WORKER_TYPES } from '../../lib/domain'
import { dateDMY } from '../../lib/format'
import { td, tdWrap, th } from '../../lib/table'
import { scheduleOf, TODAY, WORKERS } from '../../mocks/data'
import type { Worker, WorkerSchedule, WorkerType } from '../../types/api'

const today = () => {
  const date = new Date()
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

/** Horarios individuales por colaborador, junto con las reglas de horas extras. */
export function PoliticasPage({ roleSwitch }: PageProps) {
  const toast = useToast()
  const [workers, setWorkers] = useState<Worker[]>(() => (USE_MOCKS ? WORKERS : []))
  const [workerId, setWorkerId] = useState(() => USE_MOCKS ? WORKERS.find((worker) => worker.active)?.id ?? '' : '')
  const [currentSchedule, setCurrentSchedule] = useState<WorkerSchedule | null>(null)
  const [history, setHistory] = useState<WorkerSchedule[]>([])
  const [startTime, setStartTime] = useState('08:00')
  const [endTime, setEndTime] = useState('17:00')
  const [toleranceMinutes, setToleranceMinutes] = useState('5')
  const [effectiveFrom, setEffectiveFrom] = useState(USE_MOCKS ? TODAY : today())
  const [loadingWorkers, setLoadingWorkers] = useState(!USE_MOCKS)
  const [loadedScheduleFor, setLoadedScheduleFor] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [assigning, setAssigning] = useState<Worker | null>(null)

  useEffect(() => {
    if (USE_MOCKS) return
    let active = true
    api.workers()
      .then((list) => {
        if (!active) return
        setWorkers(list)
        setWorkerId(list.find((worker) => worker.active)?.id ?? '')
      })
      .catch((e) => {
        if (active) setError(e instanceof Error ? e.message : 'No se pudieron cargar los colaboradores.')
      })
      .finally(() => {
        if (active) setLoadingWorkers(false)
      })
    return () => { active = false }
  }, [])

  useEffect(() => {
    if (USE_MOCKS || !workerId) return
    let active = true
    Promise.all([
      api.workerSchedule(workerId).catch((e: unknown) => {
        if (e instanceof ApiError && e.status === 404) return null
        throw e
      }),
      api.workerScheduleHistory(workerId),
    ])
      .then(([schedule, versions]) => {
        if (!active) return
        setError('')
        setCurrentSchedule(schedule)
        setHistory(versions)
        if (schedule) {
          setStartTime(schedule.startTime.slice(0, 5))
          setEndTime(schedule.endTime.slice(0, 5))
          setToleranceMinutes(String(schedule.toleranceMinutes))
        } else {
          setStartTime('08:00')
          setEndTime('17:00')
          setToleranceMinutes('5')
        }
        setEffectiveFrom(today())
      })
      .catch((e) => {
        if (active) {
          setCurrentSchedule(null)
          setHistory([])
          setError(e instanceof Error ? e.message : 'No se pudo cargar el horario del colaborador.')
        }
      })
      .finally(() => {
        if (active) setLoadedScheduleFor(workerId)
      })
    return () => { active = false }
  }, [workerId])

  const saveSchedule = async () => {
    if (USE_MOCKS) {
      toast('Horario guardado', 'Maqueta: no se guardan datos')
      return
    }
    const tolerance = Number(toleranceMinutes)
    if (!workerId) {
      setError('Selecciona un colaborador.')
      return
    }
    if (startTime >= endTime) {
      setError('La hora de salida debe ser posterior a la entrada en el mismo día.')
      return
    }
    if (!Number.isInteger(tolerance) || tolerance < 0 || tolerance > 1439) {
      setError('La tolerancia debe ser un número entero entre 0 y 1439 minutos.')
      return
    }
    if (!effectiveFrom || effectiveFrom < today()) {
      setError('La vigencia debe comenzar hoy o en una fecha futura.')
      return
    }
    setBusy(true)
    setError('')
    try {
      const saved = await api.updateWorkerSchedule(workerId, {
        startTime,
        endTime,
        toleranceMinutes: tolerance,
        effectiveFrom,
      })
      setCurrentSchedule(saved)
      setHistory(await api.workerScheduleHistory(workerId))
      toast('Horario guardado', `${saved.startTime.slice(0, 5)} a ${saved.endTime.slice(0, 5)}`)
    } catch (e) {
      setError(e instanceof Error ? e.message : 'No se pudo guardar el horario.')
    } finally {
      setBusy(false)
    }
  }

  const selectedWorker = workers.find((worker) => worker.id === workerId)
  const loadingSchedule = Boolean(workerId) && loadedScheduleFor !== workerId

  return (
    <Page crumb="Gestión / Horarios y políticas" title="Horarios y políticas" lead="Consulta y asigna horarios por colaborador; las reglas de horas extras se mantienen por tipo." roleSwitch={roleSwitch}>
      {error && <Alert tone="error">{error}</Alert>}
      {!USE_MOCKS ? (
        <Panel id="horario-individual" title="Horario por colaborador">
          <div className="flex flex-col gap-3.5 p-4.5">
            <Field label="Colaborador" required>
              <Select value={workerId} onChange={(e) => setWorkerId(e.target.value)} disabled={loadingWorkers || busy}>
                <option value="" disabled>{loadingWorkers ? 'Cargando colaboradores…' : 'Selecciona un colaborador'}</option>
                {workers.map((worker) => <option key={worker.id} value={worker.id}>{worker.firstNames} {worker.lastNames}{worker.active ? '' : ' (inactivo)'}</option>)}
              </Select>
            </Field>
            {workerId && (
              <>
                {loadingSchedule ? <p className="text-muted">Consultando horario e historial…</p> : (
                  <>
                    <Alert tone="info">
                      {currentSchedule
                        ? `Horario vigente de ${selectedWorker?.firstNames ?? 'este colaborador'}: ${currentSchedule.startTime.slice(0, 5)} a ${currentSchedule.endTime.slice(0, 5)}, tolerancia ${currentSchedule.toleranceMinutes} min; vigente desde ${dateDMY(currentSchedule.effectiveFrom)}.`
                        : 'Este colaborador aún no tiene un horario vigente.'}
                    </Alert>
                    <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2">
                      <Field label="Hora de entrada" required><Input type="time" step="60" className="font-mono" value={startTime} onChange={(e) => setStartTime(e.target.value)} disabled={busy} /></Field>
                      <Field label="Hora de salida" required><Input type="time" step="60" className="font-mono" value={endTime} onChange={(e) => setEndTime(e.target.value)} disabled={busy} /></Field>
                      <Field label="Tolerancia (minutos)" required><Input type="number" min="0" max="1439" step="1" className="font-mono" value={toleranceMinutes} onChange={(e) => setToleranceMinutes(e.target.value)} disabled={busy} /></Field>
                      <Field label="Vigente desde" required help="Hoy o una fecha futura."><Input type="date" className="font-mono" value={effectiveFrom} min={today()} onChange={(e) => setEffectiveFrom(e.target.value)} disabled={busy} /></Field>
                    </div>
                    <div className="flex justify-end">
                      <Button variant="primary" className="w-full sm:w-auto" onClick={saveSchedule} disabled={busy}>
                        {busy ? 'Guardando…' : 'Guardar horario'}
                      </Button>
                    </div>
                  </>
                )}
              </>
            )}
          </div>
          {workerId && !loadingSchedule && history.length > 0 && (
            <div className="w-full overflow-x-auto">
              <table className="w-full border-collapse">
                <thead><tr>{['Entrada', 'Salida', 'Tolerancia', 'Vigente desde', 'Estado'].map((heading) => <th key={heading} className={th}>{heading}</th>)}</tr></thead>
                <tbody>
                  {history.map((version) => (
                    <tr key={version.id ?? `${version.effectiveFrom}-${version.startTime}`}>
                      <td className={`${td} font-mono text-table-number`}>{version.startTime.slice(0, 5)}</td>
                      <td className={`${td} font-mono text-table-number`}>{version.endTime.slice(0, 5)}</td>
                      <td className={`${td} font-mono text-table-number`}>{version.toleranceMinutes} min</td>
                      <td className={`${td} font-mono text-table-number`}>{dateDMY(version.effectiveFrom)}</td>
                      <td className={td}>{version.superseded ? 'Sustituido' : version.effectiveFrom > today() ? 'Programado' : 'Vigente'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Panel>
      ) : (
        <Panel id="horarios" title="Horario asignado por colaborador" grow>
          <div className="w-full overflow-x-auto">
            <table className="w-full border-collapse">
              <thead>
                <tr>{['Colaborador', 'Tipo', 'Entrada', 'Salida', 'Tolerancia', 'Vigente desde', 'Acción'].map((heading) => <th key={heading} className={th}>{heading}</th>)}</tr>
              </thead>
              <tbody>
                {workers.filter((worker) => worker.active).map((worker) => {
                  const schedule = scheduleOf(worker.id)
                  return (
                    <tr key={worker.id}>
                      <td className={td}><PersonCell person={worker} /></td>
                      <td className={td}><WorkerTypeBadge type={worker.type} /></td>
                      <td className={`${td} font-mono text-table-number`}>{schedule.startTime}</td>
                      <td className={`${td} font-mono text-table-number`}>{schedule.endTime}</td>
                      <td className={`${td} font-mono text-table-number`}>{schedule.toleranceMinutes} min</td>
                      <td className={`${td} font-mono text-table-number`}>{dateDMY(schedule.effectiveFrom)}</td>
                      <td className={td}><Button variant="ghost" size="sm" onClick={() => setAssigning(worker)}>Asignar nuevo horario</Button></td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        </Panel>
      )}
      <div className="grid shrink-0 grid-cols-1 gap-4 xl:grid-cols-2">
        <Panel id="politicas-generales" title="Refrigerio y justificaciones">
          <div className="flex flex-col gap-3.5 p-4.5">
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
                {(Object.keys(WORKER_TYPES) as WorkerType[]).map((type) => (
                  <tr key={type}><td className={td}><WorkerTypeBadge type={type} /></td><td className={tdWrap}>{WORKER_TYPES[type].rule}, solo si se solicitaron.</td></tr>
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
          footer={<><Button onClick={() => setAssigning(null)}>Cancelar</Button><Button variant="primary" onClick={() => { setAssigning(null); toast('Horario asignado', 'Maqueta: no se guardan datos') }}>Asignar horario</Button></>}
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
