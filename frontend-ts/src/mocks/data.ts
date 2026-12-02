/**
 * Datos de prueba con la misma forma del contrato de la API.
 * Se reemplazan por llamadas reales (lib/api.ts) cuando cada endpoint esté en main.
 * Los cálculos imitan las reglas del backend solo para la maqueta.
 */
import { POLICY, WORKER_TYPES } from '../lib/domain'
import { toHHMM, toMinutes, workdays } from '../lib/format'
import type { Calculation, DailyAttendanceRow, Justification, Worker, WorkerSchedule } from '../types/api'

export const TODAY = '2026-12-01'

export const WORKERS: Worker[] = [
  { id: 'TRB-0001', firstNames: 'Carlos', lastNames: 'Quispe Huamán', type: 'ADMINISTRATIVE', dni: '45872131', active: true },
  { id: 'TRB-0002', firstNames: 'Lucía', lastNames: 'Torres Medina', type: 'ADMINISTRATIVE', dni: '40719352', active: true },
  { id: 'TRB-0003', firstNames: 'Ana', lastNames: 'Pérez Rojas', type: 'TEACHER', dni: '71286409', active: true },
  { id: 'TRB-0004', firstNames: 'Jorge', lastNames: 'Salazar Vega', type: 'TEACHER', dni: '46120385', active: true },
  { id: 'TRB-0005', firstNames: 'Pedro', lastNames: 'Condori Mamani', type: 'LABORER', dni: '43901277', active: true },
  { id: 'TRB-0006', firstNames: 'Elena', lastNames: 'Ramos Flores', type: 'LABORER', dni: '47755018', active: true },
  { id: 'TRB-0007', firstNames: 'Rosa', lastNames: 'Gutiérrez Paz', type: 'LABORER', dni: '48230961', active: false },
]

/** El backend asigna un horario individual por colaborador, con vigencia. */
export const SCHEDULES: WorkerSchedule[] = WORKERS.map((w) => ({
  workerId: w.id,
  startTime: w.type === 'LABORER' ? '07:30' : '08:00',
  endTime: w.type === 'LABORER' ? '16:30' : '17:00',
  toleranceMinutes: 5,
  effectiveFrom: '2026-11-01',
}))

export const workerById = (id: string) => WORKERS.find((w) => w.id === id)!
export const scheduleOf = (id: string) => SCHEDULES.find((s) => s.workerId === id)!

interface Mark {
  in?: string
  out?: string
  otReq?: boolean
  earlyAuth?: boolean
  absent?: boolean
  fix?: { from: string; to: string; why: string; at: string }
}

