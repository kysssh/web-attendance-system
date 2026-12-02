import { useEffect, useState, type FormEvent } from 'react'
import { useAuth, USE_MOCKS } from '../../auth/auth-context'
import { Button } from '../../components/ui/Button'
import { Alert, Field, Input } from '../../components/ui/Field'
import { DEMO_LOGINS, DEMO_PASSWORD } from '../../mocks/accounts'

export function LoginPage() {
  const { signIn, notice } = useAuth()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [show, setShow] = useState(false)
  const [busy, setBusy] = useState(false)
  const [slow, setSlow] = useState(false)
  const [error, setError] = useState('')

  const submit = async (user: string, pass: string) => {
    setError('')
    setBusy(true)
    setSlow(false)
    // Render Free se apaga sin uso: si tarda, avisamos que el servidor se está activando.
    const slowTimer = setTimeout(() => setSlow(true), 5000)
    try {
      await signIn(user.trim().toLowerCase(), pass)
    } catch (e) {
      setError((e as Error).message)
      setPassword('')
      setBusy(false)
    } finally {
      clearTimeout(slowTimer)
      setSlow(false)
    }
  }
  const onSubmit = (e: FormEvent) => {
    e.preventDefault()
    void submit(username, password)
  }

  return (
    <main className="grid h-screen overflow-auto bg-canvas md:grid-cols-[minmax(0,46fr)_minmax(0,54fr)] md:overflow-hidden">
      <TodayPanel />
      <section className="flex items-center justify-center px-6 py-10">
        <div className="w-full max-w-95">
          <Logo className="mb-8 md:hidden" />
          <h1 className="text-page-title tracking-tight">Iniciar sesión</h1>
          <p className="mt-1 mb-6 text-muted">Usa la cuenta que te entregó el Administrador.</p>

          <form onSubmit={onSubmit} className="flex flex-col gap-4" noValidate>
            {(error || notice) && <Alert tone={error ? 'error' : 'info'}>{error || notice}</Alert>}
            {busy && slow && <Alert tone="info">El servidor se está activando. La primera conexión del día puede tardar hasta un minuto.</Alert>}
            <Field label="Usuario">
              <Input
                name="username"
                autoComplete="username"
                autoCapitalize="none"
                spellCheck={false}
                required
                autoFocus
                disabled={busy}
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                className="h-11 text-[15px]"
              />
            </Field>
            <Field label="Contraseña">
              <span className="relative block">
                <Input
                  name="password"
                  type={show ? 'text' : 'password'}
                  autoComplete="current-password"
                  required
                  disabled={busy}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  className="h-11 pr-21.5 text-[15px]"
                />
                <button
                  type="button"
                  onClick={() => setShow(!show)}
                  aria-pressed={show}
                  className="absolute top-1/2 right-1.5 h-8 -translate-y-1/2 rounded-chip px-2.5 text-label text-primary-700 hover:bg-primary-50"
                >
                  {show ? 'Ocultar' : 'Mostrar'}
                </button>
              </span>
            </Field>
            <Button type="submit" variant="primary" disabled={busy || !username || !password} className="h-11 w-full text-[15px]">
              {busy ? 'Ingresando…' : 'Ingresar'}
            </Button>
            <p className="text-help text-muted">¿Olvidaste tu contraseña? Pide al Administrador que la restablezca.</p>
          </form>

          {USE_MOCKS && (
            <div className="mt-8 border-t border-border pt-5">
              <p className="text-label">Cuentas de prueba</p>
              <p className="mb-3 text-help text-muted">
                Modo prototipo, sin backend. Contraseña de todas: <code className="font-mono text-ink">{DEMO_PASSWORD}</code>
              </p>
              <div className="grid grid-cols-2 gap-2">
                {DEMO_LOGINS.map((d) => (
                  <button
                    key={d.username}
                    type="button"
                    disabled={busy}
                    onClick={() => {
                      setUsername(d.username)
                      setPassword(DEMO_PASSWORD)
                      void submit(d.username, DEMO_PASSWORD)
                    }}
                    className="rounded-control border border-border bg-surface px-3 py-2 text-left hover:border-primary-300 hover:bg-primary-50"
                  >
                    <b className="block text-label">{d.label}</b>
                    <span className="block font-mono text-help text-muted">{d.username}</span>
                    <span className="block text-help text-subtle">{d.note}</span>
                  </button>
                ))}
              </div>
            </div>
          )}
        </div>
      </section>
    </main>
  )
}

