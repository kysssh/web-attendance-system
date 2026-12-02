/** Perfiles de la interfaz (ADR-0004). Ocultar un botón no reemplaza la validación del backend. */

export type Role = 'admin' | 'rrhh' | 'colab'
export type ViewId =
  | 'asistencia'
  | 'colaboradores'
  | 'justificaciones'
  | 'politicas'
  | 'reporte'
  | 'mis-horas'
  | 'mis-justificaciones'

export interface RoleInfo {
  label: string
  space: string
  /** Colaborador de ejemplo que representa a quien inicia sesión con este perfil. */
  personId: string
  section: string
  nav: { id: ViewId; label: string }[]
}

export const ROLES: Record<Role, RoleInfo> = {
  admin: {
    label: 'Administrador',
    space: 'Sistema de gestión',
    personId: 'TRB-0002',
    section: 'Gestión',
    nav: [
      { id: 'asistencia', label: 'Asistencia del día' },
      { id: 'colaboradores', label: 'Laboradores' },
      { id: 'justificaciones', label: 'Justificaciones' },
      { id: 'politicas', label: 'Horarios y políticas' },
      { id: 'reporte', label: 'Reporte' },
    ],
  },
  rrhh: {
    label: 'RR.HH.',
    space: 'Sistema de gestión',
    personId: 'TRB-0001',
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
    personId: 'TRB-0004',
    section: 'Mi cuenta',
    nav: [
      { id: 'mis-horas', label: 'Mis horas' },
      { id: 'mis-justificaciones', label: 'Mis justificaciones' },
    ],
  },
}

export const canEdit = (role: Role) => role === 'admin'
