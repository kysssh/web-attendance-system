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
import { useToast } from '../../components/ui/toast-context'
import { api, ApiError, type BackendScheduleResponse } from '../../lib/api'
import { WORKER_TYPES } from '../../lib/domain'
import { dateDMY, fullName, hours } from '../../lib/format'
import { td, tdNum, tdWrap, th, thNum } from '../../lib/table'
import { attendanceBetween, justificationFor, scheduleOf, TODAY, workerById } from '../../mocks/data'
import type { DailyAttendanceRow } from '../../types/api'
import { UploadDialog } from './UploadDialog'

const PERIODS: Record<string, [string, string]> = {
  'Esta semana': ['2026-11-30', TODAY],
  'Este mes': ['2026-12-01', TODAY],
  'Mes anterior': ['2026-11-01', '2026-11-30'],
  'Este trimestre': ['2026-10-01', TODAY],
}

/** Mi cuenta: GET /api/v1/me/attendance (Sprint 2) + POST /api/v1/attendance/check-in (Sprint 1). */
export function MisHorasPage({ personId, roleSwitch }: PageProps) {
  const toast = useToast()
  const me = USE_MOCKS ? workerById(personId) : null
  const mockSch = USE_MOCKS ? scheduleOf(personId) : null
  const [globalSchedule, setGlobalSchedule] = useState<BackendScheduleResponse | null>(null)
  const [checkInBusy, setCheckInBusy] = useState(false)
  const [checkInError, setCheckInError] = useState('')
  const [checkedInAt, setCheckedInAt] = useState<string | null>(null)
  const [period, setPeriod] = useState('Mes anterior')
  const [upload, setUpload] = useState<string | null>(null)

  useEffect(() => {
    if (USE_MOCKS) return
    let active = true
    api.schedule()
      .then((s) => { if (active) setGlobalSchedule(s) })
      .catch((e) => {
        if (!active || (e instanceof ApiError && e.status === 404)) return
        setCheckInError(e instanceof Error ? e.message : 'No se pudo consultar el horario formal.')
      })
    return () => { active = false }
  }, [])

  const markEntry = async () => {
    setCheckInBusy(true)
    setCheckInError('')
    try {
      const res = await api.checkInSelf()
      setCheckedInAt(res.entryAt.slice(11, 16))
      toast('Entrada registrada', `Hora del servidor: ${res.entryAt.slice(11, 16)}`)
    } catch (e) {
      setCheckInError(e instanceof Error ? e.message : 'No se pudo registrar la entrada.')
    } finally {
      setCheckInBusy(false)
    }
  }

  const rows = USE_MOCKS ? attendanceBetween(...PERIODS[period], personId).reverse() : []
  const closed = rows.filter((r) => r.status === 'CLOSED' && r.calculations)
  const total = (k: 'workedSeconds' | 'recognizedOvertimeSeconds' | 'potentialOvertimeSeconds') => closed.reduce((a, r) => a + (r.calculations?.[k] ?? 0), 0)
  const lost = rows.reduce((a, r) => a + (r.calculations?.lostSeconds ?? 0), 0)
  const needsJust = (r: DailyAttendanceRow) => (!!r.calculations?.lateSeconds || !!r.absent) && !justificationFor(personId, r.date)
  const pending = rows.filter(needsJust).length

  return (
    <Page
      crumb="Mi cuenta / Mis horas"
      title="Mis horas"
      lead="Tus jornadas, horas trabajadas y extras reconocidas."
      roleSwitch={roleSwitch}
      headExtra={
        !USE_MOCKS && (
          <Button variant="primary" onClick={markEntry} disabled={checkInBusy || !globalSchedule || Boolean(checkedInAt)}>
            {checkInBusy ? 'Registrando…' : checkedInAt ? `Entrada: ${checkedInAt}` : 'Marcar entrada'}
          </Button>
        )
      }
      toolbar={
        <>
          <span className="text-help text-muted">Período</span>
          <Select className="w-full sm:w-[180px]" value={period} onChange={(e) => setPeriod(e.target.value)} aria-label="Período">
            {Object.keys(PERIODS).map((p) => <option key={p}>{p}</option>)}
          </Select>
          <span className="ml-auto text-help text-muted">
            {me && mockSch
              ? `${fullName(me)}, ${WORKER_TYPES[me.type].name}. Horario ${mockSch.startTime} a ${mockSch.endTime}, tolerancia ${mockSch.toleranceMinutes} min`
              : globalSchedule
                ? `Horario formal vigente: ${globalSchedule.startTime.slice(0, 5)} a ${globalSchedule.endTime.slice(0, 5)}`
                : 'Horario formal sin configurar'}
          </span>
        </>
      }
    >
      {!USE_MOCKS && (
        <Alert tone="info">La consulta histórica personal (/api/v1/me/attendance) está pendiente en Sprint 2. Puedes registrar tu entrada de hoy con el botón superior.</Alert>
      )}
      {checkInError && <Alert tone="error">{checkInError}</Alert>}
      <HideWhenMax>
        <KpiRow>
          <Kpi label="Horas trabajadas" value={`${hours(total('workedSeconds'))} h`} note={`${closed.length} jornadas cerradas`} />
          <Kpi label="Extra reconocida" value={`${hours(total('recognizedOvertimeSeconds'))} h`} note={`${hours(total('potentialOvertimeSeconds') - total('recognizedOvertimeSeconds'))} h no solicitadas`} />
          <Kpi label="Horas perdidas" value={`${hours(lost)} h`} note={`${rows.filter((r) => r.calculations?.lateSeconds).length} tardanzas`} />
          <Kpi label="Por justificar" value={pending} note="Incidencias sin justificación" />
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
            {rows.map((r) => {
              const j = justificationFor(personId, r.date)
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
                  <td className={`${tdWrap} min-w-[140px]`}>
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
