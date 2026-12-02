import { useEffect, useState } from 'react'
import { Page } from '../../app/Page'
import type { PageProps } from '../../app/types'
import { USE_MOCKS } from '../../auth/auth-context'
import { DayStateBadge, ReadOnlyPill } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { CintaJornada } from '../../components/ui/CintaJornada'
import { PersonCell } from '../../components/ui/Display'
import { Alert, Input } from '../../components/ui/Field'
import { Panel } from '../../components/ui/Panel'
import { RowTags } from '../../components/ui/RowTags'
import { api } from '../../lib/api'
import { canEdit } from '../../lib/roles'
import { rowClick, td, tdWrap, th } from '../../lib/table'
import { attendanceOn, justificationFor, TODAY } from '../../mocks/data'
import type { AttendanceStatus, DailyAttendanceRow } from '../../types/api'
import { CorrectMarkDialog, MarkDialog } from './AttendanceDialogs'
import { JornadaDetail } from './JornadaDetail'

type Filter = 'ALL' | AttendanceStatus
const rowKey = (r: DailyAttendanceRow) => r.attendanceId ?? `${r.date}-${r.workerId}`

export function AsistenciaPage({ role, roleSwitch }: PageProps) {
  const [rows, setRows] = useState<DailyAttendanceRow[]>(() => (USE_MOCKS ? attendanceOn(TODAY) : []))
  const [loading, setLoading] = useState(!USE_MOCKS)
  const [error, setError] = useState('')
  const [filter, setFilter] = useState<Filter>('ALL')
  const [query, setQuery] = useState('')
  const [selected, setSelected] = useState<string | null>(null)
  const [dialog, setDialog] = useState<{ kind: 'entrada' | 'salida' | 'corregir'; key: string } | null>(null)

  useEffect(() => {
    if (USE_MOCKS) return
    let active = true
    api.workers()
      .then((workers) => api.attendanceList(new Map(workers.map((w) => [w.id, w]))))
      .then((list) => {
        if (!active) return
        setRows(list)
      })
      .catch((e) => {
        if (!active) return
        setError(e instanceof Error ? e.message : 'No se pudo cargar la asistencia.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [])

  const edit = canEdit(role)
  const count = (s: AttendanceStatus) => rows.filter((r) => r.status === s).length
  const visible = rows.filter(
    (r) => (filter === 'ALL' || r.status === filter) && `${r.workerId} ${r.lastNames} ${r.firstNames}`.toLowerCase().includes(query.toLowerCase()),
  )
  const selectedRow = rows.find((r) => rowKey(r) === selected)
  const dialogRow = rows.find((r) => rowKey(r) === dialog?.key)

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
          <div role="group" aria-label="Filtrar por estado" className="inline-flex flex-wrap gap-0.5 rounded-control border border-border bg-surface p-0.5">
            {filters.map(([key, label, n]) => (
              <button
                key={key}
                type="button"
                aria-pressed={filter === key}
                onClick={() => setFilter(key)}
                className={`min-h-[44px] rounded-chip px-3 text-label md:min-h-[32px] ${filter === key ? 'bg-primary-700 text-white' : 'text-muted'}`}
              >
                {label} {n}
              </button>
            ))}
          </div>
          <Input className="w-full sm:w-[280px]" placeholder="Buscar por nombre o identificador" value={query} onChange={(e) => setQuery(e.target.value)} />
          <span className="ml-auto text-help text-muted">
            {USE_MOCKS ? 'Martes 01/12/2026. Cada colaborador tiene su horario asignado.' : `${rows.length} marcaciones registradas en el servidor.`}
          </span>
        </>
      }
      rail={selectedRow ? <JornadaDetail row={selectedRow} onClose={() => setSelected(null)} /> : undefined}
      onCloseRail={() => setSelected(null)}
    >
      {error && <Alert tone="error">{error}</Alert>}
      <Panel id="asistencia-dia" title="Marcaciones del día" grow>
        {loading ? (
          <p className="p-6 text-muted">Cargando marcaciones…</p>
        ) : (
          <div className="w-full overflow-x-auto">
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
                {visible.map((r) => {
                  const key = rowKey(r)
                  const justification = USE_MOCKS ? justificationFor(r.workerId, r.date) : undefined
                  return (
                    <tr key={key} onClick={() => setSelected(key)} className={`${rowClick} ${selected === key ? 'bg-primary-50' : ''}`}>
                      <td className={td}><PersonCell person={r} withType /></td>
                      <td className={`${td} font-mono text-table-number text-muted`}>{r.formalStartTime}–{r.formalEndTime}</td>
                      <td className={`${td} font-mono text-table-number`}>{r.entryAt ?? '—'}</td>
                      <td className={`${td} font-mono text-table-number`}>{r.exitAt ?? '—'}</td>
                      <td className={td}><CintaJornada row={r} width={selectedRow ? 150 : 190} /></td>
                      <td className={td}><DayStateBadge state={r.status} /></td>
                      {edit && (
                        <td className={td} onClick={(e) => e.stopPropagation()}>
                          {r.status === 'NO_ENTRY' && <Button variant="primary" size="sm" onClick={() => setDialog({ kind: 'entrada', key })}>Registrar entrada</Button>}
                          {r.status === 'OPEN' && <Button size="sm" onClick={() => setDialog({ kind: 'salida', key })}>Registrar salida</Button>}
                          {r.status === 'CLOSED' && <Button variant="ghost" size="sm" onClick={() => setDialog({ kind: 'corregir', key })}>Corregir</Button>}
                        </td>
                      )}
                      {!selectedRow && <td className={`${tdWrap} min-w-[150px]`}><RowTags row={r} justification={justification} /></td>}
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
      </Panel>
      {dialogRow && dialog?.kind === 'corregir' && <CorrectMarkDialog row={dialogRow} onClose={() => setDialog(null)} />}
      {dialogRow && dialog && dialog.kind !== 'corregir' && (
        <MarkDialog
          row={dialogRow}
          kind={dialog.kind}
          onClose={() => setDialog(null)}
          onCheckedOut={(updated) => setRows((list) => list.map((item) => (item.attendanceId === updated.attendanceId ? updated : item)))}
        />
      )}
    </Page>
  )
}
