import type { UserAccount } from '../types/api'

/** Contraseña de todas las cuentas de prueba. Solo existe en modo prototipo. */
export const DEMO_PASSWORD = 'Asistencia2026'

/** Una cuenta por persona: el rol da los permisos, la ficha (workerId) da "Mi cuenta". */
export const ACCOUNTS: UserAccount[] = [
  { id: 'U-01', username: 'admin', role: 'ADMINISTRATOR', active: true, workerId: 'TRB-0002', createdAt: '2026-11-01T08:00:00Z' },
  { id: 'U-02', username: 'cquispe', role: 'HUMAN_RESOURCES', active: true, workerId: 'TRB-0001', createdAt: '2026-11-01T08:10:00Z' },
  { id: 'U-03', username: 'aperez', role: 'WORKER', active: true, workerId: 'TRB-0003', createdAt: '2026-11-02T09:00:00Z' },
  { id: 'U-04', username: 'jsalazar', role: 'WORKER', active: true, workerId: 'TRB-0004', createdAt: '2026-11-02T09:05:00Z' },
  { id: 'U-05', username: 'pcondori', role: 'WORKER', active: true, workerId: 'TRB-0005', createdAt: '2026-11-02T09:07:00Z' },
  { id: 'U-06', username: 'soporte', role: 'ADMINISTRATOR', active: true, workerId: null, createdAt: '2026-11-03T10:00:00Z' },
  { id: 'U-07', username: 'rgutierrez', role: 'WORKER', active: false, workerId: 'TRB-0007', createdAt: '2026-11-02T09:20:00Z' },
]

/** Cuentas que el login de prueba ofrece para entrar con un clic. */
export const DEMO_LOGINS = [
  { username: 'admin', label: 'Administrador', note: 'Gestión completa y Mi cuenta' },
  { username: 'cquispe', label: 'RR.HH.', note: 'Solo consulta y Mi cuenta' },
  { username: 'jsalazar', label: 'Colaborador', note: 'Solo Mi cuenta' },
  { username: 'soporte', label: 'Administrador sin ficha', note: 'Gestión, sin Mi cuenta' },
]
