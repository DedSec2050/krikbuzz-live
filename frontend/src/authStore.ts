import { create } from 'zustand'
import { API_BASE_URL } from './apiConfig'

export interface AuthUser {
  id: string
  name: string
  email: string
  role: 'FAN' | 'ADMIN'
}

interface AuthResponse {
  token: string
  user: AuthUser
}

interface AuthState {
  accessToken: string | null
  user: AuthUser | null
  authError: string | null
  login: (email: string, password: string) => Promise<void>
  register: (name: string, email: string, password: string) => Promise<void>
  refresh: () => Promise<void>
  logout: () => Promise<void>
}

class AuthApiError extends Error {
  readonly status: number

  constructor(message: string, status: number) {
    super(message)
    this.name = 'AuthApiError'
    this.status = status
  }
}

let refreshTimer: ReturnType<typeof setTimeout> | undefined
let refreshInFlight: Promise<void> | null = null

function getTokenExpiry(token: string) {
  try {
    const payload = token.split('.')[1]
    if (!payload) return Date.now() + 14 * 60 * 1000
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/')
    const parsed = JSON.parse(atob(base64)) as { exp?: number }
    return typeof parsed.exp === 'number'
      ? parsed.exp * 1000
      : Date.now() + 14 * 60 * 1000
  } catch {
    return Date.now() + 14 * 60 * 1000
  }
}

function scheduleRefresh(token: string) {
  if (refreshTimer) clearTimeout(refreshTimer)
  const delay = Math.max(1000, getTokenExpiry(token) - Date.now() - 60_000)
  refreshTimer = setTimeout(() => {
    void useAuthStore.getState().refresh().catch((error: unknown) => {
      useAuthStore.setState({
        authError: error instanceof Error
          ? error.message
          : 'Your session could not be renewed. Please sign in again.',
      })
    })
  }, delay)
}

function clearSession() {
  if (refreshTimer) clearTimeout(refreshTimer)
  refreshTimer = undefined
  useAuthStore.setState({ accessToken: null, user: null })
}

async function postAuth(path: string, body?: Record<string, string>) {
  const response = await fetch(`${API_BASE_URL}/auth/${path}`, {
    method: 'POST',
    headers: body ? { 'Content-Type': 'application/json' } : undefined,
    body: body ? JSON.stringify(body) : undefined,
    credentials: 'include',
  })

  if (!response.ok) {
    const problem = await response.json().catch(() => null) as {
      detail?: string
      message?: string
      title?: string
    } | null
    throw new AuthApiError(
      problem?.detail ?? problem?.message ?? problem?.title
        ?? `Authentication failed (${response.status}). Please try again.`,
      response.status,
    )
  }

  return response.json() as Promise<AuthResponse>
}

function setSession(session: AuthResponse) {
  if (!session.token || !session.user) {
    throw new Error('The authentication server returned an invalid session.')
  }
  useAuthStore.setState({
    accessToken: session.token,
    user: session.user,
    authError: null,
  })
  scheduleRefresh(session.token)
}

export const useAuthStore = create<AuthState>((set) => ({
  accessToken: null,
  user: null,
  authError: null,
  login: async (email, password) => {
    set({ authError: null })
    const session = await postAuth('login', { email, password })
    setSession(session)
  },
  register: async (name, email, password) => {
    set({ authError: null })
    const session = await postAuth('signup', { name, email, password })
    setSession(session)
  },
  refresh: async () => {
    if (refreshInFlight) return refreshInFlight
    refreshInFlight = (async () => {
      try {
        const session = await postAuth('refresh')
        setSession(session)
      } catch (error) {
        const hadSession = Boolean(useAuthStore.getState().user)
        clearSession()
        if (error instanceof AuthApiError && (error.status === 401 || error.status === 403)) {
          if (hadSession) set({ authError: 'Your session expired. Please sign in again.' })
          return
        }
        set({
          authError: error instanceof Error
            ? error.message
            : 'Your session could not be renewed.',
        })
        throw error
      } finally {
        refreshInFlight = null
      }
    })()
    return refreshInFlight
  },
  logout: async () => {
    set({ authError: null })
    try {
      const response = await fetch(`${API_BASE_URL}/auth/logout`, {
        method: 'POST',
        credentials: 'include',
      })
      if (!response.ok) {
        set({ authError: `Signed out here, but the server could not end the session (${response.status}).` })
      }
    } catch {
      set({ authError: 'Signed out here, but the server could not be reached to end the session.' })
    } finally {
      clearSession()
    }
  },
}))
