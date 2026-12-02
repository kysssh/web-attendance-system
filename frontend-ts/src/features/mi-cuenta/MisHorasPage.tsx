import { useEffect, useState } from 'react'
import { Page } from '../../app/Page'
import type { PageProps } from '../../app/types'
import { USE_MOCKS } from '../../auth/auth-context'
import { JustificationBadge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { CintaJornada } from '../../components/ui/CintaJornada'
import { Kpi, KpiRow } from '../../components/ui/Display'
import { Alert, Select } from '../../components/ui/Field'
import { HideWhenMax, Panel } from '../../components/ui/Panel'
import { RowTags } from '../../components/ui/RowTags'
import { api, ApiError } from '../../lib/api'
import { WORKER_TYPES } from '../../lib/domain'
import { dateDMY, fullName, hours } from '../../lib/format'
import { td, tdNum, tdWrap, th, thNum } from '../../lib/table'
import { attendanceBetween, justificationFor, scheduleOf, TODAY, workerById } from '../../mocks/data'
import type { DailyAttendanceRow, Worker, WorkerSchedule } from '../../types/api'
import { UploadDialog } from './UploadDialog'

const MOCK_PERIODS: Record<string, [string, string]> = {
  'Esta semana': ['2026-11-30', TODAY],
  'Este mes': ['2026-12-01', TODAY],
  'Mes anterior': ['2026-11-01', '2026-11-30'],
  'Este trimestre': ['2026-10-01', TODAY],
}

const iso = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`

/** Períodos reales a partir de hoy. El backend acepta como máximo 90 días por consulta. */
function realPeriods(): Record<string, [string, string]> {
  const now = new Date()
  const monday = new Date(now)
  monday.setDate(now.getDate() - ((now.getDay() + 6) % 7))
  const first = new Date(now.getFullYear(), now.getMonth(), 1)
  const prevFirst = new Date(now.getFullYear(), now.getMonth() - 1, 1)
  const prevLast = new Date(now.getFullYear(), now.getMonth(), 0)
  const ninety = new Date(now)
  ninety.setDate(now.getDate() - 89)
  return {
    'Esta semana': [iso(monday), iso(now)],
    'Este mes': [iso(first), iso(now)],
    'Mes anterior': [iso(prevFirst), iso(prevLast)],
    'Últimos 90 días': [iso(ninety), iso(now)],
  }
}

/** Mi cuenta: GET /me, /me/schedule y /me/attendance (backend 946e6c6) o datos de prueba. */
export function MisHorasPage({ personId, roleSwitch }: PageProps) {
  const [periods] = useState(() => (USE_MOCKS ? MOCK_PERIODS : realPeriods()))
  const [period, setPeriod] = useState('Mes anterior')
  const [upload, setUpload] = useState<string | null>(null)
  const [remote, setRemote] = useState<{ me: Worker | null; schedule: WorkerSchedule | null; rows: DailyAttendanceRow[] }>({ me: null, schedule: null, rows: [] })
  const [loading, setLoading] = useState(!USE_MOCKS)
  const [error, setError] = useState('')
  const [from, to] = periods[period]

  useEffect(() => {
    if (USE_MOCKS) return
    let active = true
    ;(async () => {
      try {
        const me = await api.me()
        const [schedule, rows] = await Promise.all([
          api.mySchedule().catch((e) => (e instanceof ApiError && e.status === 404 ? null : Promise.reject(e))),
          api.myAttendance(from, to, me),
        ])
        if (active) setRemote({ me, schedule, rows: [...rows].sort((a, b) => b.date.localeCompare(a.date)) })
      } catch (e) {
        if (!active) return
        setError(e instanceof ApiError && e.status === 404
          ? 'Tu cuenta no tiene una ficha vinculada. Pide al Administrador que la vincule.'
          : e instanceof Error ? e.message : 'No se pudieron cargar tus jornadas.')
        setRemote({ me: null, schedule: null, rows: [] })
      } finally {
        if (active) setLoading(false)
      }
    })()
    return () => { active = false }
  }, [from, to])

  const me = USE_MOCKS ? workerById(personId) : remote.me
  const sch = USE_MOCKS ? scheduleOf(personId) : remote.schedule
  const rows = USE_MOCKS ? attendanceBetween(from, to, personId).reverse() : remote.rows
  const closed = rows.filter((r) => r.status === 'CLOSED' && r.calculations)
  const total = (k: 'workedSeconds' | 'recognizedOvertimeSeconds' | 'potentialOvertimeSeconds') => closed.reduce((a, r) => a + (r.calculations?.[k] ?? 0), 0)
  const lost = rows.reduce((a, r) => a + (r.calculations?.lostSeconds ?? 0), 0)
  // Las justificaciones aún no existen en el backend: el botón "Justificar" solo aparece con datos de prueba.
  const needsJust = (r: DailyAttendanceRow) => USE_MOCKS && (!!r.calculations?.lateSeconds || !!r.absent) && !justificationFor(personId, r.date)
  const incidents = rows.filter((r) => !!r.calculations?.lateSeconds || !!r.absent).length

  return (
    <Page
      crumb="Mi cuenta / Mis horas"
      title="Mis horas"
      lead="Tus jornadas, horas trabajadas y extras reconocidas."
      roleSwitch={roleSwitch}
      toolbar={
        <>
          <span className="text-help text-muted">Período</span>
          <Select className="w-full sm:w-45" value={period} onChange={(e) => {
              setPeriod(e.target.value)
              setLoading(!USE_MOCKS)
              setError('')
            }} aria-label="Período">
            {Object.keys(periods).map((p) => <option key={p}>{p}</option>)}
          </Select>
          <span className="ml-auto text-help text-muted">
            {me && sch
              ? `${fullName(me)}, ${WORKER_TYPES[me.type].name}. Horario ${sch.startTime.slice(0, 5)} a ${sch.endTime.slice(0, 5)}, tolerancia ${sch.toleranceMinutes} min`
              : me
                ? `${fullName(me)}. Sin horario asignado`
                : ''}
          </span>
        </>
      }
    >
      {error && <Alert tone="error">{error}</Alert>}
      <HideWhenMax>
        <KpiRow>
          <Kpi label="Horas trabajadas" value={`${hours(total('workedSeconds'))} h`} note={`${closed.length} jornadas cerradas`} />
          <Kpi label="Extra reconocida" value={`${hours(total('recognizedOvertimeSeconds'))} h`} note={`${hours(total('potentialOvertimeSeconds') - total('recognizedOvertimeSeconds'))} h no solicitadas`} />
          <Kpi label="Horas perdidas" value={`${hours(lost)} h`} note={`${rows.filter((r) => r.calculations?.lateSeconds).length} tardanzas`} />
          <Kpi label="Incidencias" value={incidents} note={USE_MOCKS ? `${rows.filter(needsJust).length} sin justificar` : 'Tardanzas e inasistencias del período'} />
        </KpiRow>
      </HideWhenMax>
      <Panel id="mis-jornadas" title="Mis jornadas" grow>
        <div className="w-full overflow-x-auto">
          <table className="w-full border-collapse">
          <thead>
            <tr>
              <th className={th}>Fecha</th><th className={th}>Entrada</th><th className={th}>Salida</th><th className={th}>Jornada</th>
              <th className={thNum}>Trabajado</th><th className={thNum}>Extra reconocida</th><th className={thNum}>Perdido</th><th className={th}>Etiquetas</th>
            </tr>
          </thead>
          <tbody>
            {loading && <tr><td colSpan={8} className={`${td} text-muted`}>Cargando tus jornadas…</td></tr>}
            {!loading && !error && rows.length === 0 && <tr><td colSpan={8} className={`${td} text-muted`}>No tienes jornadas registradas entre el {dateDMY(from)} y el {dateDMY(to)}.</td></tr>}
            {rows.map((r) => {
              const j = USE_MOCKS ? justificationFor(personId, r.date) : undefined
              const c = r.status === 'CLOSED' || r.absent ? r.calculations : null
              return (
                <tr key={r.date}>
                  <td className={`${td} font-mono text-table-number`}>{dateDMY(r.date)}</td>
                  <td className={`${td} font-mono text-table-number`}>{r.entryAt ?? '—'}</td>
                  <td className={`${td} font-mono text-table-number`}>{r.exitAt ?? '—'}</td>
                  <td className={td}><CintaJornada row={r} width={170} /></td>
                  <td className={tdNum}>{c && !r.absent ? hours(c.workedSeconds) : '—'}</td>
                  <td className={tdNum}>{c && !r.absent ? hours(c.recognizedOvertimeSeconds) : '—'}</td>
                  <td className={tdNum}>{c ? hours(c.lostSeconds) : '—'}</td>
                  <td className={`${tdWrap} min-w-35`}>
                    <RowTags row={r} justification={j} /> {j && j.status !== 'APPROVED' && <JustificationBadge status={j.status} />}
                    {needsJust(r) && <Button size="sm" className="ml-1" onClick={() => setUpload(r.date)}>Justificar</Button>}
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
        </div>
      </Panel>
      {upload && <UploadDialog personId={personId} initialDate={upload} onClose={() => setUpload(null)} />}
    </Page>
  )
}
