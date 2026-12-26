import { useAuthStore } from './authStore'
import { API_BASE_URL } from './apiConfig'

export class ApiError extends Error {
  readonly status: number

  constructor(message: string, status: number) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

interface ApiProblem {
  detail?: string
  message?: string
  title?: string
}

async function request<T>(
  path: string,
  init: RequestInit,
  retryUnauthorized: boolean,
  allowEmptyResponse = false,
): Promise<T> {
  const headers = new Headers(init.headers)
  const token = useAuthStore.getState().accessToken
  if (token) headers.set('Authorization', `Bearer ${token}`)
  if (init.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...init,
    headers,
    credentials: 'include',
  })

  if (response.status === 401 && retryUnauthorized && token) {
    await useAuthStore.getState().refresh()
    if (useAuthStore.getState().accessToken) {
      return request<T>(path, init, false)
    }
  }

  if (!response.ok) {
    const problem = await response.json().catch(() => null) as ApiProblem | null
    throw new ApiError(
      problem?.detail ?? problem?.message ?? problem?.title ?? `Request failed (${response.status}).`,
      response.status,
    )
  }

  if (response.status === 204) return undefined as T
  if (
    allowEmptyResponse
    && !response.headers.get('Content-Type')?.toLowerCase().includes('application/json')
  ) {
    return undefined as T
  }
  return response.json() as Promise<T>
}

export function apiGet<T>(path: string) {
  return request<T>(path, { method: 'GET' }, true)
}

export function apiPost<T>(path: string, body: unknown) {
  return request<T>(path, {
    method: 'POST',
    body: JSON.stringify(body),
  }, true)
}

export function apiPostEmpty(path: string, body: unknown) {
  return request<void>(path, {
    method: 'POST',
    body: JSON.stringify(body),
  }, true, true)
}

export function apiPut<T>(path: string, body: unknown) {
  return request<T>(path, {
    method: 'PUT',
    body: JSON.stringify(body),
  }, true)
}

export function apiDelete(path: string) {
  return request<void>(path, { method: 'DELETE' }, true)
}
