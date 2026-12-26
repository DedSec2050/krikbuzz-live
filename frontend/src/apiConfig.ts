const DEFAULT_API_URL = import.meta.env.PROD
  ? 'https://krikbuzz-backend.200630.xyz/api'
  : 'http://localhost:8080/api'

const DEFAULT_WEBSOCKET_URL = import.meta.env.PROD
  ? 'wss://krikbuzz-backend.200630.xyz/ws'
  : 'ws://localhost:8080/ws'

export const API_BASE_URL = (
  import.meta.env.VITE_API_URL ?? DEFAULT_API_URL
).replace(/\/$/, '')

export const WEBSOCKET_URL = (
  import.meta.env.VITE_WS_URL ?? DEFAULT_WEBSOCKET_URL
).replace(/\/$/, '')
