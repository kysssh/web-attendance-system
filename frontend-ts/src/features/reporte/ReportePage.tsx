import { useEffect, useState } from 'react'
import { Page } from '../../app/Page'
import type { PageProps } from '../../app/types'
import { USE_MOCKS } from '../../auth/auth-context'
import { DayStateBadge, ReadOnlyPill, WorkerTypeBadge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { CintaJornada } from '../../components/ui/CintaJornada'
import { Kpi, KpiRow, PersonCell } from '../../components/ui/Display'
import { Alert, Input, Select } from '../../components/ui/Field'
import { HideWhenMax, Panel } from '../../components/ui/Panel'
import { RowTags } from '../../components/ui/RowTags'
import { useToast } from '../../components/ui/toast-context'
import { api, mapAttendanceRow } from '../../lib/api'
import { WORKER_TYPES } from '../../lib/domain'
import { dateDMY, fullName, hours, workdays } from '../../lib/format'
import { canEdit } from '../../lib/roles'
import { td, tdNum, tdWrap, th, thNum } from '../../lib/table'
import { justificationFor, TODAY } from '../../mocks/data'
import type { DailyAttendanceRow, WorkerType } from '../../types/api'
import { aggregate, fromSummary, sum, type WorkerTotals } from './aggregate'
import { HoursChart } from './HoursChart'

const iso = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`

/** Períodos rápidos. Con backend se calculan desde hoy; con datos de prueba, desde la fecha fija de la maqueta. */
function makePresets(): Record<string, [string, string]> {
  if (USE_MOCKS) {
    return {
      Hoy: [TODAY, TODAY],
      'Esta semana': ['2026-11-30', TODAY],
      'Este mes': ['2026-12-01', TODAY],
      'Mes anterior': ['2026-11-01', '2026-11-30'],
      'Este trimestre': ['2026-10-01', TODAY],
      'Este año': ['2026-01-01', TODAY],
    }
  }
  const now = new Date()
  const today = iso(now)
  const monday = new Date(now)
  monday.setDate(now.getDate() - ((now.getDay() + 6) % 7))
  const y = now.getFullYear()
  const m = now.getMonth()
  return {
    Hoy: [today, today],
    'Esta semana': [iso(monday), today],
    'Este mes': [iso(new Date(y, m, 1)), today],
    'Mes anterior': [iso(new Date(y, m - 1, 1)), iso(new Date(y, m, 0))],
    'Este trimestre': [iso(new Date(y, m - (m % 3), 1)), today],
    'Este año': [iso(new Date(y, 0, 1)), today],
  }
}

const MAX_DAYS = 366
const daysBetween = (from: string, to: string) => Math.round((Date.parse(to) - Date.parse(from)) / 86_400_000) + 1

interface Loaded {
  key: string
  data: WorkerTotals[]
  detail: DailyAttendanceRow[]
  workdays: number
  pendingDay: number
  error: string
}

export function ReportePage({ role, roleSwitch }: PageProps) {
  const toast = useToast()
  const [presets] = useState(makePresets)
  const [preset, setPreset] = useState('Mes anterior')
  const [[from, to], setRange] = useState(presets['Mes anterior'])
  const [type, setType] = useState<'ALL' | WorkerType>('ALL')
  const [mode, setMode] = useState<'resumen' | 'detalle'>('resumen')
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [downloading, setDownloading] = useState(false)

  const singleDay = from === to
  const rangeError = !from || !to ? 'Elige las dos fechas.' : from > to ? 'La fecha inicial no puede ser posterior a la final.' : daysBetween(from, to) > MAX_DAYS ? `El rango máximo es de ${MAX_DAYS} días.` : ''
  const key = `${from}|${to}|${type}|${mode}`

  useEffect(() => {
    if (USE_MOCKS || rangeError) return
    let active = true
    const q = { from, to, ...(type === 'ALL' ? {} : { type }) }
    ;(async () => {
      try {
        const summary = await api.reportSummary(q)
        let detail: DailyAttendanceRow[] = []
        let pendingDay = 0
        if (mode === 'detalle' && singleDay) {
          // Un solo día: el reporte diario trae además cuántas jornadas siguen abiertas.
          const daily = await api.dailyReport(from)
          detail = daily.rows.map((r) => mapAttendanceRow(r)).filter((r) => type === 'ALL' || r.workerType === type)
          pendingDay = daily.pendingRows ?? 0
        } else if (mode === 'detalle') {
          detail = await api.reportDetail(q)
        }
        if (active) setLoaded({ key, data: summary.rows.map(fromSummary), detail, workdays: summary.workdays, pendingDay, error: '' })
      } catch (e) {
        if (active) setLoaded({ key, data: [], detail: [], workdays: 0, pendingDay: 0, error: e instanceof Error ? e.message : 'No se pudo cargar el reporte.' })
      }
    })()
    return () => { active = false }
  }, [key, from, to, type, mode, singleDay, rangeError])

  const mockData = USE_MOCKS ? aggregate(from, to, type) : []
  const current = !USE_MOCKS && loaded?.key === key ? loaded : null
  const loading = !USE_MOCKS && !rangeError && !current
  const data = USE_MOCKS ? mockData : current?.data ?? []
  const detail = USE_MOCKS ? mockData.flatMap((t) => t.rows) : current?.detail ?? []
  const totalDays = USE_MOCKS ? workdays(from, to).length : current?.workdays ?? 0
  const error = rangeError || current?.error || ''

  const choose = (p: string) => {
    setPreset(p)
    setRange(presets[p])
  }
  const run = async (action: () => Promise<string | void>, done: string) => {
    setDownloading(true)
    try {
      const name = await action()
      toast(done, name || `Del ${dateDMY(from)} al ${dateDMY(to)}`)
    } catch (e) {
      toast('No se pudo descargar', e instanceof Error ? e.message : 'Inténtalo otra vez.')
    } finally {
      setDownloading(false)
    }
  }
  const query = { from, to, ...(type === 'ALL' ? {} : { type }) }
  const downloadExcel = () => run(() => api.downloadReportXlsx(query, mode === 'resumen' ? 'summary' : 'detail'), 'Excel descargado')
  const downloadDayCsv = () => run(() => api.downloadDailyCsv(from), 'CSV del día descargado')
  const downloadMockCsv = () => run(async () => downloadCsv(mockData, from, to, mode), 'Reporte descargado')

  return (
    <Page
      crumb="Gestión / Reporte"
      title="Reporte de horas"
      lead="Consolidado por período, listo para Planilla. Las jornadas abiertas no suman a los totales."
      headExtra={
        <>
          {!canEdit(role) && <ReadOnlyPill />}
          {USE_MOCKS ? (
            <Button onClick={() => void downloadMockCsv()}>Descargar CSV</Button>
          ) : (
            <>
              <Button disabled={downloading || !!error || loading} onClick={() => void downloadExcel()}>{downloading ? 'Descargando…' : 'Descargar Excel'}</Button>
              {singleDay && (
                <Button
                  disabled={downloading || !!error}
                  title={type === 'ALL' ? undefined : 'El CSV diario incluye a todos los colaboradores; el filtro por tipo no se aplica.'}
                  onClick={() => void downloadDayCsv()}
                >
                  {type === 'ALL' ? 'CSV del día' : 'CSV del día (todos)'}
                </Button>
              )}
            </>
          )}
          <Button onClick={() => window.print()}>Imprimir</Button>
        </>
      }
      roleSwitch={roleSwitch}
      toolbar={
        <>
          <div role="group" aria-label="Período" className="inline-flex flex-wrap gap-0.5 rounded-control border border-border bg-surface p-0.5">
            {Object.keys(presets).map((p) => (
              <button key={p} type="button" aria-pressed={preset === p} onClick={() => choose(p)} className={`h-8 rounded-chip px-3 text-label ${preset === p ? 'bg-primary-700 text-white' : 'text-muted'}`}>
                {p}
              </button>
            ))}
          </div>
          <div className="flex w-full flex-wrap items-center gap-1.5 sm:w-auto">
            <Input type="date" aria-label="Desde" className="w-full font-mono sm:w-37.5" value={from} onChange={(e) => { setPreset(''); setRange([e.target.value, to]) }} />
            <span className="text-muted">a</span>
            <Input type="date" aria-label="Hasta" className="w-full font-mono sm:w-37.5" value={to} onChange={(e) => { setPreset(''); setRange([from, e.target.value]) }} />
          </div>
          <Select className="w-full sm:w-40" value={type} onChange={(e) => setType(e.target.value as 'ALL' | WorkerType)} aria-label="Tipo">
            <option value="ALL">Todos los tipos</option>
            {Object.entries(WORKER_TYPES).map(([k, t]) => <option key={k} value={k}>{t.name}</option>)}
          </Select>
          <Select className="w-full sm:w-57.5" value={mode} onChange={(e) => setMode(e.target.value as 'resumen' | 'detalle')} aria-label="Vista">
            <option value="resumen">Resumen por colaborador</option>
            <option value="detalle">Detalle por día</option>
          </Select>
        </>
      }
    >
      {error && <Alert tone="error">{error}</Alert>}
      {current && mode === 'detalle' && singleDay && current.pendingDay > 0 && (
        <Alert tone="info">{current.pendingDay === 1 ? '1 jornada de este día sigue abierta y no suma' : `${current.pendingDay} jornadas de este día siguen abiertas y no suman`} a los totales.</Alert>
      )}
      <HideWhenMax>
        <KpiRow>
          <Kpi label="Horas trabajadas" color="bg-series-normal" value={loading ? '…' : `${hours(sum(data, 'worked'))} h`} note={`${sum(data, 'closed')} jornadas cerradas en ${totalDays} días hábiles`} />
          <Kpi label="Horas normales" value={loading ? '…' : `${hours(sum(data, 'normal'))} h`} note="Dentro del horario asignado" />
          <Kpi label="Extra reconocida" color="bg-series-extra" value={loading ? '…' : `${hours(sum(data, 'overtime'))} h`} note={`${hours(sum(data, 'overtimeNo'))} h no solicitadas, no se reconocen`} />
          <Kpi
            label="Horas perdidas"
            color="bg-series-lost"
            value={loading ? '…' : `${hours(sum(data, 'lost'))} h`}
            note={`${sum(data, 'late')} tardanzas, ${sum(data, 'absent')} inasistencias${sum(data, 'justifiedAbsent') + sum(data, 'justifiedLate') ? ` (${sum(data, 'justifiedAbsent') + sum(data, 'justifiedLate')} justificadas)` : ''}`}
          />
        </KpiRow>
      </HideWhenMax>
      <Panel id="reporte-grafico" title="Distribución de horas por colaborador">
        {loading ? <p className="p-4 text-muted">Cargando reporte…</p> : <HoursChart data={data} />}
      </Panel>
      <Panel id="reporte-tabla" title={mode === 'resumen' ? 'Tabla de horas por colaborador' : 'Tabla de horas por día'} grow>
        <div className="w-full overflow-x-auto">
          {loading ? (
            <p className="p-4 text-muted">Cargando reporte…</p>
          ) : error ? (
            <p className="p-4 text-muted">Corrige el filtro para ver el reporte.</p>
          ) : (mode === 'resumen' ? data.length : detail.length) === 0 ? (
            <p className="p-4 text-muted">No hay jornadas registradas entre el {dateDMY(from)} y el {dateDMY(to)}.</p>
          ) : mode === 'resumen' ? (
            <SummaryTable data={data} />
          ) : (
            <DetailTable rows={detail} />
          )}
        </div>
      </Panel>
    </Page>
  )
}

function SummaryTable({ data }: { data: WorkerTotals[] }) {
  const cols = ['Jornadas', 'Trabajado', 'Normal', 'Extra reconocida', 'Extra no solicitada', 'Perdido', 'Tardanzas', 'Inasistencias']
  return (
    <table className="w-full border-collapse">
      <thead>
        <tr><th className={th}>Colaborador</th><th className={th}>Tipo</th>{cols.map((c) => <th key={c} className={thNum}>{c}</th>)}</tr>
      </thead>
      <tbody>
        {data.map((t) => (
          <tr key={t.worker.id}>
            <td className={td}><PersonCell person={t.worker} /></td>
            <td className={td}><WorkerTypeBadge type={t.worker.type} short /></td>
            <td className={tdNum}>{t.closed}{t.pending > 0 && <span className="text-muted"> +{t.pending}</span>}</td>
            <td className={tdNum}>{hours(t.worked)}</td>
            <td className={tdNum}>{hours(t.normal)}</td>
            <td className={tdNum}>{hours(t.overtime)}</td>
            <td className={tdNum}>{hours(t.overtimeNo)}</td>
            <td className={tdNum}>{hours(t.lost)}</td>
            <td className={tdNum}>{t.late}</td>
            <td className={tdNum}>{t.absent}</td>
          </tr>
        ))}
      </tbody>
      <tfoot className="sticky bottom-0 bg-[#F9FAFC] font-bold">
        <tr>
          <td className={td} colSpan={2}>Total del período</td>
          <td className={tdNum}>{sum(data, 'closed')}</td>
          <td className={tdNum}>{hours(sum(data, 'worked'))}</td>
          <td className={tdNum}>{hours(sum(data, 'normal'))}</td>
          <td className={tdNum}>{hours(sum(data, 'overtime'))}</td>
          <td className={tdNum}>{hours(sum(data, 'overtimeNo'))}</td>
          <td className={tdNum}>{hours(sum(data, 'lost'))}</td>
          <td className={tdNum}>{sum(data, 'late')}</td>
          <td className={tdNum}>{sum(data, 'absent')}</td>
        </tr>
      </tfoot>
    </table>
  )
}

function DetailTable({ rows: list }: { rows: DailyAttendanceRow[] }) {
  const rows = [...list].sort((a, b) => b.date.localeCompare(a.date) || a.workerId.localeCompare(b.workerId))
  return (
    <table className="w-full border-collapse">
      <thead>
        <tr>
          <th className={th}>Fecha</th><th className={th}>Colaborador</th><th className={th}>Jornada</th><th className={th}>Estado</th>
          <th className={thNum}>Trabajado</th><th className={thNum}>Normal</th><th className={thNum}>Extra reconocida</th><th className={thNum}>Perdido</th><th className={th}>Etiquetas</th>
        </tr>
      </thead>
      <tbody>
        {rows.map((r) => {
          const c = r.status === 'CLOSED' || r.absent ? r.calculations : null
          return (
            <tr key={`${r.date}-${r.workerId}`} className={c ? '' : 'text-subtle'}>
              <td className={`${td} font-mono text-table-number`}>{dateDMY(r.date)}</td>
              <td className={td}><PersonCell person={r} /></td>
              <td className={td}><CintaJornada row={r} width={170} /></td>
              <td className={td}><DayStateBadge state={r.absent ? 'ABSENT' : r.status} /></td>
              <td className={tdNum}>{c ? hours(c.workedSeconds) : '—'}</td>
              <td className={tdNum}>{c ? hours(c.normalSeconds) : '—'}</td>
              <td className={tdNum}>{c ? hours(c.recognizedOvertimeSeconds) : '—'}</td>
              <td className={tdNum}>{c ? hours(c.lostSeconds) : '—'}</td>
              <td className={`${tdWrap} min-w-37.5`}><RowTags row={r} justification={USE_MOCKS ? justificationFor(r.workerId, r.date) : undefined} /></td>
            </tr>
          )
        })}
      </tbody>
    </table>
  )
}

/** Solo en modo prototipo: con backend se usa GET /reports.xlsx. */
function downloadCsv(data: WorkerTotals[], from: string, to: string, mode: 'resumen' | 'detalle') {
  const min = (s: number) => Math.round(s / 60)
  const table =
    mode === 'resumen'
      ? [
          ['Desde', 'Hasta', 'Identificador', 'Colaborador', 'Tipo', 'Jornadas cerradas', 'Trabajado (min)', 'Normal (min)', 'Extra reconocida (min)', 'Extra no solicitada (min)', 'Perdido (min)', 'No laborado autorizado (min)', 'Tardanzas', 'Inasistencias'],
          ...data.map((t) => [dateDMY(from), dateDMY(to), t.worker.id, fullName(t.worker), WORKER_TYPES[t.worker.type].name, t.closed, min(t.worked), min(t.normal), min(t.overtime), min(t.overtimeNo), min(t.lost), min(t.unworked), t.late, t.absent]),
        ]
      : [
          ['Fecha', 'Identificador', 'Colaborador', 'Tipo', 'Entrada', 'Salida', 'Trabajado (min)', 'Normal (min)', 'Extra reconocida (min)', 'Perdido (min)'],
          ...data.flatMap((t) => t.rows.map((r) => [dateDMY(r.date), r.workerId, fullName(r), WORKER_TYPES[r.workerType].name, r.entryAt ?? '', r.exitAt ?? '', r.calculations ? min(r.calculations.workedSeconds) : '', r.calculations ? min(r.calculations.normalSeconds) : '', r.calculations ? min(r.calculations.recognizedOvertimeSeconds) : '', r.calculations ? min(r.calculations.lostSeconds) : ''])),
        ]
  const csv = '﻿' + table.map((row) => row.map((v) => `"${String(v).replace(/"/g, '""')}"`).join(';')).join('\r\n')
  const a = document.createElement('a')
  a.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
  a.download = `reporte-${mode}-${from}_${to}.csv`
  a.click()
}
