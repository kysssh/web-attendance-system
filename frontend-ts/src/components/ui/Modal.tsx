import { useEffect, useRef, type ReactNode } from 'react'
import { IconButton } from './Button'

interface Props {
  open: boolean
  title: string
  subtitle?: string
  onClose: () => void
  footer: ReactNode
  children: ReactNode
}

/** Diálogo modal: Esc cierra, el foco entra al abrir y vuelve al elemento anterior al cerrar. */
export function Modal({ open, title, subtitle, onClose, footer, children }: Props) {
  const ref = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (!open) return
    const previous = document.activeElement as HTMLElement | null
    ref.current?.querySelector<HTMLElement>('input, select, textarea, button')?.focus()
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.stopPropagation()
        onClose()
      }
    }
    window.addEventListener('keydown', onKey, true)
    return () => {
      window.removeEventListener('keydown', onKey, true)
      previous?.focus()
    }
  }, [open, onClose])
  if (!open) return null
  return (
    <div className="fixed inset-0 z-20 grid place-items-center bg-[rgb(23_32_51/0.38)] p-4" onMouseDown={onClose}>
      <div
        ref={ref}
        role="dialog"
        aria-modal="true"
        aria-label={title}
        onMouseDown={(e) => e.stopPropagation()}
        className="flex max-h-[calc(100vh-40px)] w-[560px] max-w-full flex-col rounded-[14px] bg-surface shadow-pop"
      >
        <header className="flex items-start justify-between gap-3 border-b border-border px-4 py-4 sm:px-[22px] sm:py-[18px]">
          <div>
            <h2 className="text-section-title">{title}</h2>
            {subtitle && <p className="text-help text-muted">{subtitle}</p>}
          </div>
          <IconButton label="Cerrar" onClick={onClose}>
            ✕
          </IconButton>
        </header>
        <div className="flex flex-col gap-3.5 overflow-auto px-4 py-4 sm:px-[22px] sm:py-[18px]">{children}</div>
        <footer className="flex flex-wrap justify-end gap-2.5 border-t border-border px-4 py-3 sm:px-[22px]">{footer}</footer>
      </div>
    </div>
  )
}
