import { useState } from 'react'
import { Button } from '../../components/ui/Button'
import { Alert, Field, Select, TextArea } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { useToast } from '../../components/ui/toast-context'
import { POLICY } from '../../lib/domain'
import { dateDMY, duration, workdays } from '../../lib/format'
import { DAYS, attendanceBetween, justificationFor, TODAY } from '../../mocks/data'

/** Enviar justificación con documento (POST /api/v1/me/justifications, pendiente en el backend). */
export function UploadDialog({ personId, initialDate, onClose }: { personId: string; initialDate?: string; onClose: () => void }) {
  const toast = useToast()
  const incidents = attendanceBetween(DAYS[0], TODAY, personId)
    .filter((r) => (r.calculations?.lateSeconds || r.absent) && !justificationFor(personId, r.date))
    .reverse()
  const [date, setDate] = useState(initialDate ?? incidents[0]?.date ?? '')
  const [file, setFile] = useState<string>('')
  const late = date ? workdays(date, TODAY).length - 1 > POLICY.justificationDeadlineDays : false

  return (
    <Modal
      open
      title="Enviar justificación"
      subtitle="Adjunta el documento que sustenta la incidencia."
      onClose={onClose}
      footer={
        <>
          <Button onClick={onClose}>Cancelar</Button>
          <Button variant="primary" disabled={!incidents.length} onClick={() => { onClose(); toast('Justificación enviada', late ? 'Quedó como fuera de plazo' : 'En revisión por el Administrador') }}>
            Enviar justificación
          </Button>
        </>
      }
    >
      {incidents.length ? (
        <Field label="Incidencia" required>
          <Select value={date} onChange={(e) => setDate(e.target.value)}>
            {incidents.map((r) => {
              const isLate = workdays(r.date, TODAY).length - 1 > POLICY.justificationDeadlineDays
              return (
                <option key={r.date} value={r.date}>
                  {dateDMY(r.date)}, {r.absent ? 'Inasistencia' : `Tardanza ${duration(r.calculations?.lateSeconds ?? 0)}`}
                  {isLate ? ' (fuera de plazo)' : ''}
                </option>
              )
            })}
          </Select>
        </Field>
      ) : (
        <Alert tone="success">No tienes incidencias pendientes de justificar.</Alert>
      )}
      {date && (late ? (
        <Alert tone="error">Esta incidencia supera el plazo de {POLICY.justificationDeadlineDays} días hábiles. Puedes enviarla, pero quedará como "Fuera de plazo" hasta que el Administrador la admita.</Alert>
      ) : (
        <Alert tone="info">Dentro de plazo.</Alert>
      ))}
      <Field label="Motivo" required><TextArea placeholder="Explica brevemente qué ocurrió" /></Field>
      <Field label="Documento" required>
        <span className="block cursor-pointer rounded-[10px] border-[1.5px] border-dashed border-primary-200 bg-primary-50 p-[18px] text-center text-label font-normal text-muted">
          <input type="file" accept=".pdf,.jpg,.jpeg,.png" className="sr-only" onChange={(e) => setFile(e.target.files?.[0]?.name ?? '')} />
          <b className="text-primary-700">{file || 'Selecciona un archivo'}</b>
          {!file && ' o arrástralo aquí'}
          <br />
          <span className="text-help">PDF, JPG o PNG, hasta {POLICY.maxFileMb} MB</span>
        </span>
      </Field>
    </Modal>
  )
}
