/** Perfiles de la interfaz (ADR-0004). Ocultar un botón no reemplaza la validación del backend. */
import type { UserRole } from '../types/api'

export type Role = 'admin' | 'rrhh' | 'colab'
export type ViewId =
  | 'asistencia'
  | 'colaboradores'
  | 'justificaciones'
  | 'politicas'
  | 'reporte'
  | 'mis-horas'
  | 'mis-justificaciones'
  | 'cuentas'

export interface RoleInfo {
  label: string
  space: string
  section: string
  nav: { id: ViewId; label: string }[]
}

export const ROLES: Record<Role, RoleInfo> = {
  admin: {
    label: 'Administrador',
    space: 'Sistema de gestión',
    section: 'Gestión',
    nav: [
      { id: 'asistencia', label: 'Asistencia del día' },
      { id: 'colaboradores', label: 'Laboradores' },
      { id: 'justificaciones', label: 'Justificaciones' },
      { id: 'politicas', label: 'Horarios y políticas' },
      { id: 'reporte', label: 'Reporte' },
      { id: 'cuentas', label: 'Cuentas de acceso' },
    ],
  },
  rrhh: {
    label: 'RR.HH.',
    space: 'Sistema de gestión',
    section: 'Gestión (solo consulta)',
    nav: [
      { id: 'asistencia', label: 'Asistencia del día' },
      { id: 'colaboradores', label: 'Laboradores' },
      { id: 'justificaciones', label: 'Justificaciones' },
      { id: 'reporte', label: 'Reporte' },
    ],
  },
  colab: {
    label: 'Colaborador',
    space: 'Mi cuenta',
    section: 'Mi cuenta',
    nav: [
      { id: 'mis-horas', label: 'Mis horas' },
      { id: 'mis-justificaciones', label: 'Mis justificaciones' },
    ],
  },
}

export const canEdit = (role: Role) => role === 'admin'

/** El rol de la cuenta (backend) define la zona de gestión; WORKER entra directo a Mi cuenta. */
export const roleOf = (r: UserRole): Role => (r === 'ADMINISTRATOR' ? 'admin' : r === 'HUMAN_RESOURCES' ? 'rrhh' : 'colab')

export const ROLE_LABEL: Record<UserRole, string> = {
  ADMINISTRATOR: 'Administrador',
  HUMAN_RESOURCES: 'RR.HH.',
  WORKER: 'Colaborador',
}
