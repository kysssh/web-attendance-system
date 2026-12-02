import type { ReactNode } from 'react'
import { WORKER_TYPES } from '../../lib/domain'
import { fullName, initials } from '../../lib/format'
import type { WorkerType } from '../../types/api'
import { WorkerTypeBadge } from './Badge'

export function Avatar({ person, dark = false }: { person: { firstNames: string; lastNames: string }; dark?: boolean }) {
  return (
    <span className={`grid size-[38px] shrink-0 place-items-center rounded-full text-[13px] font-bold ${dark ? 'bg-[#DCE6F1] text-primary-800' : 'bg-primary-100 text-primary-700'}`}>
      {initials(person)}
    </span>
  )
}

interface Person {
  id?: string
  workerId?: string
  firstNames: string
  lastNames: string
  type?: WorkerType
  workerType?: WorkerType
}

/** Nombre + identificador (y tipo compacto opcional) en una celda de tabla. */
export function PersonCell({ person, withType = false }: { person: Person; withType?: boolean }) {
  const type = person.type ?? person.workerType
  return (
    <div>
      <b className="font-semibold">{fullName(person)}</b>
      <small className="flex items-center gap-1.5 font-mono text-help text-subtle">
        {person.id ?? person.workerId}
        {withType && type && <WorkerTypeBadge type={type} short />}
      </small>
    </div>
  )
}

/** Bloque "a quién corresponde": se usa en diálogos y paneles de detalle. */
export function WhoCard({ person, extra }: { person: Person; extra?: ReactNode }) {
  const type = person.type ?? person.workerType
  return (
    <div className="flex items-center gap-3 rounded-control border border-border bg-canvas px-3 py-2.5">
      <Avatar person={person} />
      <div>
        <b>{fullName(person)}</b>
        <div className="text-help text-muted">
          {person.id ?? person.workerId}
          {type && `, ${WORKER_TYPES[type].name}`}
          {extra}
        </div>
      </div>
    </div>
  )
}

export function Kpi({ label, value, note, color }: { label: string; value: ReactNode; note: ReactNode; color?: string }) {
  return (
    <div className="rounded-card border border-border bg-surface px-4 py-3.5">
      <small className="block text-[12.5px] font-medium text-muted">
        {color && <span className={`mr-1.5 inline-block size-2 rounded-[2px] ${color}`} />}
        {label}
      </small>
      <b className="mt-0.5 block text-[24px] leading-8 font-bold tracking-tight">{value}</b>
      <span className="text-help text-subtle">{note}</span>
    </div>
  )
}

export function KpiRow({ children }: { children: ReactNode }) {
  return <div className="grid shrink-0 grid-cols-1 gap-3.5 sm:grid-cols-2 xl:grid-cols-4">{children}</div>
}

export function Card({ children }: { children: ReactNode }) {
  return <div className="flex flex-col gap-3.5 rounded-card border border-border bg-surface p-[18px] shadow-card">{children}</div>
}

export function Stat({ label, value, tone }: { label: string; value: ReactNode; tone?: 'ok' | 'error' | 'warning' | 'unworked' }) {
  const tones = {
    ok: 'bg-success-50 border-success-200 [&_b]:text-success-700',
    error: 'bg-error-50 border-error-200 [&_b]:text-error-700',
    warning: 'bg-warning-50 border-warning-200 [&_b]:text-warning-800',
    unworked: 'bg-[#F1EDFB] border-[#D7CDF5] [&_b]:text-[#5B43B0]',
  }
  return (
    <div className={`rounded-control border border-border px-[11px] py-[9px] ${tone ? tones[tone] : ''}`}>
      <small className="block text-help text-muted">{label}</small>
      <b className="text-[16px] leading-[22px]">{value}</b>
    </div>
  )
}

export function EmptyState({ title, text }: { title: string; text: string }) {
  return (
    <div className="flex flex-col items-center gap-1.5 px-6 py-12 text-center text-muted">
      <h3 className="text-[14px] font-semibold text-ink">{title}</h3>
      <p>{text}</p>
    </div>
  )
}

export function History({ items }: { items: string[] }) {
  return (
    <ul className="flex flex-col gap-1.5 text-[12.5px] text-muted">
      {items.map((x) => (
        <li key={x} className="relative pl-3.5 before:absolute before:top-2 before:left-0.5 before:size-1.5 before:rounded-full before:bg-primary-500">
          {x}
        </li>
      ))}
    </ul>
  )
}

