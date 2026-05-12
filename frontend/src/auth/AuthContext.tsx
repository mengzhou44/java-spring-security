import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react'
import { API } from '../config'

export type MeResponse =
  | { authenticated: false }
  | {
      authenticated: true
      name: string | null
      email: string | null
      picture: string | null
      subject: string
    }

type AuthContextValue = {
  me: MeResponse | null
  loading: boolean
  error: string | null
  refreshMe: () => Promise<void>
  logout: () => Promise<void>
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [me, setMe] = useState<MeResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const refreshMe = useCallback(async () => {
    setError(null)
    try {
      const res = await fetch(`${API}/me`, { credentials: 'include' })
      if (res.status === 401) {
        setMe({ authenticated: false })
        return
      }
      if (!res.ok) {
        setError(`HTTP ${res.status}`)
        return
      }
      const data = (await res.json()) as MeResponse
      setMe(data)
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Request failed')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    void refreshMe()
  }, [refreshMe])

  const logout = useCallback(async () => {
    setError(null)
    try {
      await fetch(`${API}/logout`, { method: 'POST', credentials: 'include' })
      await refreshMe()
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Logout failed')
    }
  }, [refreshMe])

  const value = useMemo(
    () => ({ me, loading, error, refreshMe, logout }),
    [me, loading, error, refreshMe, logout],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider')
  }
  return ctx
}
