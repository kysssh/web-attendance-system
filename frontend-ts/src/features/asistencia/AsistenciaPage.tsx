import { useState } from 'react'
import { Page } from '../../app/Page'
import type { PageProps } from '../../app/types'
import { DayStateBadge, ReadOnlyPill } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { CintaJornada } from '../../components/ui/CintaJornada'
import { PersonCell } from '../../components/ui/Display'
import { Input } from '../../components/ui/Field'
import { Panel } from '../../components/ui/Panel'
import { RowTags } from '../../components/ui/RowTags'
import { canEdit } from '../../lib/roles'
import { rowClick, td, tdWrap, th } from '../../lib/table'
import { attendanceOn, justificationFor, TODAY } from '../../mocks/data'
import type { AttendanceStatus } from '../../types/api'
import { CorrectMarkDialog, MarkDialog } from './AttendanceDialogs'
import { JornadaDetail } from './JornadaDetail'

type Filter = 'ALL' | AttendanceStatus

export function AsistenciaPage({ role, roleSwitch }: PageProps) {
  const rows = attendanceOn(TODAY)
  const [filter, setFilter] = useState<Filter>('ALL')
  const [query, setQuery] = useState('')
  const [selected, setSelected] = useState<string | null>(null)
  const [dialog, setDialog] = useState<{ kind: 'entrada' | 'salida' | 'corregir'; workerId: string } | null>(null)
  const edit = canEdit(role)
  const count = (s: AttendanceStatus) => rows.filter((r) => r.status === s).length
  const visible = rows.filter(
    (r) => (filter === 'ALL' || r.status === filter) && `${r.workerId} ${r.lastNames} ${r.firstNames}`.toLowerCase().includes(query.toLowerCase()),
  )
  const selectedRow = rows.find((r) => r.workerId === selected)
  const dialogRow = rows.find((r) => r.workerId === dialog?.workerId)

  const filters: [Filter, string, number][] = [
    ['ALL', 'Todos', rows.length],
    ['NO_ENTRY', 'Sin entrada', count('NO_ENTRY')],
    ['OPEN', 'Salida pendiente', count('OPEN')],
    ['CLOSED', 'Cerradas', count('CLOSED')],
  ]

  return (
    <Page
      crumb="Gestión / Asistencia"
      title="Asistencia del día"
      lead={edit ? 'Registra entradas y salidas, y corrige marcaciones con motivo.' : 'Consulta de las marcaciones del día. RR.HH. no registra ni corrige.'}
      headExtra={!edit && <ReadOnlyPill />}
      roleSwitch={roleSwitch}
      toolbar={
        <>
          <div role="group" aria-label="Filtrar por estado" className="inline-flex gap-0.5 rounded-control border border-border bg-surface p-0.5">
            {filters.map(([key, label, n]) => (
              <button
                key={key}
                type="button"
                aria-pressed={filter === key}
                onClick={() => setFilter(key)}
                className={`h-8 rounded-chip px-3 text-label ${filter === key ? 'bg-primary-700 text-white' : 'text-muted'}`}
              >
                {label} {n}
              </button>
            ))}
          </div>
          <Input className="w-[280px]" placeholder="Buscar por nombre o identificador" value={query} onChange={(e) => setQuery(e.target.value)} />
          <span className="ml-auto text-help text-muted">Martes 01/12/2026. Cada colaborador tiene su horario asignado.</span>
        </>
      }
      rail={selectedRow ? <JornadaDetail row={selectedRow} onClose={() => setSelected(null)} /> : undefined}
    >
      <Panel id="asistencia-dia" title="Marcaciones del día" grow>
        <table className="w-full border-collapse">
          <thead>
            <tr>
              <th className={th}>Colaborador</th>
              <th className={th}>Horario</th>
              <th className={th}>Entrada</th>
              <th className={th}>Salida</th>
              <th className={th}>Jornada</th>
              <th className={th}>Estado</th>
              {edit && <th className={th}>Acción</th>}
              {!selectedRow && <th className={th}>Etiquetas</th>}
            </tr>
          </thead>
          <tbody>
            {visible.map((r) => (
              <tr key={r.workerId} onClick={() => setSelected(r.workerId)} className={`${rowClick} ${selected === r.workerId ? 'bg-primary-50' : ''}`}>
                <td className={td}><PersonCell person={r} withType /></td>
                <td className={`${td} font-mono text-table-number text-muted`}>{r.formalStartTime}–{r.formalEndTime}</td>
                <td className={`${td} font-mono text-table-number`}>{r.entryAt ?? '—'}</td>
                <td className={`${td} font-mono text-table-number`}>{r.exitAt ?? '—'}</td>
                <td className={td}><CintaJornada row={r} width={selectedRow ? 150 : 190} /></td>
                <td className={td}><DayStateBadge state={r.status} /></td>
                {edit && (
                  <td className={td} onClick={(e) => e.stopPropagation()}>
                    {r.status === 'NO_ENTRY' && <Button variant="primary" size="sm" onClick={() => setDialog({ kind: 'entrada', workerId: r.workerId })}>Registrar entrada</Button>}
                    {r.status === 'OPEN' && <Button size="sm" onClick={() => setDialog({ kind: 'salida', workerId: r.workerId })}>Registrar salida</Button>}
                    {r.status === 'CLOSED' && <Button variant="ghost" size="sm" onClick={() => setDialog({ kind: 'corregir', workerId: r.workerId })}>Corregir</Button>}
                  </td>
                )}
                {!selectedRow && <td className={`${tdWrap} min-w-[150px]`}><RowTags row={r} justification={justificationFor(r.workerId, r.date)} /></td>}
              </tr>
            ))}
          </tbody>
        </table>
      </Panel>
      {dialogRow && dialog?.kind === 'corregir' && <CorrectMarkDialog row={dialogRow} onClose={() => setDialog(null)} />}
      {dialogRow && dialog && dialog.kind !== 'corregir' && <MarkDialog row={dialogRow} kind={dialog.kind} onClose={() => setDialog(null)} />}
    </Page>
  )
}
