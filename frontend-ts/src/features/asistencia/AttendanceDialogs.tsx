import { Button } from '../../components/ui/Button'
import { WhoCard } from '../../components/ui/Display'
import { Alert, Check, Field, Input, Select } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { useToast } from '../../components/ui/toast-context'
import { fullName } from '../../lib/format'
import type { DailyAttendanceRow } from '../../types/api'

/** Registrar entrada o validar salida (POST /attendance/check-in y /check-out). Maqueta: no guarda. */
export function MarkDialog({ row, kind, onClose }: { row: DailyAttendanceRow; kind: 'entrada' | 'salida'; onClose: () => void }) {
  const toast = useToast()
  const out = kind === 'salida'
  const confirm = () => {
    onClose()
    toast(out ? 'Salida validada' : 'Entrada registrada', fullName(row))
  }
  return (
    <Modal
      open
      title={out ? 'Registrar y validar salida' : 'Registrar entrada'}
      subtitle="Confirma a quién corresponde la marcación."
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose}>Cancelar</Button>
          <Button variant="primary" onClick={confirm}>{out ? 'Validar salida' : 'Registrar entrada'}</Button>
        </>
      }
    >
      <WhoCard person={row} extra={`. Horario ${row.formalStartTime} a ${row.formalEndTime}`} />
      {out && <Alert tone="info">Entrada registrada a las {row.entryAt}. La jornada sigue abierta hasta validar la salida.</Alert>}
      <Field label={`Hora de ${kind}`} required help="Formato de 24 horas. Se completa con la hora actual.">
        <Input className="w-[180px] font-mono" defaultValue={out ? '15:30' : '08:12'} />
      </Field>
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

/** Corregir una marcación con motivo (PATCH /attendance/{id}/marks). Maqueta: no guarda. */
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
          <Button variant="primary" onClick={() => { onClose(); toast('Marcación corregida', `${fullName(row)}, jornada recalculada`) }}>Guardar corrección</Button>
        </>
      }
    >
      <WhoCard person={row} />
      <Field label="Marcación" required>
        <Select>
          <option>Entrada, {row.entryAt}</option>
          {row.exitAt && <option>Salida, {row.exitAt}</option>}
        </Select>
      </Field>
      <div className="grid grid-cols-2 gap-3.5">
        <Field label="Hora registrada"><Input readOnly className="font-mono" value={row.entryAt ?? ''} /></Field>
        <Field label="Hora correcta" required><Input className="font-mono" placeholder="HH:MM" /></Field>
      </div>
      <Field label="Motivo" required><Input placeholder="Por ejemplo: se registró con la hora equivocada" /></Field>
      <Alert tone="warning">Al guardar, el sistema recalcula la jornada y la marca como corregida.</Alert>
    </Modal>
  )
}
