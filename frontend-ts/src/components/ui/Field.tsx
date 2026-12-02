import type { InputHTMLAttributes, ReactNode, SelectHTMLAttributes, TextareaHTMLAttributes } from 'react'

export const inputClass =
  'h-[38px] rounded-control border border-border bg-surface px-3 read-only:bg-canvas read-only:text-muted'

const width = (c: string) => (/(^|\s)w-/.test(c) ? '' : 'w-full')

export function Field({ label, required, help, error, children }: { label: string; required?: boolean; help?: ReactNode; error?: string; children: ReactNode }) {
  return (
    <label className="block">
      <span className="mb-1.5 block text-label">
        {label} {required && <span className="text-error-700">*</span>}
      </span>
      {children}
      {error ? <span className="mt-1.5 block text-help font-semibold text-error-700">{error}</span> : help && <span className="mt-1.5 block text-help text-muted">{help}</span>}
    </label>
  )
}

export function Input({ className = '', ...rest }: InputHTMLAttributes<HTMLInputElement>) {
  return <input className={`${inputClass} ${width(className)} ${className}`} {...rest} />
}

export function Select({ className = '', ...rest }: SelectHTMLAttributes<HTMLSelectElement>) {
  return <select className={`${inputClass} ${width(className)} ${className}`} {...rest} />
}

export function TextArea({ className = '', ...rest }: TextareaHTMLAttributes<HTMLTextAreaElement>) {
  return <textarea className={`min-h-[84px] w-full resize-y rounded-control border border-border bg-surface px-3 py-2.5 ${className}`} {...rest} />
}

export function Check({ title, help, defaultChecked }: { title: string; help: string; defaultChecked?: boolean }) {
  return (
    <label className="flex cursor-pointer items-start gap-2.5 rounded-control border border-border px-3 py-2.5">
      <input type="checkbox" defaultChecked={defaultChecked} className="mt-1 size-4 accent-primary-700" />
      <span>
        <b>{title}</b>
        <small className="block text-help text-muted">{help}</small>
      </span>
    </label>
  )
}

const ALERT_TONES = {
  info: 'bg-info-50 border-info-200 text-info-700',
  warning: 'bg-warning-50 border-warning-200 text-warning-800',
  error: 'bg-error-50 border-error-200 text-error-700',
  success: 'bg-success-50 border-success-200 text-success-700',
}
export function Alert({ tone, children }: { tone: keyof typeof ALERT_TONES; children: ReactNode }) {
  return <div className={`rounded-control border px-3 py-2.5 text-label font-normal ${ALERT_TONES[tone]}`}>{children}</div>
}