function Logo({ className = '', dark = false }: { className?: string; dark?: boolean }) {
  return (
    <div className={`flex items-center gap-2.5 ${className}`}>
      <svg width="34" height="34" viewBox="0 0 34 34" aria-hidden="true">
        <rect width="34" height="34" rx="9" fill={dark ? '#fff' : '#182F49'} />
        <rect x="7" y="15" width="20" height="5" rx="2" fill={dark ? '#C8D7E6' : '#54789C'} />
        <rect x="11" y="14" width="10" height="7" rx="2" fill={dark ? '#294C72' : '#fff'} />
        <rect x="21.5" y="14" width="4" height="7" rx="1.5" fill="#0f9d7a" />
      </svg>
      <div>
        <b className={`block text-[15px] leading-4.5 ${dark ? 'text-white' : 'text-ink'}`}>Asistencia</b>
        <small className={`text-help ${dark ? 'text-[#9FB3C9]' : 'text-muted'}`}>Control de asistencia</small>
      </div>
    </div>
  )
}

const FROM = 6.5 * 60
const TO = 20.5 * 60
const START = 8 * 60
const END = 17 * 60

/** Reloj y cinta del día: la misma escala que la cinta de jornada de la app. */
function TodayPanel() {
  const [now, setNow] = useState(() => new Date())
  useEffect(() => {
    const id = setInterval(() => setNow(new Date()), 15_000)
    return () => clearInterval(id)
  }, [])
  const minutes = now.getHours() * 60 + now.getMinutes()
  const W = 520
  const x = (m: number) => ((Math.min(Math.max(m, FROM), TO) - FROM) / (TO - FROM)) * W
  const worked = Math.min(Math.max(minutes, START), END)
  const time = now.toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit', hour12: false })
  const date = now.toLocaleDateString('es-PE', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })
  const phase = minutes < START ? 'Aún no empieza la jornada' : minutes < END ? 'Jornada en curso' : 'Jornada terminada'

  return (
    <section className="hidden flex-col justify-between bg-sidebar px-12 py-10 text-[#DCE6F1] md:flex">
      <Logo dark />
      <div>
        <p className="font-mono text-[88px] leading-none font-medium tracking-tight text-white tabular-nums">{time}</p>
        <p className="mt-3 text-[17px] first-letter:uppercase">{date}</p>
        <svg viewBox={`0 0 ${W} 56`} className="mt-10 w-full max-w-130 overflow-visible" role="img" aria-label={`${phase}. Horario de referencia de 8:00 a 17:00.`}>
          <rect x={0} y={14} width={W} height={10} rx={5} fill="#ffffff14" />
          <rect x={x(START)} y={14} width={x(END) - x(START)} height={10} rx={5} fill="#ffffff2e" />
          {worked > START && <rect x={x(START)} y={14} width={x(worked) - x(START)} height={10} rx={5} fill="#2F6FB3" />}
          {[START, 12 * 60, END].map((m) => (
            <text key={m} x={x(m)} y={46} textAnchor="middle" className="fill-[#8FA4BB] font-mono text-xs">
              {`${Math.floor(m / 60)}:${String(m % 60).padStart(2, '0')}`}
            </text>
          ))}
          <line x1={x(minutes)} x2={x(minutes)} y1={4} y2={34} stroke="#fff" strokeWidth={2} />
          <circle cx={x(minutes)} cy={4} r={3.5} fill="#fff" />
        </svg>
        <p className="mt-4 text-label font-normal text-[#9FB3C9]">{phase}. Cada jornada se registra con su entrada, salida y horas extras.</p>
      </div>
      <p className="text-help text-[#8FA4BB]">{USE_MOCKS ? 'Prototipo con datos de prueba. Aún no conectado al backend.' : 'Acceso solo para personal registrado.'}</p>
    </section>
  )
}
