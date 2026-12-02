import type { ReactNode } from 'react'
import { DAY_STATE, JUSTIFICATION_STATE, WORKER_TYPES, type DayState } from '../../lib/domain'
import type { JustificationStatus, WorkerType } from '../../types/api'

export function Badge({ className, children, title }: { className: string; children: ReactNode; title?: string }) {
  return (
    <span title={title} className={`inline-flex h-6 items-center gap-1.5 whitespace-nowrap rounded-full border px-2.5 text-help font-semibold ${className}`}>
      {children}
    </span>
  )
}

/** Tipo de colaborador: forma + sigla + nombre, para no depender solo del color. */
export function WorkerTypeBadge({ type, short = false }: { type: WorkerType; short?: boolean }) {
  const t = WORKER_TYPES[type]
  return (
    <Badge className={t.badge} title={t.name}>
      {t.symbol} <span className="font-mono text-[11px]">{t.code}</span>
      {!short && t.name}
    </Badge>
  )
}

export function DayStateBadge({ state }: { state: DayState }) {
  return <Badge className={DAY_STATE[state].badge}>{DAY_STATE[state].label}</Badge>
}

export function JustificationBadge({ status }: { status: JustificationStatus }) {
  return <Badge className={JUSTIFICATION_STATE[status].badge}>{JUSTIFICATION_STATE[status].label}</Badge>
}

const TAG_TONES = {
  late: 'bg-error-50 text-error-700 border-error-200',
  tolerance: 'bg-[#F1F3F6] text-[#3D4A5C] border-border',
  early: 'bg-[#F1EDFB] text-[#5B43B0] border-[#D7CDF5]',
  fixed: 'bg-doc-bg text-doc-text border-[#DCCDEB]',
  overtime: 'bg-success-50 text-success-700 border-success-200',
  overtimeNo: 'bg-warning-50 text-warning-800 border-warning-200',
  justified: 'bg-info-50 text-info-700 border-info-200',
} as const
export type TagTone = keyof typeof TAG_TONES

export function Tag({ tone, children }: { tone: TagTone; children: ReactNode }) {
  return (
    <span className={`my-0.5 mr-1 inline-flex h-[22px] items-center whitespace-nowrap rounded-chip border px-1.5 text-[11.5px] font-semibold ${TAG_TONES[tone]}`}>
      {children}
    </span>
  )
}

export function ReadOnlyPill() {
  return <Badge className="self-start border-info-200 bg-info-50 text-info-700">Solo consulta</Badge>
}
