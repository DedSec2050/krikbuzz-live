export const API_BASE_URL = (
  import.meta.env.VITE_API_URL ?? 'http://localhost:8080/api'
).replace(/\/$/, '')

export const WEBSOCKET_URL = (
  import.meta.env.VITE_WS_URL ?? 'ws://localhost:8080/ws'
).replace(/\/$/, '')
