import { AlertCircle, Check, Clock3, X } from 'lucide-react';

export function Brand() {
  return <div className="brand">
    <span className="brand-symbol" aria-hidden="true"><Clock3 size={22} strokeWidth={2.35} /></span>
    <span>Control de<br />asistencia</span>
  </div>;
}

export function Notice({ children, kind = 'error' }) {
  if (!children) return null;
  const Icon = kind === 'success' ? Check : AlertCircle;
  return <div className={'notice notice-' + kind} role={kind === 'error' ? 'alert' : 'status'}>
    <Icon size={18} aria-hidden="true" />
    <div>{children}</div>
  </div>;
}

export function PageTitle({ title, description, children }) {
  return <div className="page-title">
    <div>
      <h1>{title}</h1>
      {description && <p>{description}</p>}
    </div>
    {children}
  </div>;
}

export function EmptyState({ icon: Icon, title, children }) {
  return <div className="empty-state">
    <span className="empty-icon"><Icon size={23} aria-hidden="true" /></span>
    <strong>{title}</strong>
    {children && <p>{children}</p>}
  </div>;
}

export function DialogClose({ onClose }) {
  return <button type="button" className="icon-button" aria-label="Cerrar detalle" onClick={onClose}>
    <X size={20} aria-hidden="true" />
  </button>;
}