function rng(seed: number) {
  return () => {
    seed |= 0
    seed = (seed + 0x6d2b79f5) | 0
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed)
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

const MARKS: Record<string, Record<string, Mark>> = {}
const r = rng(20261201)
for (const day of workdays('2026-11-02', '2026-11-30')) {
  MARKS[day] = {}
  for (const w of WORKERS.filter((x) => x.active)) {
    const s = toMinutes(scheduleOf(w.id).startTime)
    const e = toMinutes(scheduleOf(w.id).endTime)
    let i = s + Math.round((r() - 0.55) * 10)
    let o = e + Math.round(r() * 15)
    const m: Mark = {}
    if (w.id === 'TRB-0002' && r() < 0.35) { o = e + 125 + Math.round(r() * 30); m.otReq = true }
    if (w.id === 'TRB-0003') { i = s + Math.round(r() * 14) - 2; if (r() < 0.3) { o = e + 20 + Math.round(r() * 30); m.otReq = r() < 0.6 } }
    if (w.id === 'TRB-0004') { i = r() < 0.3 ? s + 6 + Math.round(r() * 28) : s - 4 + Math.round(r() * 9); if (r() < 0.45) o = e + 15 + Math.round(r() * 35) }
    if (w.id === 'TRB-0005' && r() < 0.25) { o = e + 185 + Math.round(r() * 30); m.otReq = true }
    if (w.id === 'TRB-0006') {
      if (day === '2026-11-05' || day === '2026-11-18') { MARKS[day][w.id] = { absent: true }; continue }
      if (day === '2026-11-24') { o = e - 90; m.earlyAuth = true }
    }
    MARKS[day][w.id] = { in: toHHMM(Math.max(s - 10, i)), out: toHHMM(o), ...m }
  }
}
MARKS[TODAY] = {
  'TRB-0001': { in: '07:58', out: '17:00', fix: { from: '08:15', to: '07:58', why: 'Se registró con la hora equivocada', at: '2026-12-01T09:12:00' } },
  'TRB-0002': { in: '08:00', out: '19:10', otReq: true },
  'TRB-0003': { in: '08:04' },
  'TRB-0004': { in: '08:30', out: '17:40', otReq: false },
  'TRB-0005': { in: '07:30', out: '15:00', earlyAuth: true },
  'TRB-0006': {},
}
export const DAYS = Object.keys(MARKS).sort()

function calculate(w: Worker, m: Mark): Calculation | null {
  if (!m.in || !m.out) return null
  const sch = scheduleOf(w.id)
  const s = toMinutes(sch.startTime), e = toMinutes(sch.endTime)
  const i = toMinutes(m.in), o = toMinutes(m.out)
  const lunch = POLICY.lunchMinutes
  const lateMin = i - s > sch.toleranceMinutes ? i - s : 0
  const after = Math.max(0, o - e)
  const potential = after >= WORKER_TYPES[w.type].overtimeThresholdMin ? after : 0
  const early = Math.max(0, e - o)
  const min = (x: number) => Math.max(0, x) * 60
  return {
    presenceSeconds: min(o - i),
    workedSeconds: min(o - i - lunch),
    normalSeconds: min(Math.min(o, e) - Math.max(i, s) - lunch),
    lunchDeductionSeconds: lunch * 60,
    lateSeconds: min(lateMin),
    lostSeconds: min(lateMin + (m.earlyAuth ? 0 : early)),
    unworkedAuthorizedSeconds: min(m.earlyAuth ? early : 0),
    potentialOvertimeSeconds: min(potential),
    recognizedOvertimeSeconds: min(m.otReq ? potential : 0),
  }
}

/** Equivale a GET /api/v1/attendance?date= */
export function attendanceOn(date: string): DailyAttendanceRow[] {
  const day = MARKS[date] ?? {}
  return WORKERS.filter((w) => w.active && day[w.id]).map((w) => {
    const m = day[w.id]
    const sch = scheduleOf(w.id)
    const status = m.absent || !m.in ? 'NO_ENTRY' : !m.out ? 'OPEN' : 'CLOSED'
    const s = toMinutes(sch.startTime), e = toMinutes(sch.endTime)
    return {
      date,
      workerId: w.id,
      firstNames: w.firstNames,
      lastNames: w.lastNames,
      workerType: w.type,
      formalStartTime: sch.startTime,
      formalEndTime: sch.endTime,
      toleranceMinutes: sch.toleranceMinutes,
      attendanceId: m.in ? `${date}-${w.id}` : null,
      entryAt: m.in ?? null,
      exitAt: m.out ?? null,
      status,
      earlyDepartureAuthorized: !!m.earlyAuth,
      overtimeRequested: !!m.otReq,
      corrected: !!m.fix,
      corrections: m.fix ? [{ field: 'ENTRY', previousAt: m.fix.from, newAt: m.fix.to, reason: m.fix.why, correctedAt: m.fix.at }] : [],
      absent: !!m.absent,
      calculations: m.absent
        ? { presenceSeconds: 0, workedSeconds: 0, normalSeconds: 0, lunchDeductionSeconds: 0, lateSeconds: 0, lostSeconds: (e - s - POLICY.lunchMinutes) * 60, unworkedAuthorizedSeconds: 0, potentialOvertimeSeconds: 0, recognizedOvertimeSeconds: 0 }
        : calculate(w, m),
    }
  })
}

/** Equivale a GET /api/v1/me/attendance?from=&to= o a varias consultas por día. */
export function attendanceBetween(from: string, to: string, workerId?: string): DailyAttendanceRow[] {
  return DAYS.filter((d) => d >= from && d <= to).flatMap((d) => attendanceOn(d).filter((x) => !workerId || x.workerId === workerId))
}

/** Aún no existe en el backend (cambio 11 de la guía). */
export const JUSTIFICATIONS: Justification[] = [
  { id: 'J-0012', workerId: 'TRB-0004', date: '2026-12-01', kind: 'Tardanza', minutes: 30, reason: 'Cita médica programada antes del ingreso.', fileName: 'constancia-cita.pdf', sentAt: '01/12/2026 10:40', dueDate: '04/12/2026', status: 'PENDING', history: ['Enviada por el colaborador el 01/12/2026 10:40'] },
  { id: 'J-0011', workerId: 'TRB-0003', date: '2026-11-24', kind: 'Tardanza', minutes: 12, reason: 'Paro de transporte en la ruta de ingreso.', fileName: 'comunicado-paro.png', sentAt: '25/11/2026 08:31', dueDate: '27/11/2026', status: 'APPROVED', history: ['Enviada el 25/11/2026 08:31', 'Aprobada por Administrador el 25/11/2026 11:02'] },
  { id: 'J-0010', workerId: 'TRB-0006', date: '2026-11-18', kind: 'Inasistencia', minutes: 450, reason: 'Descanso médico por dos días.', fileName: 'descanso-medico.pdf', sentAt: '26/11/2026 16:05', dueDate: '23/11/2026', status: 'LATE', history: ['Enviada fuera de plazo el 26/11/2026 16:05', 'Pendiente de admisión'] },
  { id: 'J-0009', workerId: 'TRB-0004', date: '2026-11-12', kind: 'Tardanza', minutes: 25, reason: 'Congestión vehicular.', fileName: 'captura-ruta.jpg', sentAt: '13/11/2026 09:10', dueDate: '17/11/2026', status: 'REJECTED', resolutionComment: 'No sustenta una causa de fuerza mayor.', history: ['Enviada el 13/11/2026 09:10', 'Rechazada por Administrador el 14/11/2026 10:20'] },
  { id: 'J-0008', workerId: 'TRB-0006', date: '2026-11-05', kind: 'Inasistencia', minutes: 450, reason: 'Emergencia familiar.', fileName: 'constancia-emergencia.pdf', sentAt: '11/11/2026 07:58', dueDate: '10/11/2026', status: 'APPROVED', admitted: true, history: ['Enviada fuera de plazo el 11/11/2026 07:58', 'Admitida por Administrador el 11/11/2026 09:00', 'Aprobada el 11/11/2026 09:02'] },
]

export const justificationFor = (workerId: string, date: string) => JUSTIFICATIONS.find((j) => j.workerId === workerId && j.date === date)
