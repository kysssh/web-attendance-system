import { useState } from 'react'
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
import { WORKER_TYPES } from '../../lib/domain'
import { dateDMY, fullName, hours, workdays } from '../../lib/format'
import { canEdit } from '../../lib/roles'
import { td, tdNum, tdWrap, th, thNum } from '../../lib/table'
import { justificationFor, TODAY } from '../../mocks/data'
import type { WorkerType } from '../../types/api'
import { aggregate, sum, type WorkerTotals } from './aggregate'
import { HoursChart } from './HoursChart'

const PRESETS: Record<string, [string, string]> = {
  Hoy: [TODAY, TODAY],
  'Esta semana': ['2026-11-30', TODAY],
  'Este mes': ['2026-12-01', TODAY],
  'Mes anterior': ['2026-11-01', '2026-11-30'],
  'Este trimestre': ['2026-10-01', TODAY],
  'Este año': ['2026-01-01', TODAY],
}

export function ReportePage({ role, roleSwitch }: PageProps) {
  const toast = useToast()
  const [preset, setPreset] = useState('Mes anterior')
  const [[from, to], setRange] = useState(PRESETS['Mes anterior'])
  const [type, setType] = useState<'ALL' | WorkerType>('ALL')
  const [mode, setMode] = useState<'resumen' | 'detalle'>('resumen')
  const data = USE_MOCKS ? aggregate(from, to, type) : []
  const totalDays = workdays(from, to).length

  const choose = (p: string) => {
    setPreset(p)
    setRange(PRESETS[p])
  }
  const download = () => {
    downloadCsv(data, from, to, mode)
    toast('Reporte descargado', `Del ${dateDMY(from)} al ${dateDMY(to)}`)
  }

  return (
    <Page
      crumb="Gestión / Reporte"
      title="Reporte de horas"
      lead="Consolidado por período, listo para Planilla. Las jornadas abiertas no suman a los totales."
      headExtra={
        <>
          {!canEdit(role) && <ReadOnlyPill />}
          <Button disabled={!USE_MOCKS} onClick={download}>Descargar CSV</Button>
          <Button onClick={() => window.print()}>Imprimir</Button>
        </>
      }
      roleSwitch={roleSwitch}
      toolbar={
        <>
          <div role="group" aria-label="Período" className="inline-flex flex-wrap gap-0.5 rounded-control border border-border bg-surface p-0.5">
            {Object.keys(PRESETS).map((p) => (
              <button key={p} type="button" aria-pressed={preset === p} onClick={() => choose(p)} className={`h-8 rounded-chip px-3 text-label ${preset === p ? 'bg-primary-700 text-white' : 'text-muted'}`}>
                {p}
              </button>
            ))}
          </div>
          <div className="flex w-full flex-wrap items-center gap-1.5 sm:w-auto">
            <Input type="date" aria-label="Desde" className="w-full font-mono sm:w-[150px]" value={from} onChange={(e) => { setPreset(''); setRange([e.target.value, to]) }} />
            <span className="text-muted">a</span>
            <Input type="date" aria-label="Hasta" className="w-full font-mono sm:w-[150px]" value={to} onChange={(e) => { setPreset(''); setRange([from, e.target.value]) }} />
          </div>
          <Select className="w-full sm:w-[160px]" value={type} onChange={(e) => setType(e.target.value as 'ALL' | WorkerType)} aria-label="Tipo">
            <option value="ALL">Todos los tipos</option>
            {Object.entries(WORKER_TYPES).map(([k, t]) => <option key={k} value={k}>{t.name}</option>)}
          </Select>
          <Select className="w-full sm:w-[230px]" value={mode} onChange={(e) => setMode(e.target.value as 'resumen' | 'detalle')} aria-label="Vista">
            <option value="resumen">Resumen por colaborador</option>
            <option value="detalle">Detalle por día</option>
          </Select>
        </>
      }
    >
      {!USE_MOCKS && <Alert tone="info">Endpoint pendiente en Sprint 2: el reporte agregado y la exportación CSV (/api/v1/reports/daily.csv) aún no están disponibles en el backend.</Alert>}
      <HideWhenMax>
        <KpiRow>
          <Kpi label="Horas trabajadas" color="bg-series-normal" value={`${hours(sum(data, 'worked'))} h`} note={`${sum(data, 'closed')} jornadas cerradas en ${totalDays} días hábiles`} />
          <Kpi label="Horas normales" value={`${hours(sum(data, 'normal'))} h`} note="Dentro del horario asignado" />
          <Kpi label="Extra reconocida" color="bg-series-extra" value={`${hours(sum(data, 'overtime'))} h`} note={`${hours(sum(data, 'overtimeNo'))} h no solicitadas, no se reconocen`} />
          <Kpi label="Horas perdidas" color="bg-series-lost" value={`${hours(sum(data, 'lost'))} h`} note={`${sum(data, 'late')} tardanzas, ${sum(data, 'absent')} inasistencias`} />
        </KpiRow>
      </HideWhenMax>
      <Panel id="reporte-grafico" title="Distribución de horas por colaborador">
        <HoursChart data={data} />
      </Panel>
      <Panel id="reporte-tabla" title={mode === 'resumen' ? 'Tabla de horas por colaborador' : 'Tabla de horas por día'} grow>
        <div className="w-full overflow-x-auto">
          {mode === 'resumen' ? <SummaryTable data={data} /> : <DetailTable data={data} />}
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

function DetailTable({ data }: { data: WorkerTotals[] }) {
  const rows = data.flatMap((t) => t.rows).sort((a, b) => b.date.localeCompare(a.date) || a.workerId.localeCompare(b.workerId))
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
              <td className={`${tdWrap} min-w-[150px]`}><RowTags row={r} justification={justificationFor(r.workerId, r.date)} /></td>
            </tr>
          )
        })}
      </tbody>
    </table>
  )
}

/** Mientras no exista GET /reports.csv por rango, el CSV se arma en el navegador. */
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
