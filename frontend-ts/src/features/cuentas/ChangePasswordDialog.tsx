import { useState } from 'react'
import { Button } from '../../components/ui/Button'
import { Alert, Field, Input } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { useToast } from '../../components/ui/toast-context'
import { useAuth, USE_MOCKS } from '../../auth/auth-context'
import { api, ApiError, setCredentials } from '../../lib/api'
import { passwordProblem } from '../../lib/password'

/** Cambio de contraseña propio: PATCH /me/password. Con HTTP Basic, tras el cambio se actualizan las credenciales en memoria. */
export function ChangePasswordDialog({ onClose }: { onClose: () => void }) {
  const toast = useToast()
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [repeat, setRepeat] = useState('')
  const [tried, setTried] = useState(false)
  const [busy, setBusy] = useState(false)
  const [failure, setFailure] = useState('')
  const { session } = useAuth()
  const errors = {
    current: current ? '' : 'Escribe tu contraseña actual.',
    next: passwordProblem(next) || (next === current ? 'Debe ser distinta de la actual.' : ''),
    repeat: repeat === next ? '' : 'No coincide con la nueva contraseña.',
  }
  const save = async () => {
    setTried(true)
    setFailure('')
    if (Object.values(errors).some(Boolean)) return
    if (!USE_MOCKS) {
      setBusy(true)
      try {
        await api.changeMyPassword(current, next)
        if (session) setCredentials(session.username, next)
      } catch (e) {
        setFailure(e instanceof ApiError && e.status === 400
          ? 'La contraseña actual no es correcta o la nueva no cumple las reglas.'
          : e instanceof Error ? e.message : 'No se pudo cambiar la contraseña.')
        setBusy(false)
        return
      }
    }
    onClose()
    toast('Contraseña cambiada', 'Úsala en tu próximo ingreso')
  }
  return (
    <Modal
      open
      title="Cambiar contraseña"
      subtitle="Después del cambio seguirás con la sesión abierta."
      onClose={onClose}
      footer={<><Button onClick={onClose}>Cancelar</Button><Button variant="primary" disabled={busy} onClick={() => void save()}>{busy ? 'Guardando…' : 'Cambiar contraseña'}</Button></>}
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
      {failure && <Alert tone="error">{failure}</Alert>}
      {USE_MOCKS && <Alert tone="info">Modo prototipo: el cambio no se guarda.</Alert>}
    </Modal>
  )
}
