import { useState } from 'react'
import { USE_MOCKS } from '../../auth/auth-context'
import { Button } from '../../components/ui/Button'
import { WhoCard } from '../../components/ui/Display'
import { Alert, Check, Field, Input, Select } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { useToast } from '../../components/ui/toast-context'
import { api } from '../../lib/api'
import { fullName } from '../../lib/format'
import type { DailyAttendanceRow } from '../../types/api'

/** Registrar entrada o validar salida (POST /attendance/check-out en Sprint 1). */
export function MarkDialog({
  row,
  kind,
  onClose,
  onCheckedOut,
}: {
  row: DailyAttendanceRow
  kind: 'entrada' | 'salida'
  onClose: () => void
  onCheckedOut?: (updated: DailyAttendanceRow) => void
}) {
  const toast = useToast()
  const out = kind === 'salida'
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const confirm = async () => {
    if (USE_MOCKS) {
      onClose()
      toast(out ? 'Salida validada' : 'Entrada registrada', fullName(row))
      return
    }
    if (!out) {
      setError('En Sprint 1, la entrada la registra el propio trabajador desde su sesión.')
      return
    }
    if (!row.attendanceId) {
      setError('La marcación seleccionada no tiene identificador de asistencia.')
      return
    }
    setBusy(true)
    setError('')
    try {
      const updated = await api.checkOut(row.attendanceId, {
        id: row.workerId,
        firstNames: row.firstNames,
        lastNames: row.lastNames,
        type: row.workerType,
        dni: null,
        active: true,
      })
      onCheckedOut?.(updated)
      onClose()
      toast('Salida validada', fullName(row))
    } catch (e) {
      setError(e instanceof Error ? e.message : 'No se pudo validar la salida.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      open
      title={out ? 'Registrar y validar salida' : 'Registrar entrada'}
      subtitle="Confirma a quién corresponde la marcación."
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose} disabled={busy}>Cancelar</Button>
          <Button variant="primary" onClick={confirm} disabled={busy}>
            {busy ? 'Validando…' : out ? 'Validar salida' : 'Registrar entrada'}
          </Button>
        </>
      }
    >
      {error && <Alert tone="error">{error}</Alert>}
      <WhoCard person={row} extra={`. Horario ${row.formalStartTime} a ${row.formalEndTime}`} />
      {out && <Alert tone="info">Entrada registrada a las {row.entryAt}. La jornada sigue abierta hasta validar la salida.</Alert>}
      {USE_MOCKS && (
        <Field label={`Hora de ${kind}`} required help="Formato de 24 horas. Se completa con la hora actual.">
          <Input className="w-full font-mono sm:w-[180px]" defaultValue={out ? '15:30' : '08:12'} />
        </Field>
      )}
      {out ? (
        <>
          <Check title="Salida anticipada autorizada" help={`Para salidas antes de las ${row.formalEndTime}. No genera penalización y el tiempo no laborado no cuenta como trabajado.`} />
          <Check title="Horas extras solicitadas" help={`Para salidas después de las ${row.formalEndTime}. Solo se reconocen si se pidió al colaborador quedarse.`} />
        </>
      ) : (
        <Alert tone="warning">Si ya tiene entrada, se conserva la hora original. Tolerancia vigente: {row.toleranceMinutes} min.</Alert>
      )}
    </Modal>
  )
}

/** Corregir una marcación con motivo (PATCH /attendance/{id}/marks, pendiente en Sprint 2). */
export function CorrectMarkDialog({ row, onClose }: { row: DailyAttendanceRow; onClose: () => void }) {
  const toast = useToast()
  return (
    <Modal
      open
      title="Corregir marcación"
      subtitle="La corrección queda en el historial con su motivo."
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose}>Cancelar</Button>
          <Button
            variant="primary"
            disabled={!USE_MOCKS}
            onClick={() => {
              onClose()
              toast('Marcación corregida', `${fullName(row)}, jornada recalculada`)
            }}
          >
            Guardar corrección
          </Button>
        </>
      }
    >
      {!USE_MOCKS && <Alert tone="info">La corrección manual de marcaciones (PATCH /attendance/&#123;id&#125;/marks) está pendiente para el Sprint 2.</Alert>}
      <WhoCard person={row} />
      <Field label="Marcación" required>
        <Select>
          <option>Entrada, {row.entryAt}</option>
          {row.exitAt && <option>Salida, {row.exitAt}</option>}
        </Select>
      </Field>
      <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2">
        <Field label="Hora registrada"><Input readOnly className="font-mono" value={row.entryAt ?? ''} /></Field>
        <Field label="Hora correcta" required><Input className="font-mono" placeholder="HH:MM" /></Field>
      </div>
      <Field label="Motivo" required><Input placeholder="Por ejemplo: se registró con la hora equivocada" /></Field>
      <Alert tone="warning">Al guardar, el sistema recalcula la jornada y la marca como corregida.</Alert>
    </Modal>
  )
}
