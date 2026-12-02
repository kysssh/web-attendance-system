import type { ReactNode } from 'react'
import { Avatar } from '../components/ui/Display'
import { ROLE_LABEL, ROLES, type Role, type ViewId } from '../lib/roles'
import type { Session, Worker } from '../types/api'

const ICONS: Record<ViewId, ReactNode> = {
  asistencia: <><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></>,
  colaboradores: <><circle cx="9" cy="8" r="3.5" /><path d="M2.5 20c.8-3.6 3.4-5.5 6.5-5.5s5.7 1.9 6.5 5.5M16 4.5a3.5 3.5 0 0 1 0 7M18 14.8c2 .7 3.2 2.4 3.6 5.2" /></>,
  justificaciones: <><path d="M14 3H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z" /><path d="M14 3v6h6M9 14l2 2 4-4" /></>,
  politicas: <><rect x="3" y="5" width="18" height="16" rx="2" /><path d="M3 10h18M8 3v4M16 3v4" /></>,
  reporte: <path d="M4 20V10M10 20V4M16 20v-7M22 20H2" />,
  'mis-horas': <><circle cx="12" cy="12" r="9" /><path d="M12 7v5h4" /></>,
  'mis-justificaciones': <><path d="M12 16V4M7 9l5-5 5 5" /><path d="M4 16v3a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-3" /></>,
  cuentas: <><rect x="4" y="10" width="16" height="11" rx="2" /><path d="M8 10V7a4 4 0 0 1 8 0v3M12 15v2" /></>,
}

interface Props {
  role: Role
  view: ViewId
  session: Session
  /** Ficha vinculada a la cuenta; null si la cuenta solo gestiona. */
  me: Worker | null
  ownAccount: boolean
  pendingJustifications: number
  mobileOpen?: boolean
  onCloseMobile?: () => void
  onNavigate: (v: ViewId) => void
  onMyAccount: () => void
  onBack: () => void
  onChangePassword: () => void
  onSignOut: () => void
}

const SECONDARY = 'min-h-[44px] md:min-h-[34px] rounded-control border border-white/15 bg-white/10 px-2.5 text-label text-white hover:bg-white/15'

export function Sidebar({
  role,
  view,
  session,
  me,
  ownAccount,
  pendingJustifications,
  mobileOpen = false,
  onCloseMobile,
  onNavigate,
  onMyAccount,
  onBack,
  onChangePassword,
  onSignOut,
}: Props) {
  const info = ROLES[role]
  const closeAndRun = (fn: () => void) => () => {
    onCloseMobile?.()
    fn()
  }

  return (
    <>
      {mobileOpen && (
        <div
          className="fixed inset-0 z-30 bg-[rgb(23_32_51/0.45)] md:hidden"
          aria-hidden="true"
          onClick={onCloseMobile}
        />
      )}
      <aside
        className={`${mobileOpen ? 'fixed inset-y-0 left-0 z-40 flex w-[260px] max-w-[85vw] shadow-pop' : 'hidden'} min-h-0 flex-col gap-0.5 overflow-y-auto bg-sidebar px-3.5 py-5 text-[#DCE6F1] md:static md:flex md:w-auto md:max-w-none md:shadow-none`}
      >
        <div className="flex items-center justify-between gap-2.5 px-2 pt-0.5 pb-5">
          <div className="flex items-center gap-2.5">
            <svg width="34" height="34" viewBox="0 0 34 34" aria-hidden="true">
              <rect width="34" height="34" rx="9" fill="#fff" />
              <rect x="7" y="15" width="20" height="5" rx="2" fill="#C8D7E6" />
              <rect x="11" y="14" width="10" height="7" rx="2" fill="#294C72" />
              <rect x="21.5" y="14" width="4" height="7" rx="1.5" fill="#0f9d7a" />
            </svg>
            <div>
              <b className="block text-[15px] leading-[18px] text-white">Asistencia</b>
              <small className="text-help text-[#9FB3C9]">{info.space}</small>
            </div>
          </div>
          {mobileOpen && (
            <button
              type="button"
              onClick={onCloseMobile}
              aria-label="Cerrar menú"
              className="grid size-[44px] place-items-center rounded-control text-[#C9D6E4] hover:bg-white/10 hover:text-white md:hidden"
            >
              ✕
            </button>
          )}
        </div>
        <p className="px-2.5 pt-3.5 pb-1.5 text-help text-[#8FA4BB]">{info.section}</p>
        {info.nav.map((n) => {
          const active = view === n.id
          return (
            <button
              key={n.id}
              type="button"
              onClick={closeAndRun(() => onNavigate(n.id))}
              aria-current={active ? 'page' : undefined}
              className={`flex min-h-[44px] w-full items-center gap-2.5 rounded-control px-2.5 text-left text-[13.5px] md:min-h-[38px] ${active ? 'bg-white font-semibold text-primary-800' : 'font-medium text-[#C9D6E4] hover:bg-white/5 hover:text-white'}`}
            >
              <svg className="size-[18px] shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                {ICONS[n.id]}
              </svg>
              {n.label}
              {n.id === 'justificaciones' && pendingJustifications > 0 && (
                <span className="ml-auto grid h-5 min-w-[22px] place-items-center rounded-full bg-[#E7B64A] px-1.5 text-[11px] font-bold text-[#3B2A05]" aria-label={`${pendingJustifications} por revisar`}>
                  {pendingJustifications}
                </span>
              )}
            </button>
          )
        })}
        <div className="mt-auto flex flex-col gap-2.5 border-t border-white/10 px-1.5 pt-3.5">
          <div className="flex items-center gap-2.5">
            {me ? (
              <Avatar person={me} dark />
            ) : (
              <span className="grid size-9 shrink-0 place-items-center rounded-full bg-white/15 text-label text-white">{session.username.slice(0, 2).toUpperCase()}</span>
            )}
            <div className="min-w-0">
              <b className="block truncate text-[13px] leading-[17px] text-white">{me ? `${me.firstNames} ${me.lastNames.split(' ')[0]}` : session.username}</b>
              <span className="block truncate text-help text-[#9FB3C9]">
                {ownAccount ? 'Mi cuenta' : ROLE_LABEL[session.role]} · <span className="font-mono">{session.username}</span>
              </span>
            </div>
          </div>
          {role !== 'colab' && me && (
            <button type="button" onClick={closeAndRun(onMyAccount)} className={SECONDARY}>Ir a Mi cuenta</button>
          )}
          {ownAccount && (
            <button type="button" onClick={closeAndRun(onBack)} className={SECONDARY}>Volver a Gestión</button>
          )}
          <div className="flex gap-2">
            <button type="button" onClick={closeAndRun(onChangePassword)} className="min-h-[44px] flex-1 rounded-control text-help text-[#C9D6E4] hover:bg-white/5 hover:text-white md:min-h-[34px]">Contraseña</button>
            <button type="button" onClick={closeAndRun(onSignOut)} className="min-h-[44px] flex-1 rounded-control text-help font-semibold text-[#F3B8BC] hover:bg-white/5 md:min-h-[34px]">Cerrar sesión</button>
          </div>
        </div>
      </aside>
    </>
  )
}
