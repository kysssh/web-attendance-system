import type { ReactNode } from 'react'
import { Avatar } from '../components/ui/Display'
import { ROLES, type Role, type ViewId } from '../lib/roles'
import type { Worker } from '../types/api'

const ICONS: Record<ViewId, ReactNode> = {
  asistencia: <><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></>,
  colaboradores: <><circle cx="9" cy="8" r="3.5" /><path d="M2.5 20c.8-3.6 3.4-5.5 6.5-5.5s5.7 1.9 6.5 5.5M16 4.5a3.5 3.5 0 0 1 0 7M18 14.8c2 .7 3.2 2.4 3.6 5.2" /></>,
  justificaciones: <><path d="M14 3H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z" /><path d="M14 3v6h6M9 14l2 2 4-4" /></>,
  politicas: <><rect x="3" y="5" width="18" height="16" rx="2" /><path d="M3 10h18M8 3v4M16 3v4" /></>,
  reporte: <path d="M4 20V10M10 20V4M16 20v-7M22 20H2" />,
  'mis-horas': <><circle cx="12" cy="12" r="9" /><path d="M12 7v5h4" /></>,
  'mis-justificaciones': <><path d="M12 16V4M7 9l5-5 5 5" /><path d="M4 16v3a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-3" /></>,
}

interface Props {
  role: Role
  view: ViewId
  me: Worker
  ownAccount: boolean
  pendingJustifications: number
  onNavigate: (v: ViewId) => void
  onMyAccount: () => void
  onBack: () => void
}

export function Sidebar({ role, view, me, ownAccount, pendingJustifications, onNavigate, onMyAccount, onBack }: Props) {
  const info = ROLES[role]
  return (
    <aside className="flex min-h-0 flex-col gap-0.5 bg-sidebar px-3.5 py-5 text-[#DCE6F1]">
      <div className="flex items-center gap-2.5 px-2 pt-0.5 pb-5">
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
      <p className="px-2.5 pt-3.5 pb-1.5 text-help text-[#8FA4BB]">{info.section}</p>
      {info.nav.map((n) => {
        const active = view === n.id
        return (
          <button
            key={n.id}
            type="button"
            onClick={() => onNavigate(n.id)}
            aria-current={active ? 'page' : undefined}
            className={`flex h-[38px] w-full items-center gap-2.5 rounded-control px-2.5 text-left text-[13.5px] ${active ? 'bg-white font-semibold text-primary-800' : 'font-medium text-[#C9D6E4] hover:bg-white/5 hover:text-white'}`}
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
          <Avatar person={me} dark />
          <div>
            <b className="block text-[13px] leading-[17px] text-white">
              {me.firstNames} {me.lastNames.split(' ')[0]}
            </b>
            <span className="text-help text-[#9FB3C9]">{ownAccount ? 'Mi cuenta' : info.label}</span>
          </div>
        </div>
        {role !== 'colab' ? (
          <button type="button" onClick={onMyAccount} className="h-[30px] rounded-control border border-white/15 bg-white/10 text-label text-white hover:bg-white/15">
            Ir a Mi cuenta
          </button>
        ) : ownAccount ? (
          <button type="button" onClick={onBack} className="h-[30px] rounded-control border border-white/15 bg-white/10 text-label text-white hover:bg-white/15">
            Volver a Gestión
          </button>
        ) : (
          <p className="text-help text-[#9FB3C9]">Tu cuenta personal: consulta tus horas y envía justificaciones.</p>
        )}
      </div>
    </aside>
  )
}
