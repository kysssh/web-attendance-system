import type { ReactNode } from 'react'
import type { Role } from '../lib/roles'

/** Lo que recibe cada vista desde la aplicación. */
export interface PageProps {
  role: Role
  /** Ficha vinculada a la cuenta que inició sesión ('' si no tiene). Es la que se muestra en Mi cuenta. */
  personId: string
  /** Espacio a la derecha de la cabecera (antes, el selector "Ver como"). */
  roleSwitch?: ReactNode
}
