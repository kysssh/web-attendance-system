export const categories = {
  ADMINISTRATIVE: 'Administrativo',
  TEACHER: 'Docente',
  LABORER: 'Obrero',
};

export function timeLabel(time) {
  return time?.slice(0, 5) || '—';
}

export function markLabel(mark) {
  if (!mark) return '—';
  const [date, time] = mark.split('T');
  if (!time) return mark;
  return date.split('-').reverse().join('/') + ' · ' + time.split('.')[0];
}

export function durationLabel(seconds) {
  if (seconds == null) return 'Pendiente';
  const hours = Math.floor(seconds / 3600);
  const minutes = Math.floor((seconds % 3600) / 60);
  const remainder = seconds % 60;
  return [hours && hours + ' h', (minutes || !seconds) && minutes + ' min', remainder && remainder + ' s']
    .filter(Boolean).join(' ');
}

export function statusLabel(status) {
  return {
    BELOW_THRESHOLD: 'Por debajo del umbral',
    PENDING_APPROVAL: 'Pendiente de aprobación',
    PROVISIONAL: 'Provisional',
    APPLIED: 'Aplicado',
    PROVISIONAL_PARTIAL: 'Jornada parcial · Provisional',
    PROVISIONAL_REMAINDER: 'Descuento restante · Provisional',
    ALREADY_APPLIED: 'Ya descontado en el día',
  }[status] ?? null;
}

export function overtimePolicyLabel(policy) {
  return {
    EXCESS: 'Excedente del umbral',
    FULL: 'Tramo completo',
    ACTA: 'Criterio del acta',
  }[policy] ?? null;
}
