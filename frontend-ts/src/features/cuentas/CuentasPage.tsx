import { useState } from 'react'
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
import { passwordProblem, temporaryPassword } from '../../lib/password'
import { ROLE_LABEL } from '../../lib/roles'
import { td, th } from '../../lib/table'
import { ACCOUNTS } from '../../mocks/accounts'
import { WORKERS, workerById } from '../../mocks/data'
import type { UserAccount, UserRole } from '../../types/api'

const ROLE_BADGE: Record<UserRole, string> = {
  ADMINISTRATOR: 'border-primary-200 bg-primary-50 text-primary-800',
  HUMAN_RESOURCES: 'border-info-200 bg-info-50 text-info-700',
  WORKER: 'border-border bg-canvas text-muted',
}

type Dialog = { kind: 'new' } | { kind: 'reset' | 'link'; account: UserAccount } | null

/** Cuentas de acceso: GET/POST /users, PATCH /users/{id}/password y /status. Solo Administrador. */
export function CuentasPage({ roleSwitch }: PageProps) {
  const toast = useToast()
  const [accounts, setAccounts] = useState(USE_MOCKS ? ACCOUNTS : [])
  const [query, setQuery] = useState('')
  const [role, setRole] = useState<'ALL' | UserRole>('ALL')
  const [dialog, setDialog] = useState<Dialog>(null)

  const visible = accounts.filter((a) => {
    const w = a.workerId ? workerById(a.workerId) : null
    const text = `${a.username} ${w ? `${w.firstNames} ${w.lastNames} ${w.id}` : ''}`.toLowerCase()
    return (role === 'ALL' || a.role === role) && text.includes(query.toLowerCase())
  })
  const update = (id: string, patch: Partial<UserAccount>) => setAccounts((list) => list.map((a) => (a.id === id ? { ...a, ...patch } : a)))
  const toggle = (a: UserAccount) => {
    update(a.id, { active: !a.active })
    toast(a.active ? 'Cuenta desactivada' : 'Cuenta activada', `${a.username} ${a.active ? 'ya no podrá ingresar' : 'puede volver a ingresar'}`)
  }

  return (
    <Page
      crumb="Gestión / Cuentas de acceso"
      title="Cuentas de acceso"
      lead="Una cuenta por persona. El rol define qué gestiona; la ficha vinculada le da Mi cuenta."
      headExtra={<Button variant="primary" disabled={!USE_MOCKS} onClick={() => setDialog({ kind: 'new' })}>Nueva cuenta</Button>}
      roleSwitch={roleSwitch}
      toolbar={
        <>
          <Input className="w-full sm:w-[300px]" placeholder="Buscar usuario o nombre" value={query} onChange={(e) => setQuery(e.target.value)} aria-label="Buscar" />
          <Select className="w-full sm:w-[180px]" value={role} onChange={(e) => setRole(e.target.value as 'ALL' | UserRole)} aria-label="Rol">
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
      {!USE_MOCKS && <Alert tone="info">Endpoint pendiente en Sprint 2: la gestión de cuentas (/api/v1/users) aún no está disponible en el backend.</Alert>}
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
            {visible.map((a) => (
              <tr key={a.id} className={a.active ? '' : 'text-subtle'}>
                <td className={`${td} font-mono text-table-number`}>{a.username}</td>
                <td className={td}>
                  {a.workerId ? <PersonCell person={workerById(a.workerId)} /> : <span className="text-muted">Sin ficha: no tiene Mi cuenta</span>}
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
                    <Button size="sm" variant={a.active ? 'danger' : 'ghost'} onClick={() => toggle(a)}>{a.active ? 'Desactivar' : 'Activar'}</Button>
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
          onClose={() => setDialog(null)}
          onCreate={(a) => {
            setAccounts((list) => [...list, a])
            setDialog(null)
            toast('Cuenta creada', `Entrega a ${a.username} su contraseña temporal en persona`)
          }}
        />
      )}
      {dialog?.kind === 'reset' && (
        <ResetPasswordDialog account={dialog.account} onClose={() => setDialog(null)} onDone={() => { setDialog(null); toast('Contraseña restablecida', `${dialog.account.username} debe usar la nueva contraseña`) }} />
      )}
      {dialog?.kind === 'link' && (
        <LinkWorkerDialog
          account={dialog.account}
          taken={accounts}
          onClose={() => setDialog(null)}
          onLink={(workerId) => {
            update(dialog.account.id, { workerId })
            setDialog(null)
            toast(workerId ? 'Ficha vinculada' : 'Ficha desvinculada', workerId ? 'La cuenta ya tiene Mi cuenta' : 'La cuenta ya no tiene Mi cuenta')
          }}
        />
      )}
    </Page>
  )
}

function freeWorkers(taken: UserAccount[], keep?: string | null) {
  const used = new Set(taken.map((a) => a.workerId).filter((id) => id && id !== keep))
  return WORKERS.filter((w) => w.active && !used.has(w.id))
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

function NewAccountDialog({ taken, onClose, onCreate }: { taken: UserAccount[]; onClose: () => void; onCreate: (a: UserAccount) => void }) {
  const [username, setUsername] = useState('')
  const [role, setRole] = useState<UserRole>('WORKER')
  const [workerId, setWorkerId] = useState('')
  const [password, setPassword] = useState(temporaryPassword)
  const [tried, setTried] = useState(false)
  const workers = freeWorkers(taken)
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
    onCreate({ id: `U-${Date.now()}`, username, role, active: true, workerId: workerId || null, createdAt: new Date().toISOString() })
  }
  return (
    <Modal
      open
      title="Nueva cuenta"
      subtitle="La persona ingresará con este usuario y la contraseña temporal."
      onClose={onClose}
      footer={<><Button onClick={onClose}>Cancelar</Button><Button variant="primary" onClick={create}>Crear cuenta</Button></>}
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
          {workers.map((w) => <option key={w.id} value={w.id}>{w.lastNames}, {w.firstNames} ({w.id})</option>)}
        </Select>
      </Field>
      <PasswordField value={password} onChange={setPassword} error={tried ? errors.password : ''} />
      {workers.length === 0 && <Alert tone="warning">Todas las fichas activas ya tienen cuenta. Registra primero al colaborador.</Alert>}
    </Modal>
  )
}

function ResetPasswordDialog({ account, onClose, onDone }: { account: UserAccount; onClose: () => void; onDone: () => void }) {
  const [password, setPassword] = useState(temporaryPassword)
  const [tried, setTried] = useState(false)
  const error = passwordProblem(password)
  return (
    <Modal
      open
      title="Restablecer contraseña"
      subtitle={`Cuenta ${account.username}`}
      onClose={onClose}
      footer={<><Button onClick={onClose}>Cancelar</Button><Button variant="primary" onClick={() => { setTried(true); if (!error) onDone() }}>Restablecer contraseña</Button></>}
    >
      <PasswordField value={password} onChange={setPassword} error={tried ? error : ''} />
      <Alert tone="info">La contraseña anterior deja de funcionar al instante. Entrégale la nueva en persona.</Alert>
    </Modal>
  )
}

function LinkWorkerDialog({ account, taken, onClose, onLink }: { account: UserAccount; taken: UserAccount[]; onClose: () => void; onLink: (id: string | null) => void }) {
  const [workerId, setWorkerId] = useState(account.workerId ?? '')
  const workers = freeWorkers(taken, account.workerId)
  return (
    <Modal
      open
      title={account.workerId ? 'Cambiar ficha vinculada' : 'Vincular ficha'}
      subtitle={`Cuenta ${account.username}, ${ROLE_LABEL[account.role]}`}
      onClose={onClose}
      footer={<><Button onClick={onClose}>Cancelar</Button><Button variant="primary" onClick={() => onLink(workerId || null)}>Guardar</Button></>}
    >
      <Field label="Ficha" help="Con ficha, la cuenta ve sus horas y envía justificaciones. Sus permisos de gestión no cambian.">
        <Select value={workerId} onChange={(e) => setWorkerId(e.target.value)}>
          <option value="">Sin ficha (solo gestión)</option>
          {workers.map((w) => <option key={w.id} value={w.id}>{w.lastNames}, {w.firstNames} ({w.id})</option>)}
        </Select>
      </Field>
      <Alert tone="warning">Requiere el endpoint propuesto PATCH /users/&#123;id&#125;/worker en el backend.</Alert>
    </Modal>
  )
}
