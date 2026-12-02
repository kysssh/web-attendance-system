import { useEffect, useState } from 'react'
import { Page } from '../../app/Page'
import type { PageProps } from '../../app/types'
import { USE_MOCKS } from '../../auth/auth-context'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { Card, PersonCell } from '../../components/ui/Display'
import { Alert, Field, Input, Select } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { Panel } from '../../components/ui/Panel'
import { useToast } from '../../components/ui/toast-context'
import { api, ApiError } from '../../lib/api'
import { passwordProblem, temporaryPassword } from '../../lib/password'
import { ROLE_LABEL } from '../../lib/roles'
import { td, th } from '../../lib/table'
import { ACCOUNTS } from '../../mocks/accounts'
import { WORKERS } from '../../mocks/data'
import type { UserAccount, UserRole, Worker } from '../../types/api'

const ROLE_BADGE: Record<UserRole, string> = {
  ADMINISTRATOR: 'border-primary-200 bg-primary-50 text-primary-800',
  HUMAN_RESOURCES: 'border-info-200 bg-info-50 text-info-700',
  WORKER: 'border-border bg-canvas text-muted',
}

type Dialog = { kind: 'new' } | { kind: 'reset' | 'link'; account: UserAccount } | null

/** Mensaje legible para los errores de /users. 409 = usuario o ficha ya usados, o se quedaría sin administradores. */
function problemText(e: unknown, fallback: string) {
  if (e instanceof ApiError && e.status !== 0 && e.message && !e.message.startsWith('Error ')) return e.message
  if (e instanceof ApiError && e.status === 409) return 'El usuario o la ficha ya están en otra cuenta.'
  return e instanceof Error ? e.message : fallback
}

const workerLabel = (w: Worker) => `${w.lastNames}, ${w.firstNames}${w.dni ? ` (DNI ${w.dni})` : ''}`

