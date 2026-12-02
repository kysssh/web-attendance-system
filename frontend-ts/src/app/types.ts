import type { ReactNode } from 'react'
import type { Role } from '../lib/roles'

/** Lo que recibe cada vista desde la aplicación. */
export interface PageProps {
  role: Role
  /** Colaborador cuya cuenta personal se muestra en Mi cuenta. */
  personId: string
  roleSwitch: ReactNode
}
