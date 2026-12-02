import { useState } from 'react'
import { USE_MOCKS } from '../../auth/auth-context'
import { Button } from '../../components/ui/Button'
import { WhoCard } from '../../components/ui/Display'
import { Alert, Field, Input, Select } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { useToast } from '../../components/ui/toast-context'
import { api } from '../../lib/api'
import { fullName } from '../../lib/format'
import type { DailyAttendanceRow, Worker } from '../../types/api'

const currentTime = () => {
  const date = new Date()
  return `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
}

const rowAsWorker = (row: DailyAttendanceRow): Worker => ({
  id: row.workerId,
  firstNames: row.firstNames,
  lastNames: row.lastNames,
  type: row.workerType,
  dni: null,
  active: true,
})

/** Registrar entrada o salida administrativa. */
export function MarkDialog({
  row,
  kind,
  isAdministrator,
  onClose,
  onUpdated,
}: {
  row: DailyAttendanceRow
  kind: 'entrada' | 'salida'
  isAdministrator: boolean
  onClose: () => void
  onUpdated: (updated: DailyAttendanceRow) => void
}) {
  const toast = useToast()
  const out = kind === 'salida'
  const [at, setAt] = useState(() => USE_MOCKS ? (out ? '15:30' : '08:12') : currentTime())
  const [earlyDepartureAuthorized, setEarlyDepartureAuthorized] = useState(row.earlyDepartureAuthorized)
  const [overtimeRequested, setOvertimeRequested] = useState(row.overtimeRequested)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const confirm = async () => {
    if (!isAdministrator) {
      setError('Solo el rol Administrador puede registrar marcaciones.')
      return
    }
    if (USE_MOCKS) {
      onClose()
      toast(out ? 'Salida validada' : 'Entrada registrada', fullName(row))
      return
    }
    if (!at) {
      setError('Indica la hora de la marcación.')
      return
    }
    if (out && !row.attendanceId) {
      setError('La marcación seleccionada no tiene identificador de asistencia.')
      return
    }
    setBusy(true)
    setError('')
    try {
      const worker = rowAsWorker(row)
      const updated = out
        ? await api.checkOut(row.attendanceId!, { at, earlyDepartureAuthorized, overtimeRequested }, worker)
        : await api.checkIn(worker, at)
      onUpdated(updated)
      onClose()
      toast(out ? 'Salida registrada' : 'Entrada registrada', fullName(row))
    } catch (e) {
      setError(e instanceof Error ? e.message : `No se pudo registrar la ${kind}.`)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open
      title={out ? 'Registrar salida' : 'Registrar entrada'}
      subtitle="Confirma a quién corresponde la marcación."
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose} disabled={busy}>Cancelar</Button>
          <Button variant="primary" onClick={confirm} disabled={!isAdministrator || busy}>
            {busy ? 'Guardando…' : out ? 'Registrar salida' : 'Registrar entrada'}
          </Button>
        </>
      }
    >
      {error && <Alert tone="error">{error}</Alert>}
      <WhoCard person={row} extra={`. Horario ${row.formalStartTime ?? 'no asignado'} a ${row.formalEndTime ?? 'no asignado'}`} />
      {out && <Alert tone="info">Entrada registrada a las {row.entryAt}. La jornada sigue abierta hasta registrar la salida.</Alert>}
      <Field label={`Hora de ${kind}`} required help="Formato de 24 horas.">
        <Input type="time" step="60" className="font-mono" value={at} onChange={(e) => setAt(e.target.value)} disabled={!isAdministrator || busy} />
      </Field>
      {out ? (
        <>
          <label className="flex min-h-11 cursor-pointer items-start gap-2.5 rounded-control border border-border px-3 py-2.5">
            <input type="checkbox" checked={earlyDepartureAuthorized} onChange={(e) => setEarlyDepartureAuthorized(e.target.checked)} disabled={!isAdministrator || busy} className="mt-1 size-4 accent-primary-700" />
            <span><b>Salida anticipada autorizada</b><small className="block text-help text-muted">Para salidas antes de las {row.formalEndTime ?? 'la hora de salida asignada'}; el tiempo autorizado no cuenta como trabajado.</small></span>
          </label>
          <label className="flex min-h-11 cursor-pointer items-start gap-2.5 rounded-control border border-border px-3 py-2.5">
            <input type="checkbox" checked={overtimeRequested} onChange={(e) => setOvertimeRequested(e.target.checked)} disabled={!isAdministrator || busy} className="mt-1 size-4 accent-primary-700" />
            <span><b>Horas extras solicitadas</b><small className="block text-help text-muted">Solo se reconocen si se pidió al colaborador quedarse.</small></span>
          </label>
        </>
      ) : (
        <Alert tone="warning">Tolerancia vigente: {row.toleranceMinutes} min.</Alert>
      )}
    </Modal>
  )
}

/** Corregir una marcación con motivo (PATCH /attendance/{id}/marks). */
export function CorrectMarkDialog({
  row,
  isAdministrator,
  onClose,
  onUpdated,
}: {
  row: DailyAttendanceRow
  isAdministrator: boolean
  onClose: () => void
  onUpdated: (updated: DailyAttendanceRow) => void
}) {
  const toast = useToast()
  const [field, setField] = useState<'ENTRY' | 'EXIT'>('ENTRY')
  const [at, setAt] = useState(row.entryAt ?? '')
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const changeField = (next: 'ENTRY' | 'EXIT') => {
    setField(next)
    setAt(next === 'ENTRY' ? row.entryAt ?? '' : row.exitAt ?? '')
  }

  const save = async () => {
    if (!isAdministrator) {
      setError('Solo el rol Administrador puede corregir marcaciones.')
      return
    }
    if (!row.attendanceId) {
      setError('La marcación seleccionada no tiene identificador de asistencia.')
      return
    }
    if (!at || !reason.trim()) {
      setError('Indica la hora correcta y el motivo de la corrección.')
      return
    }
    if (USE_MOCKS) {
      onClose()
      toast('Marcación corregida', `${fullName(row)}, jornada recalculada`)
      return
    }
    setBusy(true)
    setError('')
    try {
      const updated = await api.correctMark(
        row.attendanceId,
        { field, at, reason: reason.trim() },
        rowAsWorker(row),
      )
      onUpdated(updated)
      onClose()
      toast('Marcación corregida', `${fullName(row)}, jornada recalculada`)
    } catch (e) {
      setError(e instanceof Error ? e.message : 'No se pudo corregir la marcación.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open
      title="Corregir marcación"
      subtitle="La corrección queda en el historial con su motivo."
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose} disabled={busy}>Cancelar</Button>
          <Button variant="primary" disabled={!isAdministrator || busy} onClick={save}>
            {busy ? 'Guardando…' : 'Guardar corrección'}
          </Button>
        </>
      }
    >
      {error && <Alert tone="error">{error}</Alert>}
      <WhoCard person={row} />
      <Field label="Marcación" required>
        <Select value={field} onChange={(e) => changeField(e.target.value as 'ENTRY' | 'EXIT')} disabled={!isAdministrator || busy}>
          <option value="ENTRY">Entrada, {row.entryAt ?? 'sin hora'}</option>
          {row.exitAt && <option value="EXIT">Salida, {row.exitAt}</option>}
        </Select>
      </Field>
      <Field label="Hora correcta" required>
        <Input type="time" step="60" className="font-mono" value={at} onChange={(e) => setAt(e.target.value)} disabled={!isAdministrator || busy} />
      </Field>
      <Field label="Motivo" required>
        <Input value={reason} onChange={(e) => setReason(e.target.value)} maxLength={500} placeholder="Por ejemplo: se registró con la hora equivocada" disabled={!isAdministrator || busy} />
      </Field>
      <Alert tone="warning">Al guardar, el sistema recalcula la jornada y la marca como corregida.</Alert>
    </Modal>
  )
}
