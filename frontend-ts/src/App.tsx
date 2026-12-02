import { useEffect, useState } from 'react'
import { AuthProvider } from './auth/AuthProvider'
import { USE_MOCKS, useAuth } from './auth/auth-context'
import { Sidebar } from './app/Sidebar'
import type { PageProps } from './app/types'
import { CintaPatterns } from './components/ui/CintaJornada'
import { ToastProvider } from './components/ui/Toast'
import { AsistenciaPage } from './features/asistencia/AsistenciaPage'
import { ColaboradoresPage } from './features/colaboradores/ColaboradoresPage'
import { ChangePasswordDialog } from './features/cuentas/ChangePasswordDialog'
import { CuentasPage } from './features/cuentas/CuentasPage'
import { JustificacionesPage } from './features/justificaciones/JustificacionesPage'
import { LoginPage } from './features/login/LoginPage'
import { MisHorasPage } from './features/mi-cuenta/MisHorasPage'
import { MisJustificacionesPage } from './features/mi-cuenta/MisJustificacionesPage'
import { PoliticasPage } from './features/politicas/PoliticasPage'
import { ReportePage } from './features/reporte/ReportePage'
import { api } from './lib/api'
import { roleOf, ROLES, type Role, type ViewId } from './lib/roles'
import { JUSTIFICATIONS, WORKERS } from './mocks/data'
import type { Session, Worker } from './types/api'

const workerById = (id: string) => WORKERS.find((w) => w.id === id)

const VIEWS: Record<ViewId, (p: PageProps) => React.JSX.Element> = {
  asistencia: AsistenciaPage,
  colaboradores: ColaboradoresPage,
  justificaciones: JustificacionesPage,
  politicas: PoliticasPage,
  reporte: ReportePage,
  'mis-horas': MisHorasPage,
  'mis-justificaciones': MisJustificacionesPage,
  cuentas: CuentasPage,
}

export default function App() {
  return (
    <AuthProvider>
      <ToastProvider>
        <CintaPatterns />
        <Gate />
      </ToastProvider>
    </AuthProvider>
  )
}

/** Sin sesión, la pantalla de login; con sesión, la app según el rol y la ficha que devuelve /session. */
function Gate() {
  const { session } = useAuth()
  return session ? <Shell key={session.id} session={session} /> : <LoginPage />
}

