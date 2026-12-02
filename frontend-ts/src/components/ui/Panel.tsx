import { createContext, useContext, useEffect, useState, type ReactNode } from 'react'

/** Paneles tipo Tableau (skill frontend-interactivo-canvas): colapsar, maximizar y Esc para restaurar. */

const MaxContext = createContext<{ maxId: string | null; setMaxId: (id: string | null) => void }>({
  maxId: null,
  setMaxId: () => {},
})

function readCollapsed(): Record<string, boolean> {
  try {
    return JSON.parse(localStorage.getItem('panels-collapsed') ?? '{}')
  } catch {
    return {}
  }
}

export function PanelGroup({ children }: { children: ReactNode }) {
  const [maxId, setMaxId] = useState<string | null>(null)
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && setMaxId(null)
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [])
  return (
    <MaxContext.Provider value={{ maxId, setMaxId }}>
      <div className={`flex min-h-0 min-w-0 flex-1 flex-col gap-4 overflow-auto ${maxId ? 'has-max' : ''}`}>{children}</div>
    </MaxContext.Provider>
  )
}

interface PanelProps {
  id: string
  title: string
  children: ReactNode
  grow?: boolean
  actions?: ReactNode
}

export function Panel({ id, title, children, grow = false, actions }: PanelProps) {
  const { maxId, setMaxId } = useContext(MaxContext)
  const [collapsed, setCollapsed] = useState(() => readCollapsed()[id] ?? false)
  const isMax = maxId === id
  if (maxId && !isMax) return null

  const toggle = () => {
    const next = !collapsed
    setCollapsed(next)
    try {
      localStorage.setItem('panels-collapsed', JSON.stringify({ ...readCollapsed(), [id]: next }))
    } catch {
      /* el navegador puede bloquear el almacenamiento */
    }
  }

  return (
    <section
      className={`flex min-w-0 shrink-0 flex-col rounded-card border border-border bg-surface shadow-card ${grow || isMax ? 'min-h-[320px] flex-1' : ''}`}
    >
      <header className={`flex items-center gap-2.5 py-3 pr-3.5 pl-4 ${collapsed && !isMax ? '' : 'border-b border-border'}`}>
        <h3 className="flex-1 text-[14px] font-semibold">{title}</h3>
        {actions}
        <button type="button" onClick={toggle} aria-expanded={!collapsed} aria-label={`Colapsar o expandir ${title}`} title={collapsed ? 'Expandir' : 'Colapsar'} className="grid size-[30px] place-items-center rounded-chip text-muted hover:bg-canvas hover:text-ink">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2"><path d="M5 12h14" /></svg>
        </button>
        <button type="button" onClick={() => setMaxId(isMax ? null : id)} aria-label={`${isMax ? 'Restaurar' : 'Maximizar'} ${title}`} title={isMax ? 'Restaurar (Esc)' : 'Maximizar'} className="grid size-[30px] place-items-center rounded-chip text-muted hover:bg-canvas hover:text-ink">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M15 3h6v6M9 21H3v-6M21 3l-7 7M3 21l7-7" /></svg>
        </button>
      </header>
      {(!collapsed || isMax) && <div className="min-h-0 flex-1 overflow-auto">{children}</div>}
    </section>
  )
}

/** Envuelve bloques que no son paneles (KPIs, avisos) para ocultarlos cuando un panel está maximizado. */
export function HideWhenMax({ children }: { children: ReactNode }) {
  const { maxId } = useContext(MaxContext)
  return maxId ? null : <>{children}</>
}