/** Cuentas de acceso: GET/POST /users, PATCH /users/{id}/password, /status y /worker. Solo Administrador. */
export function CuentasPage({ roleSwitch }: PageProps) {
  const toast = useToast()
  const [accounts, setAccounts] = useState<UserAccount[]>(USE_MOCKS ? ACCOUNTS : [])
  const [workers, setWorkers] = useState<Worker[]>(USE_MOCKS ? WORKERS : [])
  const [loading, setLoading] = useState(!USE_MOCKS)
  const [loadError, setLoadError] = useState('')
  const [query, setQuery] = useState('')
  const [role, setRole] = useState<'ALL' | UserRole>('ALL')
  const [dialog, setDialog] = useState<Dialog>(null)

  useEffect(() => {
    if (USE_MOCKS) return
    let active = true
    Promise.all([api.users(), api.workers()])
      .then(([u, w]) => { if (active) { setAccounts(u); setWorkers(w) } })
      .catch((e) => { if (active) setLoadError(problemText(e, 'No se pudieron cargar las cuentas.')) })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [])

  const workerOf = (id: string | null) => (id ? workers.find((w) => w.id === id) : undefined)
  const visible = accounts.filter((a) => {
    const w = workerOf(a.workerId)
    const text = `${a.username} ${w ? `${w.firstNames} ${w.lastNames} ${w.dni ?? ''}` : ''}`.toLowerCase()
    return (role === 'ALL' || a.role === role) && text.includes(query.toLowerCase())
  })
  const replace = (a: UserAccount) => setAccounts((list) => list.map((x) => (x.id === a.id ? a : x)))

  const toggle = async (a: UserAccount) => {
    try {
      replace(USE_MOCKS ? { ...a, active: !a.active } : await api.setUserActive(a.id, !a.active))
      toast(a.active ? 'Cuenta desactivada' : 'Cuenta activada', `${a.username} ${a.active ? 'ya no podrá ingresar' : 'puede volver a ingresar'}`)
    } catch (e) {
      toast('No se pudo cambiar el estado', problemText(e, 'Inténtalo otra vez.'))
    }
  }

  return (
    <Page
      crumb="Gestión / Cuentas de acceso"
      title="Cuentas de acceso"
      lead="Una cuenta por persona. El rol define qué gestiona; la ficha vinculada le da Mi cuenta."
      headExtra={<Button variant="primary" disabled={loading || !!loadError} onClick={() => setDialog({ kind: 'new' })}>Nueva cuenta</Button>}
      roleSwitch={roleSwitch}
      toolbar={
        <>
          <Input className="w-full sm:w-75" placeholder="Buscar usuario o nombre" value={query} onChange={(e) => setQuery(e.target.value)} aria-label="Buscar" />
          <Select className="w-full sm:w-45" value={role} onChange={(e) => setRole(e.target.value as 'ALL' | UserRole)} aria-label="Rol">
            <option value="ALL">Todos los roles</option>
            {Object.entries(ROLE_LABEL).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </Select>
          <span className="ml-auto text-help text-muted">{accounts.filter((a) => a.active).length} activas de {accounts.length}</span>
        </>
      }
      rail={
        <Card>
          <h2 className="text-section-title">Reglas de las cuentas</h2>
          <ul className="flex list-disc flex-col gap-2 pl-4 text-label font-normal text-muted">
            <li>Cada persona tiene una sola cuenta. Una ficha no puede estar en dos cuentas.</li>
            <li>El rol da los permisos: Administrador gestiona, RR.HH. solo consulta, Colaborador solo ve lo suyo.</li>
            <li>Si la cuenta tiene ficha vinculada, la persona ve sus horas y envía justificaciones, sea cual sea su rol.</li>
            <li>La contraseña temporal se entrega en persona. Pide cambiarla en el primer ingreso.</li>
            <li>Desactivar una cuenta impide el ingreso, pero conserva su historial.</li>
          </ul>
        </Card>
      }
    >
      {loadError && <Alert tone="error">{loadError}</Alert>}
      <Panel id="cuentas" title="Cuentas registradas" grow>
        <div className="w-full overflow-x-auto">
          <table className="w-full border-collapse">
          <thead>
            <tr>
              <th className={th}>Usuario</th><th className={th}>Persona vinculada</th><th className={th}>Rol</th>
              <th className={th}>Estado</th><th className={th}>Acciones</th>
            </tr>
          </thead>
          <tbody>
            {loading && <tr><td colSpan={5} className={`${td} text-muted`}>Cargando cuentas…</td></tr>}
            {visible.map((a) => (
              <tr key={a.id} className={a.active ? '' : 'text-subtle'}>
                <td className={`${td} font-mono text-table-number`}>{a.username}</td>
                <td className={td}>
                  {(() => {
                    const w = workerOf(a.workerId)
                    if (w) return <PersonCell person={w} />
                    return <span className="text-muted">{a.workerId ? 'Ficha vinculada (no encontrada)' : 'Sin ficha: no tiene Mi cuenta'}</span>
                  })()}
                </td>
                <td className={td}><Badge className={ROLE_BADGE[a.role]}>{ROLE_LABEL[a.role]}</Badge></td>
                <td className={td}>
                  <Badge className={a.active ? 'border-success-200 bg-success-50 text-success-700' : 'border-border bg-canvas text-muted'}>
                    {a.active ? 'Activa' : 'Desactivada'}
                  </Badge>
                </td>
                <td className={td}>
                  <span className="flex gap-0.5">
                    <Button size="sm" variant="ghost" aria-label={`Restablecer contraseña de ${a.username}`} onClick={() => setDialog({ kind: 'reset', account: a })}>Contraseña</Button>
                    {a.role !== 'WORKER' && <Button size="sm" variant="ghost" aria-label={`Ficha vinculada de ${a.username}`} onClick={() => setDialog({ kind: 'link', account: a })}>{a.workerId ? 'Ficha' : 'Vincular'}</Button>}
                    <Button size="sm" variant={a.active ? 'danger' : 'ghost'} onClick={() => void toggle(a)}>{a.active ? 'Desactivar' : 'Activar'}</Button>
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
        </div>
      </Panel>

      {dialog?.kind === 'new' && (
        <NewAccountDialog
          taken={accounts}
          workers={workers}
          onClose={() => setDialog(null)}
          onCreate={async (body) => {
            const a = USE_MOCKS ? { id: `U-${Date.now()}`, active: true, createdAt: new Date().toISOString(), ...body } : await api.createUser(body)
            setAccounts((list) => [...list, a])
            setDialog(null)
            toast('Cuenta creada', `Entrega a ${a.username} su contraseña temporal en persona`)
          }}
        />
      )}
      {dialog?.kind === 'reset' && (
        <ResetPasswordDialog
          account={dialog.account}
          onClose={() => setDialog(null)}
          onReset={async (password) => {
            if (!USE_MOCKS) replace(await api.resetPassword(dialog.account.id, password))
            setDialog(null)
            toast('Contraseña restablecida', `${dialog.account.username} debe usar la nueva contraseña`)
          }}
        />
      )}
      {dialog?.kind === 'link' && (
        <LinkWorkerDialog
          account={dialog.account}
          taken={accounts}
          workers={workers}
          onClose={() => setDialog(null)}
          onLink={async (workerId) => {
            replace(USE_MOCKS ? { ...dialog.account, workerId } : await api.linkWorker(dialog.account.id, workerId))
            setDialog(null)
            toast(workerId ? 'Ficha vinculada' : 'Ficha desvinculada', workerId ? 'La cuenta ya tiene Mi cuenta' : 'La cuenta ya no tiene Mi cuenta')
          }}
        />
      )}
    </Page>
  )
}

function freeWorkers(workers: Worker[], taken: UserAccount[], keep?: string | null) {
  const used = new Set(taken.map((a) => a.workerId).filter((id) => id && id !== keep))
  return workers.filter((w) => w.active && !used.has(w.id))
}

/** Ejecuta la acción del diálogo y muestra el error del backend sin cerrarlo. */
function useSubmit() {
  const [busy, setBusy] = useState(false)
  const [failure, setFailure] = useState('')
  const run = async (action: () => Promise<void>, fallback: string) => {
    setBusy(true)
    setFailure('')
    try {
      await action()
    } catch (e) {
      setFailure(problemText(e, fallback))
      setBusy(false)
    }
  }
  return { busy, failure, run }
}

function PasswordField({ value, onChange, error }: { value: string; onChange: (v: string) => void; error: string }) {
  return (
    <Field label="Contraseña temporal" required error={error} help="Al menos 12 caracteres, con letras y algún dígito o símbolo.">
      <span className="flex gap-2">
        <Input className="font-mono" value={value} onChange={(e) => onChange(e.target.value)} autoComplete="new-password" />
        <Button onClick={() => onChange(temporaryPassword())}>Generar</Button>
      </span>
    </Field>
  )
}

type NewAccount = { username: string; password: string; role: UserRole; workerId: string | null }

function NewAccountDialog({ taken, workers: all, onClose, onCreate }: { taken: UserAccount[]; workers: Worker[]; onClose: () => void; onCreate: (a: NewAccount) => Promise<void> }) {
  const { busy, failure, run } = useSubmit()
  const [username, setUsername] = useState('')
  const [role, setRole] = useState<UserRole>('WORKER')
  const [workerId, setWorkerId] = useState('')
  const [password, setPassword] = useState(temporaryPassword)
  const [tried, setTried] = useState(false)
  const workers = freeWorkers(all, taken)
  const errors = {
    username: !/^[a-z0-9][a-z0-9._-]{2,63}$/.test(username)
      ? 'De 3 a 64 caracteres: minúsculas, números, punto, guion o guion bajo.'
      : taken.some((a) => a.username === username) ? 'Ese usuario ya existe.' : '',
    workerId: role === 'WORKER' && !workerId ? 'Un colaborador necesita su ficha vinculada.' : '',
    password: passwordProblem(password),
  }
  const create = () => {
    setTried(true)
    if (Object.values(errors).some(Boolean)) return
    void run(() => onCreate({ username, password, role, workerId: workerId || null }), 'No se pudo crear la cuenta.')
  }
  return (
    <Modal
      open
      title="Nueva cuenta"
      subtitle="La persona ingresará con este usuario y la contraseña temporal."
      onClose={onClose}
      footer={<><Button onClick={onClose}>Cancelar</Button><Button variant="primary" disabled={busy} onClick={create}>{busy ? 'Creando…' : 'Crear cuenta'}</Button></>}
    >
      <Field label="Usuario" required error={tried ? errors.username : ''} help="Por ejemplo, inicial del nombre y apellido: jsalazar.">
        <Input className="font-mono" value={username} onChange={(e) => setUsername(e.target.value.toLowerCase())} autoCapitalize="none" spellCheck={false} />
      </Field>
      <Field label="Rol" required help="Define qué puede gestionar. No afecta a Mi cuenta.">
        <Select value={role} onChange={(e) => setRole(e.target.value as UserRole)}>
          <option value="WORKER">Colaborador: solo Mi cuenta</option>
          <option value="HUMAN_RESOURCES">RR.HH.: consulta y Mi cuenta</option>
          <option value="ADMINISTRATOR">Administrador: gestión completa y Mi cuenta</option>
        </Select>
      </Field>
      <Field
        label="Ficha vinculada"
        required={role === 'WORKER'}
        error={tried ? errors.workerId : ''}
        help={role === 'WORKER' ? 'Solo se listan fichas activas sin cuenta.' : 'Vincúlala para que esta persona vea sus horas y envíe justificaciones.'}
      >
        <Select value={workerId} onChange={(e) => setWorkerId(e.target.value)}>
          <option value="">{role === 'WORKER' ? 'Elige una ficha' : 'Sin ficha (solo gestión)'}</option>
          {workers.map((w) => <option key={w.id} value={w.id}>{workerLabel(w)}</option>)}
        </Select>
      </Field>
      <PasswordField value={password} onChange={setPassword} error={tried ? errors.password : ''} />
      {workers.length === 0 && <Alert tone="warning">Todas las fichas activas ya tienen cuenta. Registra primero al colaborador.</Alert>}
      {failure && <Alert tone="error">{failure}</Alert>}
    </Modal>
  )
}

function ResetPasswordDialog({ account, onClose, onReset }: { account: UserAccount; onClose: () => void; onReset: (password: string) => Promise<void> }) {
  const { busy, failure, run } = useSubmit()
  const [password, setPassword] = useState(temporaryPassword)
  const [tried, setTried] = useState(false)
  const error = passwordProblem(password)
  return (
    <Modal
      open
      title="Restablecer contraseña"
      subtitle={`Cuenta ${account.username}`}
      onClose={onClose}
      footer={<><Button onClick={onClose}>Cancelar</Button><Button variant="primary" disabled={busy} onClick={() => { setTried(true); if (!error) void run(() => onReset(password), 'No se pudo restablecer la contraseña.') }}>{busy ? 'Guardando…' : 'Restablecer contraseña'}</Button></>}
    >
      <PasswordField value={password} onChange={setPassword} error={tried ? error : ''} />
      <Alert tone="info">La contraseña anterior deja de funcionar al instante. Entrégale la nueva en persona.</Alert>
      {failure && <Alert tone="error">{failure}</Alert>}
    </Modal>
  )
}

function LinkWorkerDialog({ account, taken, workers: all, onClose, onLink }: { account: UserAccount; taken: UserAccount[]; workers: Worker[]; onClose: () => void; onLink: (id: string | null) => Promise<void> }) {
  const { busy, failure, run } = useSubmit()
  const [workerId, setWorkerId] = useState(account.workerId ?? '')
  const workers = freeWorkers(all, taken, account.workerId)
  return (
    <Modal
      open
      title={account.workerId ? 'Cambiar ficha vinculada' : 'Vincular ficha'}
      subtitle={`Cuenta ${account.username}, ${ROLE_LABEL[account.role]}`}
      onClose={onClose}
      footer={<><Button onClick={onClose}>Cancelar</Button><Button variant="primary" disabled={busy} onClick={() => void run(() => onLink(workerId || null), 'No se pudo guardar la ficha.')}>{busy ? 'Guardando…' : 'Guardar'}</Button></>}
    >
      <Field label="Ficha" help="Con ficha, la cuenta ve sus horas y envía justificaciones. Sus permisos de gestión no cambian.">
        <Select value={workerId} onChange={(e) => setWorkerId(e.target.value)}>
          <option value="">Sin ficha (solo gestión)</option>
          {workers.map((w) => <option key={w.id} value={w.id}>{workerLabel(w)}</option>)}
        </Select>
      </Field>
      {failure && <Alert tone="error">{failure}</Alert>}
    </Modal>
  )
}