function Shell({ session }: { session: Session }) {
  const { signOut } = useAuth()
  const home = roleOf(session.role)
  const [ownAccount, setOwnAccount] = useState(false)
  const [view, setView] = useState<ViewId>(ROLES[home].nav[0].id)
  const [changing, setChanging] = useState(false)
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false)
  const role: Role = ownAccount ? 'colab' : home
  const personId = session.workerId ?? ''
  const me = useMyProfile(session)
  const pending = USE_MOCKS ? JUSTIFICATIONS.filter((j) => j.status === 'PENDING' || j.status === 'LATE').length : 0

  // Un colaborador sin ficha no tiene nada que ver: el backend no debería permitirlo (WORKER exige ficha).
  if (home === 'colab' && !session.workerId) {
    return <NoProfile onSignOut={() => signOut()} />
  }

  const View = VIEWS[view]
  const currentTitle = ROLES[role].nav.find((n) => n.id === view)?.label ?? 'Asistencia'
  return (
    <div className="grid min-h-screen grid-cols-1 md:h-screen md:grid-cols-[240px_minmax(0,1fr)] md:overflow-hidden">
      <Sidebar
        role={role}
        view={view}
        session={session}
        me={me}
        ownAccount={ownAccount}
        pendingJustifications={pending}
        mobileOpen={mobileMenuOpen}
        onCloseMobile={() => setMobileMenuOpen(false)}
        onNavigate={setView}
        onMyAccount={() => {
          setOwnAccount(true)
          setView('mis-horas')
        }}
        onBack={() => {
          setOwnAccount(false)
          setView(ROLES[home].nav[0].id)
        }}
        onChangePassword={() => setChanging(true)}
        onSignOut={() => signOut()}
      />
      <div className="grid min-h-0 min-w-0 grid-rows-[auto_auto_auto_minmax(0,1fr)_auto] md:grid-rows-[auto_auto_minmax(0,1fr)_auto]">
        <div className="flex items-center justify-between gap-3 border-b border-white/10 bg-sidebar px-4 py-2.5 text-white md:hidden">
          <div className="flex items-center gap-2.5">
            <button
              type="button"
              onClick={() => setMobileMenuOpen(true)}
              aria-label="Abrir menú de navegación"
              aria-expanded={mobileMenuOpen}
              className="grid size-11 shrink-0 place-items-center rounded-control border border-white/15 bg-white/10 text-white hover:bg-white/15"
            >
              <svg className="size-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
                <path d="M4 7h16M4 12h16M4 17h16" />
              </svg>
            </button>
            <div className="min-w-0">
              <b className="block truncate text-sm leading-tight">Asistencia</b>
              <small className="block truncate text-help text-[#9FB3C9]">{currentTitle}</small>
            </div>
          </div>
          <span className="truncate text-help text-[#C9D6E4]">{session.username}</span>
        </div>
        <View key={`${role}-${view}`} role={role} personId={personId} />
        <footer className="flex flex-wrap items-center gap-x-4 gap-y-1.5 border-t border-border bg-surface px-4 py-2 text-help text-muted md:px-7">
          <Legend swatch="bg-primary-100" label="Horario" />
          <Legend swatch="bg-series-normal" label="Trabajado" />
          <Legend swatch="bg-series-extra" label="HE solicitada" />
          <Legend swatch="bg-series-extra-no" label="HE no solicitada" />
          <Legend swatch="bg-[repeating-linear-gradient(45deg,#d94f4f_0_2px,#fff_2px_4px)]" label="Perdido" />
          <Legend swatch="bg-[repeating-linear-gradient(45deg,#8467d8_0_2px,#fff_2px_4px)]" label="No laborado autorizado" />
          <span className="ml-auto font-semibold text-warning-800">{import.meta.env.VITE_USE_MOCKS === 'false' ? 'Conectado al backend' : 'Datos de prueba'}</span>
        </footer>
      </div>
      {changing && <ChangePasswordDialog onClose={() => setChanging(false)} />}
    </div>
  )
}

/** Ficha de la cuenta: GET /me en el backend (404 si no tiene ficha), datos de prueba en modo prototipo. */
function useMyProfile(session: Session): Worker | null {
  const [remote, setRemote] = useState<Worker | null>(null)
  useEffect(() => {
    if (USE_MOCKS || !session.workerId) return
    let active = true
    api.me()
      .then((w) => { if (active) setRemote(w) })
      .catch(() => { if (active) setRemote(null) })
    return () => { active = false }
  }, [session.workerId])
  if (!session.workerId) return null
  return USE_MOCKS ? workerById(session.workerId) ?? null : remote
}

function NoProfile({ onSignOut }: { onSignOut: () => void }) {
  return (
    <main className="grid h-screen place-items-center bg-canvas p-6">
      <div className="max-w-105 rounded-card border border-border bg-surface p-7 shadow-card">
        <h1 className="text-section-title">Tu cuenta no tiene una ficha vinculada</h1>
        <p className="mt-2 text-muted">Pide al Administrador que vincule tu cuenta con tu ficha de colaborador para ver tus horas.</p>
        <button type="button" onClick={onSignOut} className="mt-5 h-9.5 rounded-control bg-primary-700 px-4 font-semibold text-white">Cerrar sesión</button>
      </div>
    </main>
  )
}

function Legend({ swatch, label }: { swatch: string; label: string }) {
  return (
    <span className="inline-flex items-center gap-1.5">
      <i className={`inline-block h-2 w-3.5 rounded-xs ${swatch}`} />
      {label}
    </span>
  )
}
