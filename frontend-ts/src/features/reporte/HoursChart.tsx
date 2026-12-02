import { useEffect, useRef, useState } from 'react'
import { hours } from '../../lib/format'
import { SERIES, type WorkerTotals } from './aggregate'

/** Barras horizontales apiladas por colaborador. Colores validados para daltonismo (skill dataviz). */

export function HoursChart({ data }: { data: WorkerTotals[] }) {
  const box = useRef<HTMLDivElement>(null)
  const [width, setWidth] = useState(900)
  const [tip, setTip] = useState<{ x: number; y: number; title: string; text: string } | null>(null)

  useEffect(() => {
    if (!box.current) return
    const ro = new ResizeObserver(([e]) => setWidth(Math.max(480, e.contentRect.width)))
    ro.observe(box.current)
    return () => ro.disconnect()
  }, [])

  const labelW = 170, valueW = 70, rowH = 30
  const plotW = width - labelW - valueW
  const height = data.length * rowH + 24
  const max = Math.max(1, ...data.map((t) => SERIES.reduce((a, s) => a + t[s.key], 0)))
  const step = (max > 600 * 3600 ? 100 : max > 100 * 3600 ? 20 : max > 20 * 3600 ? 5 : 1) * 3600
  const ticks = Array.from({ length: Math.floor(max / step) + 1 }, (_, i) => i * step)

  return (
    <div ref={box} className="relative px-4 pt-4 pb-2">
      <svg width={width} height={height} role="img" aria-label="Horas por colaborador en el período" className="block overflow-visible">
        {ticks.map((v) => {
          const x = labelW + (v / max) * plotW
          return (
            <g key={v}>
              <line x1={x} x2={x} y1={0} y2={height - 18} stroke="#EEF1F5" />
              <text x={x} y={height - 4} textAnchor="middle" className="fill-subtle font-mono text-[11px]">{Math.round(v / 3600)} h</text>
            </g>
          )
        })}
        {data.map((t, i) => {
          const y = i * rowH + 6
          let x = labelW
          return (
            <g key={t.worker.id}>
              <text x={labelW - 10} y={y + 13} textAnchor="end" className="fill-ink text-[12.5px]">
                {t.worker.lastNames.split(' ')[0]}, {t.worker.firstNames}
              </text>
              {SERIES.map((s, si) => {
                const w = (t[s.key] / max) * plotW
                if (w <= 0) return null
                const gap = x > labelW ? 2 : 0
                const rect = (
                  <rect
                    key={s.key}
                    x={x + gap}
                    y={y}
                    width={Math.max(1, w - gap)}
                    height={18}
                    rx={si === 0 ? 4 : 2}
                    className={s.cls}
                    onMouseMove={(e) => setTip({ x: e.clientX, y: e.clientY, title: `${t.worker.lastNames}, ${t.worker.firstNames}`, text: `${s.label}: ${hours(t[s.key])} h` })}
                    onMouseLeave={() => setTip(null)}
                  />
                )
                x += w
                return rect
              })}
              <text x={x + 8} y={y + 13} className="fill-muted font-mono text-[12px]">{hours(t.worked)} h</text>
            </g>
          )
        })}
      </svg>
      <div className="flex flex-wrap gap-3.5 pt-1 pb-2 text-help text-muted">
        {SERIES.map((s) => (
          <span key={s.key} className="inline-flex items-center gap-1.5"><i className={`inline-block h-2 w-3.5 rounded-[2px] ${s.swatch}`} />{s.label}</span>
        ))}
      </div>
      {tip && (
        <div className="pointer-events-none fixed z-40 rounded-control bg-primary-900 px-2.5 py-2 text-help text-white shadow-pop" style={{ left: tip.x + 14, top: tip.y + 12 }}>
          <b className="block">{tip.title}</b>
          {tip.text}
        </div>
      )}
    </div>
  )
}
