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
  children: ReactNode
}

/** Capas de la página: cabecera, barra de herramientas, zona central con paneles y panel de detalle. */
export function Page({ crumb, title, lead, headExtra, roleSwitch, toolbar, rail, children }: Props) {
  return (
    <>
      <header className="flex min-w-0 items-end justify-between gap-4 px-7 pt-[22px] pb-3.5">
        <div>
          <p className="text-help text-muted">{crumb}</p>
          <h1 className="text-page-title tracking-tight">{title}</h1>
          <p className="text-muted">{lead}</p>
        </div>
        <div className="flex items-center gap-3">
          {headExtra}
          {roleSwitch}
        </div>
      </header>
      {toolbar ? <div className="flex min-w-0 flex-wrap items-center gap-2.5 px-7 pb-3.5">{toolbar}</div> : <div />}
      <div className="flex min-h-0 min-w-0 gap-5 px-7 pb-[18px]">
        <PanelGroup>{children}</PanelGroup>
        {rail && <aside className="hidden min-h-0 w-[300px] shrink-0 overflow-auto lg:block">{rail}</aside>}
      </div>
    </>
  )
}
