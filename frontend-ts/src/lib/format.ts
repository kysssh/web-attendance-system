/** Todo el formateo de horas, duraciones y fechas vive aquí (ver Base/estandares-frontend.md). */

/** "08:04" -> minutos desde medianoche. */
export function toMinutes(hhmm: string): number {
  const [h, m] = hhmm.split(':').map(Number)
  return h * 60 + m
}

/** minutos -> "08:04" */
export function toHHMM(minutes: number): string {
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`
}

/** segundos -> "8 h 05 min" o "37 min" */
export function duration(seconds: number): string {
  const total = Math.max(0, Math.round(seconds / 60))
  const h = Math.floor(total / 60)
  const m = total % 60
  return h ? `${h} h ${String(m).padStart(2, '0')} min` : `${m} min`
}

/** segundos -> "176:21" (horas:minutos, para tablas y totales) */
export function hours(seconds: number): string {
  const total = Math.max(0, Math.round(seconds / 60))
  return `${Math.floor(total / 60)}:${String(total % 60).padStart(2, '0')}`
}

/** "2026-12-01" -> "01/12/2026" */
export function dateDMY(iso: string): string {
  return iso.split('-').reverse().join('/')
}

/** Días hábiles (lunes a viernes) entre dos fechas ISO, ambos incluidos. */
export function workdays(from: string, to: string): string[] {
  const out: string[] = []
  const d = new Date(`${from}T12:00:00`)
  const end = new Date(`${to}T12:00:00`)
  while (d <= end) {
    const w = d.getDay()
    if (w > 0 && w < 6) out.push(d.toISOString().slice(0, 10))
    d.setDate(d.getDate() + 1)
  }
  return out
}

export function fullName(w: { firstNames: string; lastNames: string }): string {
  return `${w.lastNames}, ${w.firstNames}`
}

export function initials(w: { firstNames: string; lastNames: string }): string {
  return `${w.firstNames[0] ?? ''}${w.lastNames[0] ?? ''}`
}
