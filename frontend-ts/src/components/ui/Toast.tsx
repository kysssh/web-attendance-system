import { useCallback, useRef, useState, type ReactNode } from 'react'
import { ToastContext } from './toast-context'

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toast, setToast] = useState<{ title: string; detail?: string } | null>(null)
  const timer = useRef<number | undefined>(undefined)
  const show = useCallback((title: string, detail?: string) => {
    setToast({ title, detail })
    window.clearTimeout(timer.current)
    timer.current = window.setTimeout(() => setToast(null), 3500)
  }, [])
  return (
    <ToastContext.Provider value={show}>
      {children}
      <div aria-live="polite" className="pointer-events-none fixed right-4 bottom-4 z-30 sm:right-6 sm:bottom-12">
        {toast && (
          <div className="w-[min(360px,calc(100vw-2rem))] rounded-control border border-l-4 border-success-200 border-l-success-700 bg-surface px-3.5 py-2.5 shadow-pop">
            <b className="block">{toast.title}</b>
            {toast.detail && <span className="text-help text-muted">{toast.detail}</span>}
          </div>
        )}
      </div>
    </ToastContext.Provider>
  )
}
