import { toMinutes } from '../../lib/format'
import type { DailyAttendanceRow } from '../../types/api'

/**
 * Cinta de jornada: una línea de 06:30 a 20:30 con el horario asignado, lo trabajado,
 * la tardanza, la salida anticipada (autorizada o no) y las horas extras (solicitadas o no).
 */
const FROM = toMinutes('06:30')
const TO = toMinutes('20:30')

export function CintaJornada({ row, width = 200 }: { row: DailyAttendanceRow; width?: number }) {
  const H = 26
  const x = (m: number) => ((m - FROM) / (TO - FROM)) * width
  const hasSchedule = Boolean(row.formalStartTime && row.formalEndTime)
  const s = row.formalStartTime ? toMinutes(row.formalStartTime) : FROM
  const e = row.formalEndTime ? toMinutes(row.formalEndTime) : TO
  const c = row.calculations
  const label = row.absent
    ? 'Inasistencia'
    : !row.entryAt
      ? `Sin entrada${hasSchedule ? '' : ', horario no asignado'}`
      : `Entrada ${row.entryAt}${row.exitAt ? `, salida ${row.exitAt}` : ', salida pendiente'}${hasSchedule ? '' : ', horario no asignado'}`

  const parts = []
  if (row.absent) {
    if (hasSchedule) parts.push(<rect key="abs" x={x(s)} y={6} width={x(e) - x(s)} height={10} fill="url(#hz-lost)" />)
  } else if (row.entryAt) {
    const i = toMinutes(row.entryAt)
    const o = row.exitAt ? toMinutes(row.exitAt) : Math.max(i + 20, toMinutes('10:30'))
    if (hasSchedule && c && c.lateSeconds > 0) parts.push(<rect key="late" x={x(s)} y={6} width={x(i) - x(s)} height={10} fill="url(#hz-lost)" />)
    parts.push(
      <rect key="work" x={x(i)} y={5} width={Math.max(2, x(Math.min(o, e)) - x(i))} height={12} rx={2} className="fill-series-normal" opacity={row.exitAt ? 1 : 0.45} />,
    )
    if (hasSchedule && row.exitAt && c) {
      if (o < e) parts.push(<rect key="early" x={x(o)} y={6} width={x(e) - x(o)} height={10} fill={row.earlyDepartureAuthorized ? 'url(#hz-unworked)' : 'url(#hz-lost)'} />)
      if (o > e) {
        const cls = c.recognizedOvertimeSeconds ? 'fill-series-extra' : c.potentialOvertimeSeconds ? 'fill-series-extra-no' : 'fill-primary-300'
        parts.push(<rect key="ot" x={x(e) + 1} y={5} width={Math.max(1, x(o) - x(e) - 1)} height={12} rx={2} className={cls} />)
      }
    } else if (!row.exitAt) parts.push(<circle key="now" cx={x(o)} cy={11} r={3.5} className="fill-series-normal" />)
  }

  return (
    <svg width={width} height={H} viewBox={`0 0 ${width} ${H}`} role="img" aria-label={label} className="block overflow-visible">
      <title>{label}</title>
      {hasSchedule && <rect x={x(s)} y={6} width={x(e) - x(s)} height={10} rx={2} className="fill-primary-100" />}
      {hasSchedule && <rect x={x(s)} y={6} width={x(s + row.toleranceMinutes) - x(s)} height={10} className="fill-primary-200" />}
      {hasSchedule && [row.formalStartTime, row.formalEndTime].map((t, k) => t && (
        <g key={t}>
          <line x1={x(toMinutes(t))} x2={x(toMinutes(t))} y1={17} y2={20} stroke="#B7C4D4" />
          <text x={x(toMinutes(t))} y={H} textAnchor={k === 0 ? 'start' : 'end'} className="fill-subtle font-mono text-[9.5px]">
            {t.replace(/^0/, '')}
          </text>
        </g>
      ))}
      {parts}
    </svg>
  )
}

/** Patrones rayados que usa la cinta; se montan una sola vez en la app. */
export function CintaPatterns() {
  return (
    <svg width="0" height="0" className="absolute" aria-hidden="true">
      <defs>
        <pattern id="hz-lost" width="5" height="5" patternUnits="userSpaceOnUse" patternTransform="rotate(45)">
          <rect width="5" height="5" fill="#fbe4e4" />
          <rect width="2.2" height="5" fill="#d94f4f" />
        </pattern>
        <pattern id="hz-unworked" width="5" height="5" patternUnits="userSpaceOnUse" patternTransform="rotate(45)">
          <rect width="5" height="5" fill="#ece7fb" />
          <rect width="2.2" height="5" fill="#8467d8" />
        </pattern>
      </defs>
    </svg>
  )
}
