import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react'
import { ApiError, apiClient } from '../api/apiClient.js'
import * as authService from '../services/authService.js'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [session, setSession] = useState(null)
  const sessionRef = useRef(null)
  const nextSessionIdRef = useRef(0)

  const replaceSession = useCallback((nextSession) => {
    sessionRef.current = nextSession
    setSession(nextSession)
  }, [])

  const logout = useCallback(() => {
    replaceSession(null)
  }, [replaceSession])

  const logoutIfCurrentSession = useCallback((sessionId) => {
    if (sessionRef.current?.id === sessionId) {
      replaceSession(null)
    }
  }, [replaceSession])

  useEffect(() => {
    if (!session) {
      return undefined
    }

    const delay = Math.max(0, session.expiresAt - Date.now())
    const timerId = setTimeout(
      () => logoutIfCurrentSession(session.id),
      delay,
    )
    return () => clearTimeout(timerId)
  }, [session, logoutIfCurrentSession])

  useEffect(() => () => {
    sessionRef.current = null
  }, [])

  const login = useCallback(async (credentials) => {
    const response = await authService.login(credentials)
    if (
      !response
      || typeof response.id !== 'number'
      || typeof response.username !== 'string'
      || typeof response.email !== 'string'
      || typeof response.accessToken !== 'string'
      || !response.accessToken
      || response.tokenType !== 'Bearer'
      || typeof response.expiresIn !== 'number'
      || !Number.isFinite(response.expiresIn)
      || response.expiresIn <= 0
    ) {
      throw new ApiError('The server returned an invalid authentication response.', {
        kind: 'response',
      })
    }

    const nextSession = {
      id: ++nextSessionIdRef.current,
      user: {
        id: response.id,
        username: response.username,
        email: response.email,
      },
      accessToken: response.accessToken,
      expiresAt: Date.now() + response.expiresIn * 1000,
    }
    replaceSession(nextSession)
    return nextSession.user
  }, [replaceSession])

  const registerAccount = useCallback((credentials) => authService.register(credentials), [])

  const requestProtected = useCallback((path, options = {}) => {
    const currentSession = sessionRef.current
    if (!currentSession) {
      throw new ApiError('Please sign in to continue.', {
        status: 401,
        kind: 'unauthorized',
      })
    }
    if (Date.now() >= currentSession.expiresAt) {
      logoutIfCurrentSession(currentSession.id)
      throw new ApiError('Your session has expired. Please sign in again.', {
        status: 401,
        kind: 'unauthorized',
      })
    }

    return apiClient.request(path, {
      method: options.method,
      body: options.body,
      signal: options.signal,
      session: currentSession,
      onUnauthorized: logoutIfCurrentSession,
    })
  }, [logoutIfCurrentSession])

  const value = useMemo(() => ({
    user: session?.user ?? null,
    isAuthenticated: Boolean(session && Date.now() < session.expiresAt),
    login,
    register: registerAccount,
    logout,
    requestProtected,
  }), [session, login, registerAccount, logout, requestProtected])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider.')
  }
  return context
}
