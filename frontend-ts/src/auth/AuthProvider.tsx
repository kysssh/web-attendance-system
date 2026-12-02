import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { api, ApiError, clearCredentials, handleUnauthorized, setCredentials } from '../lib/api'
import { ACCOUNTS, DEMO_PASSWORD } from '../mocks/accounts'
import type { Session } from '../types/api'
import { AuthContext, loginError, USE_MOCKS } from './auth-context'

async function mockSession(username: string, password: string): Promise<Session> {
  await new Promise((r) => setTimeout(r, 350))
  const account = ACCOUNTS.find((a) => a.username === username)
  if (!account || !account.active || password !== DEMO_PASSWORD) throw new ApiError(401, 'No autenticado')
  return { id: account.id, username: account.username, role: account.role, workerId: account.workerId }
}

/** Guarda la sesión solo en memoria. Cerrar sesión = olvidar las credenciales. */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(null)
  const [notice, setNotice] = useState('')

  const signOut = useCallback((message = '') => {
    clearCredentials()
    setSession(null)
    setNotice(message)
  }, [])

  useEffect(() => {
    handleUnauthorized(() => signOut('Tu sesión terminó. Vuelve a ingresar.'))
    return () => handleUnauthorized(null)
  }, [signOut])

  const signIn = useCallback(async (username: string, password: string) => {
    setNotice('')
    try {
      if (USE_MOCKS) {
        setSession(await mockSession(username, password))
        return
      }
      setCredentials(username, password)
      setSession(await api.session())
    } catch (e) {
      clearCredentials()
      throw new Error(loginError(e instanceof ApiError ? e.status : -1), { cause: e })
    }
  }, [])

  const value = useMemo(() => ({ session, signIn, signOut, notice }), [session, signIn, signOut, notice])
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
