import { useState } from 'react'
import { Sidebar } from './app/Sidebar'
import type { PageProps } from './app/types'
import { CintaPatterns } from './components/ui/CintaJornada'
import { ToastProvider } from './components/ui/Toast'
import { AsistenciaPage } from './features/asistencia/AsistenciaPage'
import { ColaboradoresPage } from './features/colaboradores/ColaboradoresPage'
import { JustificacionesPage } from './features/justificaciones/JustificacionesPage'
import { MisHorasPage } from './features/mi-cuenta/MisHorasPage'
import { MisJustificacionesPage } from './features/mi-cuenta/MisJustificacionesPage'
import { PoliticasPage } from './features/politicas/PoliticasPage'
import { ReportePage } from './features/reporte/ReportePage'
import { ROLES, type Role, type ViewId } from './lib/roles'
import { JUSTIFICATIONS, workerById } from './mocks/data'

const VIEWS: Record<ViewId, (p: PageProps) => React.JSX.Element> = {
  asistencia: AsistenciaPage,
  colaboradores: ColaboradoresPage,
  justificaciones: JustificacionesPage,
  politicas: PoliticasPage,
  reporte: ReportePage,
  'mis-horas': MisHorasPage,
  'mis-justificaciones': MisJustificacionesPage,
}

/**
 * Mientras no exista el inicio de sesión, el selector "Ver como" simula el perfil.
 * Con la API real, el rol sale de GET /api/v1/session.
 */
export default function App() {
  const [role, setRole] = useState<Role>('admin')
  const [ownOf, setOwnOf] = useState<Role | null>(null)
  const [view, setView] = useState<ViewId>('asistencia')

  const switchRole = (r: Role) => {
    setRole(r)
    setOwnOf(null)
    setView(ROLES[r].nav[0].id)
  }
  const personId = ROLES[ownOf ?? role].personId
  const pending = JUSTIFICATIONS.filter((j) => j.status === 'PENDING' || j.status === 'LATE').length

  const roleSwitch = (
    <label className="flex items-center gap-2 text-label font-normal text-muted">
      Ver como
      <select
        value={role}
        onChange={(e) => switchRole(e.target.value as Role)}
        className="h-9 rounded-control border border-border bg-surface px-2.5 font-semibold text-primary-800"
      >
        <option value="admin">Administrador</option>
        <option value="rrhh">RR.HH.</option>
        <option value="colab">Colaborador (Mi cuenta)</option>
      </select>
    </label>
  )

  const View = VIEWS[view]
  return (
    <ToastProvider>
      <CintaPatterns />
      <div className="grid h-screen grid-cols-[240px_minmax(0,1fr)] overflow-hidden">
        <Sidebar
          role={role}
          view={view}
          me={workerById(personId)}
          ownAccount={!!ownOf}
          pendingJustifications={pending}
          onNavigate={setView}
          onMyAccount={() => {
            setOwnOf(role)
            setRole('colab')
            setView('mis-horas')
          }}
          onBack={() => switchRole(ownOf ?? 'admin')}
        />
        <div className="grid min-h-0 min-w-0 grid-rows-[auto_auto_minmax(0,1fr)_34px]">
          <View key={`${role}-${view}-${personId}`} role={role} personId={personId} roleSwitch={roleSwitch} />
          <footer className="flex items-center gap-[18px] overflow-hidden border-t border-border bg-surface px-7 text-help whitespace-nowrap text-muted">
            <Legend swatch="bg-primary-100" label="Horario" />
            <Legend swatch="bg-series-normal" label="Trabajado" />
            <Legend swatch="bg-series-extra" label="HE solicitada" />
            <Legend swatch="bg-series-extra-no" label="HE no solicitada" />
            <Legend swatch="bg-[repeating-linear-gradient(45deg,#d94f4f_0_2px,#fff_2px_4px)]" label="Perdido" />
            <Legend swatch="bg-[repeating-linear-gradient(45deg,#8467d8_0_2px,#fff_2px_4px)]" label="No laborado autorizado" />
            <span className="ml-auto font-semibold text-warning-800">Datos de prueba: aún no conectado al backend</span>
          </footer>
        </div>
      </div>
    </ToastProvider>
  )
}

function Legend({ swatch, label }: { swatch: string; label: string }) {
  return (
    <span className="inline-flex items-center gap-1.5">
      <i className={`inline-block h-2 w-3.5 rounded-[2px] ${swatch}`} />
      {label}
    </span>
  )
}
