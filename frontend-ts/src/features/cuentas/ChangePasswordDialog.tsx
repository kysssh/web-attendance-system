import { useState } from 'react'
import { Button } from '../../components/ui/Button'
import { Alert, Field, Input } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { useToast } from '../../components/ui/toast-context'
import { passwordProblem } from '../../lib/password'

/** Cambio de contraseña propio. Requiere PATCH /api/v1/me/password (propuesto al backend). */
export function ChangePasswordDialog({ onClose }: { onClose: () => void }) {
  const toast = useToast()
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [repeat, setRepeat] = useState('')
  const [tried, setTried] = useState(false)
  const errors = {
    current: current ? '' : 'Escribe tu contraseña actual.',
    next: passwordProblem(next) || (next === current ? 'Debe ser distinta de la actual.' : ''),
    repeat: repeat === next ? '' : 'No coincide con la nueva contraseña.',
  }
  const save = () => {
    setTried(true)
    if (Object.values(errors).some(Boolean)) return
    onClose()
    toast('Contraseña cambiada', 'Úsala en tu próximo ingreso')
  }
  return (
    <Modal
      open
      title="Cambiar contraseña"
      subtitle="Después del cambio seguirás con la sesión abierta."
      onClose={onClose}
      footer={<><Button onClick={onClose}>Cancelar</Button><Button variant="primary" onClick={save}>Cambiar contraseña</Button></>}
    >
      <Field label="Contraseña actual" required error={tried ? errors.current : ''}>
        <Input type="password" autoComplete="current-password" value={current} onChange={(e) => setCurrent(e.target.value)} />
      </Field>
      <Field label="Nueva contraseña" required error={tried ? errors.next : ''} help="Al menos 12 caracteres, con letras y algún dígito o símbolo.">
        <Input type="password" autoComplete="new-password" value={next} onChange={(e) => setNext(e.target.value)} />
      </Field>
      <Field label="Repite la nueva contraseña" required error={tried ? errors.repeat : ''}>
        <Input type="password" autoComplete="new-password" value={repeat} onChange={(e) => setRepeat(e.target.value)} />
      </Field>
      <Alert tone="info">Prototipo: el cambio aún no se guarda. Falta el endpoint en el backend.</Alert>
    </Modal>
  )
}
