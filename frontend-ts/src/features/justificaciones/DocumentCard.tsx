import { Button } from '../../components/ui/Button'

export function DocumentCard({ fileName, sentAt, onView }: { fileName: string; sentAt: string; onView?: () => void }) {
  return (
    <div className="flex items-center gap-2.5 rounded-control border border-dashed border-primary-200 bg-primary-50 px-3 py-2.5">
      <span className="grid h-10 w-[34px] place-items-center rounded-[4px] border border-border bg-surface font-mono text-[10px] font-bold text-error-700">
        {fileName.split('.').pop()?.toUpperCase()}
      </span>
      <div className="min-w-0 flex-1">
        <b className="block truncate text-label">{fileName}</b>
        <span className="text-help text-muted">Enviado {sentAt}</span>
      </div>
      {onView && <Button size="sm" onClick={onView}>Ver</Button>}
    </div>
  )
}
