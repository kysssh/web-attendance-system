import { createContext, useContext } from 'react'
import type { Session } from '../types/api'

/** Modo prototipo: sin backend, con cuentas de prueba. Se apaga con VITE_USE_MOCKS=false. */
export const USE_MOCKS = import.meta.env.VITE_USE_MOCKS !== 'false'

export interface AuthState {
  session: Session | null
  signIn: (username: string, password: string) => Promise<void>
  signOut: (notice?: string) => void
  /** Mensaje para la pantalla de login tras un cierre de sesión forzado. */
  notice: string
}

export const AuthContext = createContext<AuthState | null>(null)

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth debe usarse dentro de AuthProvider')
  return ctx
}

/** Mensajes de error del login. El backend responde 401 igual para clave errada y cuenta desactivada. */
export function loginError(status: number) {
  if (status === 401) return 'Usuario o contraseña incorrectos, o la cuenta está desactivada.'
  if (status === 429) return 'Demasiados intentos seguidos. Espera unos minutos y vuelve a intentarlo.'
  if (status === 408) return 'El servidor no respondió a tiempo. Puede estar activándose; vuelve a intentarlo en un minuto.'
  if (status === 0) return 'No se pudo conectar con el servidor. Revisa tu conexión e inténtalo otra vez.'
  return 'No se pudo iniciar sesión. Inténtalo otra vez en unos minutos.'
}
