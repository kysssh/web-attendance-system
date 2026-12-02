import type { ReactNode } from 'react'
import { PanelGroup } from '../components/ui/Panel'

interface Props {
  crumb: string
  title: string
  lead: string
  headExtra?: ReactNode
  roleSwitch?: ReactNode
  toolbar?: ReactNode
  rail?: ReactNode
  onCloseRail?: () => void
  children: ReactNode
}

/** Capas de la página: cabecera, barra de herramientas, zona central con paneles y panel de detalle. */
export function Page({ crumb, title, lead, headExtra, roleSwitch, toolbar, rail, onCloseRail, children }: Props) {
  return (
    <>
      <header className="flex min-w-0 flex-wrap items-end justify-between gap-3 px-4 pt-4 pb-3 md:gap-4 md:px-7 md:pt-5.5 md:pb-3.5">
        <div className="min-w-0">
          <p className="text-help text-muted">{crumb}</p>
          <h1 className="text-page-title tracking-tight">{title}</h1>
          <p className="text-muted">{lead}</p>
        </div>
        <div className="flex flex-wrap items-center gap-3">
          {headExtra}
          {roleSwitch}
        </div>
      </header>
      {toolbar ? <div className="flex min-w-0 flex-wrap items-center gap-2.5 px-4 pb-3.5 md:px-7">{toolbar}</div> : <div />}
      <div className="flex min-h-0 min-w-0 flex-col gap-4 px-4 pb-4.5 md:px-7 lg:flex-row lg:gap-5">
        <PanelGroup>{children}</PanelGroup>
        {rail && <aside className="hidden min-h-0 w-75 shrink-0 overflow-auto lg:block">{rail}</aside>}
      </div>
      {/* En pantalla angosta, solo los paneles de detalle que se pueden cerrar se abren como hoja; los informativos se ocultan. */}
      {rail && onCloseRail && (
        <div
          className="fixed inset-0 z-30 flex items-end justify-center bg-[rgb(23_32_51/0.45)] p-0 sm:items-center sm:p-4 lg:hidden"
          role="dialog"
          aria-modal="true"
          aria-label={`Detalle de ${title}`}
          onMouseDown={onCloseRail}
        >
          <div
            className="max-h-[88dvh] w-full max-w-120 overflow-auto rounded-t-2xl bg-canvas p-3 shadow-pop sm:rounded-2xl sm:p-4"
            onMouseDown={(e) => e.stopPropagation()}
          >
            {(
              <div className="mb-2 flex justify-end sm:hidden">
                <button
                  type="button"
                  onClick={onCloseRail}
                  className="min-h-11 rounded-control border border-border bg-surface px-3.5 text-label text-ink"
                >
                  Cerrar detalle
                </button>
              </div>
            )}
            {rail}
          </div>
        </div>
      )}
    </>
  )
}
