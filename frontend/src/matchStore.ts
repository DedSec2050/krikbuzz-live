import { create } from 'zustand'
import { apiGet, apiPost, ApiError } from './api'
import { useAuthStore } from './authStore'
import { WEBSOCKET_URL } from './apiConfig'

export interface InningsScore {
  id: string
  inningsNumber: number
  battingTeam: string
  bowlingTeam: string
  status: string
  totalRuns: number
  wickets: number
  legalBalls: number
  overs: string
  runRate: number
}

export interface MatchSummary {
  id: string
  homeTeam: string
  awayTeam: string
  venue: string
  status: string
  currentInnings: number
  lastBallSeq: number
  innings: InningsScore[]
}

export interface BallEvent {
  type: 'ball'
  id: string
  matchId: string
  seq: number
  inningsId: string
  over: number
  striker: string
  nonStriker: string
  bowler: string
  runsOffBat: number
  extras: number
  totalRuns: number
  deliveryType: string
  legalDelivery: boolean
  wicketType: string | null
  dismissedBatter: string | null
  createdAt: string
}

export interface WicketNotice {
  id: string
  batter: string
  wicketType: string
  over: number
}

export interface ChatMessage {
  id: string
  matchId: string
  userId: string
  userName: string
  text: string
  createdAt: string
  localOnly?: boolean
}

export interface Commentary {
  id: string
  matchId: string
  ballId: string
  sequence: number
  over: number
  text: string
  createdAt: string
}

export interface LeaderboardEntry {
  rank: number
  userId: string
  name: string
  totalPoints: number
  predictionsScored: number
}

interface BallsResponse {
  balls: BallEvent[]
}

interface ChatHistoryResponse {
  messages: ChatMessage[]
}

interface LeaderboardResponse {
  leaderboard: LeaderboardEntry[]
}

interface CommentaryStatusResponse {
  available: boolean
  mode: 'ai' | 'template'
}

interface MatchStore {
  matches: MatchSummary[]
  activeMatch: MatchSummary | null
  balls: BallEvent[]
  wicketNotice: WicketNotice | null
  chatMessages: ChatMessage[]
  commentary: Commentary[]
  commentaryServiceAvailable: boolean | null
  commentaryMode: 'ai' | 'template' | null
  leaderboard: LeaderboardEntry[]
  loading: boolean
  socketStatus: 'offline' | 'connecting' | 'live' | 'reconnecting'
  error: string | null
  chatError: string | null
  chatBlockedUntil: number | null
  chatBlockedUserId: string | null
  chatCooldownSeconds: number
  predictionError: string | null
  askError: string | null
  askAnswer: string | null
  dismissWicketNotice: (id: string) => void
  loadMatchCentre: () => Promise<void>
  refreshCommentaryStatus: () => Promise<void>
  refreshMatchList: () => Promise<void>
  disconnect: () => void
  sendChat: (text: string) => Promise<void>
  submitPrediction: (innings: number, over: number, bucket: string) => Promise<void>
  askMatch: (question: string) => Promise<void>
}

let socket: WebSocket | null = null
let socketMatchId: string | null = null
let reconnectTimer: ReturnType<typeof setTimeout> | undefined
let reconnectAttempt = 0
let requestedDisconnect = false
let replayRequest: Promise<void> | null = null
const vulgarAttemptCounts = new Map<string, number>()
const vulgarAttemptLimit = 3
const chatCooldownMs = 60_000

const vulgarPatterns = [
  /\b(?:behen|bhen)\s*ch[oou]d(?:i|a|e)?\b/gi,
  /\b(?:maa|madar|mader|maadar)\s*ch[oou]d(?:i|a|e)?\b/gi,
  /\bch[uoo]t(?:iya|iye|ia|i|iyo)?\b/gi,
  /\b(?:gaand|gand)(?:u|oo|e|ey)?\b/gi,
  /\bbhadw(?:a|e|i)\b/gi,
  /\bbhosd(?:i|a)(?:\s*ke)?\b/gi,
  /\b(?:randi|harami|haraami)\b/gi,
  /\b(?:lodu|lawda|lawde|lauda|laude)\b/gi,
  /(?<![\u0900-\u097F])(?:बहन[\s._-]*चोद|बहन[\s._-]*चूत|भेन[\s._-]*चोद)(?![\u0900-\u097F])/g,
  /(?<![\u0900-\u097F])(?:मादर[\s._-]*चोद|मदर[\s._-]*चोद)(?![\u0900-\u097F])/g,
  /(?<![\u0900-\u097F])(?:चूतिया|चूतिये|चूत)(?![\u0900-\u097F])/g,
  /(?<![\u0900-\u097F])(?:गांडू|गांड)(?![\u0900-\u097F])/g,
  /(?<![\u0900-\u097F])(?:भड़वा|भड़वे|भोसड़ी[\s._-]*के?|भोसडी[\s._-]*के?)(?![\u0900-\u097F])/g,
  /(?<![\u0900-\u097F])(?:रंडी|हरामी|लौड़ा|लौड़े|लंड)(?![\u0900-\u097F])/g,
  /\bmotherfuck(?:er|ers|ing|ed|s)?\b/gi,
  /\bfuck(?:er|ers|ing|ed|s)?\b/gi,
  /\bshit(?:ty|s)?\b/gi,
  /\bbitch(?:es)?\b/gi,
  /\bbastard(?:s)?\b/gi,
  /\basshole(?:s)?\b/gi,
  /\bass\b/gi,
  /\bcunt(?:s)?\b/gi,
  /\bdick(?:head|heads|s)?\b/gi,
  /\bcock(?:s)?\b/gi,
  /\barse(?:hole)?\b/gi,
  /\bwhore(?:s)?\b/gi,
  /\bslut(?:s)?\b/gi,
  /\bprick(?:s)?\b/gi,
  /\btwat\b/gi,
  /\bwanker\b/gi,
  /\bbollocks\b/gi,
  /\bpiss(?:ed|ing)?\b/gi,
  /\bwtf\b/gi,
  /\bcrap\b/gi,
  /\bdamn(?:ed)?\b/gi,
]

function maskVulgarChat(text: string): string | null {
  let detected = false
  let maskedText = text

  for (const pattern of vulgarPatterns) {
    pattern.lastIndex = 0
    maskedText = maskedText.replace(pattern, () => {
      detected = true
      return '****'
    })
  }

  return detected ? maskedText : null
}

function showBlockedChat(maskedText: string) {
  const { activeMatch, chatMessages } = useMatchStore.getState()
  if (!activeMatch) return

  const user = useAuthStore.getState().user
  const userId = user?.id ?? 'anonymous'
  const attempts = (vulgarAttemptCounts.get(userId) ?? 0) + 1
  const cooldownStarted = attempts > vulgarAttemptLimit
  vulgarAttemptCounts.set(userId, cooldownStarted ? 0 : attempts)
  const blockedUntil = cooldownStarted ? Date.now() + chatCooldownMs : null
  const blockedMessage: ChatMessage = {
    id: `blocked-${Date.now()}-${Math.random().toString(36).slice(2)}`,
    matchId: activeMatch.id,
    userId,
    userName: user?.name ?? 'You',
    text: maskedText,
    createdAt: new Date().toISOString(),
    localOnly: true,
  }

  useMatchStore.setState({
    chatMessages: [...chatMessages, blockedMessage].slice(-100),
    chatError: cooldownStarted
      ? 'Chat paused for 1 minute after repeated inappropriate messages.'
      : 'Inappropriate language was detected. Your message is masked and was not sent or saved.',
    ...(cooldownStarted
      ? {
          chatBlockedUntil: blockedUntil,
          chatBlockedUserId: userId,
          chatCooldownSeconds: Math.ceil(chatCooldownMs / 1000),
        }
      : {}),
  })
}

function updateMatchWithBall(match: MatchSummary, ball: BallEvent): MatchSummary {
  const innings = match.innings.map((score) => {
    if (score.id !== ball.inningsId) return score

    const legalBalls = score.legalBalls + (ball.legalDelivery ? 1 : 0)
    const totalRuns = score.totalRuns + ball.totalRuns
    const wickets = score.wickets + (ball.wicketType ? 1 : 0)
    const overs = `${Math.floor(legalBalls / 6)}.${legalBalls % 6}`
    const completedOvers = legalBalls / 6

    return {
      ...score,
      legalBalls,
      totalRuns,
      wickets,
      overs,
      runRate: completedOvers > 0 ? totalRuns / completedOvers : 0,
    }
  })

  return {
    ...match,
    lastBallSeq: Math.max(match.lastBallSeq, ball.seq),
    currentInnings: Math.max(match.currentInnings, innings.find((score) => score.id === ball.inningsId)?.inningsNumber ?? 0),
    innings,
  }
}

function applyBall(ball: BallEvent) {
  const { activeMatch, balls } = useMatchStore.getState()
  if (!activeMatch || activeMatch.id !== ball.matchId || ball.seq <= activeMatch.lastBallSeq) return

  if (ball.seq !== activeMatch.lastBallSeq + 1) {
    void recoverBallGap(activeMatch.id, activeMatch.lastBallSeq)
    return
  }

  useMatchStore.setState({
    activeMatch: updateMatchWithBall(activeMatch, ball),
    matches: useMatchStore.getState().matches.map((match) => (
      match.id === ball.matchId ? updateMatchWithBall(match, ball) : match
    )),
    balls: [...balls, ball].slice(-40),
    ...(ball.wicketType
      ? {
          wicketNotice: {
            id: `${ball.matchId}:${ball.seq}`,
            batter: ball.dismissedBatter ?? ball.striker,
            wicketType: ball.wicketType.replaceAll('_', ' '),
            over: ball.over,
          },
        }
      : {}),
  })
}

async function recoverBallGap(matchId: string, since: number) {
  if (replayRequest) return replayRequest
  replayRequest = apiGet<BallsResponse>(`/matches/${matchId}/balls?since=${since}`)
    .then(({ balls }) => {
      balls.forEach(applyBall)
    })
    .catch((error: unknown) => {
      useMatchStore.setState({
        error: error instanceof Error ? error.message : 'Could not replay missed deliveries.',
      })
    })
    .finally(() => {
      replayRequest = null
    })
  return replayRequest
}

function addIncomingMessage(raw: string) {
  try {
    const message = JSON.parse(raw) as
      | BallEvent
      | { type: 'chat'; message: ChatMessage }
      | { type: 'commentary'; commentary: Commentary }

    if (message.type === 'ball') {
      applyBall(message)
    } else if (message.type === 'chat') {
      const current = useMatchStore.getState().chatMessages
      if (!current.some((item) => item.id === message.message.id)) {
        useMatchStore.setState({
          chatMessages: [...current, message.message].slice(-100),
        })
      }
    } else if (message.type === 'commentary') {
      const current = useMatchStore.getState().commentary
      if (!current.some((item) => item.id === message.commentary.id)) {
        useMatchStore.setState({
          commentary: [...current, message.commentary].slice(-40),
        })
      }
    }
  } catch {
    useMatchStore.setState({ error: 'The live feed sent an unreadable message.' })
  }
}

function connectMatch(matchId: string, since: number) {
  const token = useAuthStore.getState().accessToken
  if (!token || requestedDisconnect) return

  socketMatchId = matchId
  useMatchStore.setState({
    socketStatus: reconnectAttempt === 0 ? 'connecting' : 'reconnecting',
  })

  const url = new URL(WEBSOCKET_URL)
  url.searchParams.set('matchId', matchId)
  url.searchParams.set('since', String(since))

  try {
    socket = new WebSocket(url, ['krikbuzz', `bearer.${token}`])
  } catch {
    scheduleReconnect(matchId)
    return
  }

  const currentSocket = socket
  currentSocket.onopen = () => {
    reconnectAttempt = 0
    useMatchStore.setState({ socketStatus: 'live' })
  }
  currentSocket.onmessage = (event) => {
    if (typeof event.data === 'string') addIncomingMessage(event.data)
  }
  currentSocket.onerror = () => {
    useMatchStore.setState({ socketStatus: 'reconnecting' })
  }
  currentSocket.onclose = () => {
    if (socket === currentSocket) socket = null
    if (!requestedDisconnect && socketMatchId === matchId) scheduleReconnect(matchId)
  }
}

function scheduleReconnect(matchId: string) {
  if (requestedDisconnect || reconnectTimer) return
  useMatchStore.setState({ socketStatus: 'reconnecting' })
  const delay = Math.min(1000 * (2 ** reconnectAttempt), 30_000)
  reconnectAttempt += 1
  reconnectTimer = setTimeout(() => {
    reconnectTimer = undefined
    const match = useMatchStore.getState().activeMatch
    if (match?.id === matchId) connectMatch(matchId, match.lastBallSeq)
  }, delay)
}

function disconnectSocket() {
  requestedDisconnect = true
  socketMatchId = null
  reconnectAttempt = 0
  if (reconnectTimer) clearTimeout(reconnectTimer)
  reconnectTimer = undefined
  if (socket) {
    socket.onclose = null
    socket.close(1000, 'Client disconnected')
    socket = null
  }
  useMatchStore.setState({ socketStatus: 'offline' })
}

export const useMatchStore = create<MatchStore>((set) => ({
  matches: [],
  activeMatch: null,
  balls: [],
  wicketNotice: null,
  chatMessages: [],
  commentary: [],
  commentaryServiceAvailable: null,
  commentaryMode: null,
  leaderboard: [],
  loading: false,
  socketStatus: 'offline',
  error: null,
  chatError: null,
  chatBlockedUntil: null,
  chatBlockedUserId: null,
  chatCooldownSeconds: 0,
  predictionError: null,
  askError: null,
  askAnswer: null,
  dismissWicketNotice: (id) => set((state) => (
    state.wicketNotice?.id === id ? { wicketNotice: null } : state
  )),
  loadMatchCentre: async () => {
    set({ loading: true, error: null })
    try {
      const matches = await apiGet<MatchSummary[]>('/matches')
      const activeMatch = matches.find((match) => match.status === 'LIVE') ?? null
      if (!activeMatch) {
        disconnectSocket()
        set({
          matches,
          activeMatch: null,
          balls: [],
          chatMessages: [],
          commentary: [],
          leaderboard: [],
          loading: false,
        })
        return
      }

      const previousMatchId = useMatchStore.getState().activeMatch?.id
      if (previousMatchId !== activeMatch.id) disconnectSocket()

      const since = Math.max(0, activeMatch.lastBallSeq - 24)
      const [ballResult, chatResult, leaderboardResult] = await Promise.allSettled([
        apiGet<BallsResponse>(`/matches/${activeMatch.id}/balls?since=${since}`),
        apiGet<ChatHistoryResponse>(`/matches/${activeMatch.id}/chat`),
        apiGet<LeaderboardResponse>(`/matches/${activeMatch.id}/leaderboard`),
      ])
      const initialBalls = ballResult.status === 'fulfilled' ? ballResult.value.balls : []
      const replayedLastSeq = initialBalls.reduce(
        (latest, ball) => Math.max(latest, ball.seq),
        activeMatch.lastBallSeq,
      )
      const currentMatch = initialBalls.reduce(
        (latestMatch, ball) => ball.seq > latestMatch.lastBallSeq
          ? updateMatchWithBall(latestMatch, ball)
          : latestMatch,
        activeMatch,
      )

      requestedDisconnect = false
      set({
        matches: matches.map((match) => (
          match.id === currentMatch.id ? currentMatch : match
        )),
        activeMatch: currentMatch,
        balls: initialBalls.slice(-40),
        chatMessages: chatResult.status === 'fulfilled' ? chatResult.value.messages.slice(-100) : [],
        commentary: previousMatchId === currentMatch.id
          ? useMatchStore.getState().commentary
          : [],
        leaderboard: leaderboardResult.status === 'fulfilled' ? leaderboardResult.value.leaderboard : [],
        loading: false,
        error: ballResult.status === 'rejected'
          ? ballResult.reason instanceof Error ? ballResult.reason.message : 'Could not load recent deliveries.'
          : null,
        chatError: chatResult.status === 'rejected'
          ? chatResult.reason instanceof Error ? chatResult.reason.message : 'Could not load chat history.'
          : null,
        predictionError: leaderboardResult.status === 'rejected'
          ? leaderboardResult.reason instanceof Error ? leaderboardResult.reason.message : 'Could not load the leaderboard.'
          : null,
      })
      if (socketMatchId !== activeMatch.id || !socket || socket.readyState > WebSocket.OPEN) {
        disconnectSocket()
        requestedDisconnect = false
        connectMatch(activeMatch.id, replayedLastSeq)
      }
    } catch (error) {
      set({
        loading: false,
        error: error instanceof Error ? error.message : 'Could not load the live match.',
      })
    }
  },
  refreshCommentaryStatus: async () => {
    try {
      const status = await apiGet<CommentaryStatusResponse>('/ai/commentary/status')
      set({
        commentaryServiceAvailable: status.available,
        commentaryMode: status.mode,
      })
    } catch {
      set({ commentaryServiceAvailable: false, commentaryMode: null })
    }
  },
  refreshMatchList: async () => {
    const currentState = useMatchStore.getState()
    if (currentState.loading) return

    try {
      const serverMatches = await apiGet<MatchSummary[]>('/matches')
      const latestState = useMatchStore.getState()
      const latestMatches = serverMatches.map((serverMatch) => {
        const currentMatch = latestState.matches.find((match) => match.id === serverMatch.id)
        if (!currentMatch || currentMatch.lastBallSeq <= serverMatch.lastBallSeq) return serverMatch
        return {
          ...serverMatch,
          currentInnings: currentMatch.currentInnings,
          lastBallSeq: currentMatch.lastBallSeq,
          innings: currentMatch.innings,
        }
      })
      const nextActiveMatch = latestMatches.find((match) => match.status === 'LIVE') ?? null

      if (nextActiveMatch?.id !== latestState.activeMatch?.id) {
        await useMatchStore.getState().loadMatchCentre()
        return
      }

      set({
        matches: latestMatches,
        activeMatch: nextActiveMatch,
        error: null,
      })
    } catch (error) {
      set({
        error: error instanceof Error ? error.message : 'Could not refresh the match list.',
      })
    }
  },
  disconnect: disconnectSocket,
  sendChat: async (text) => {
    const userId = useAuthStore.getState().user?.id ?? 'anonymous'
    const { chatBlockedUntil, chatBlockedUserId } = useMatchStore.getState()
    if (chatBlockedUserId === userId && chatBlockedUntil && Date.now() < chatBlockedUntil) {
      const remainingSeconds = Math.ceil((chatBlockedUntil - Date.now()) / 1000)
      set({
        chatError: `Chat is paused. Try again in ${remainingSeconds} seconds.`,
        chatCooldownSeconds: remainingSeconds,
      })
      return
    }

    if (chatBlockedUserId === userId && chatBlockedUntil) {
      set({
        chatBlockedUntil: null,
        chatBlockedUserId: null,
        chatCooldownSeconds: 0,
      })
    }
    set({ chatError: null })
    const match = useMatchStore.getState().activeMatch
    if (!match) throw new Error('No active match is available.')

    const maskedText = maskVulgarChat(text)
    if (maskedText !== null) {
      showBlockedChat(maskedText)
      return
    }

    try {
      const message = await apiPost<ChatMessage>(`/matches/${match.id}/chat`, { text })
      const current = useMatchStore.getState().chatMessages
      if (!current.some((item) => item.id === message.id)) {
        set({ chatMessages: [...current, message].slice(-100) })
      }
    } catch (error) {
      if (error instanceof ApiError && error.status === 422) {
        showBlockedChat('****')
        return
      }

      const message = error instanceof Error ? error.message : 'Could not send your message.'
      set({ chatError: message })
      throw error
    }
  },
  submitPrediction: async (innings, over, bucket) => {
    set({ predictionError: null })
    const match = useMatchStore.getState().activeMatch
    if (!match) throw new Error('No active match is available.')
    try {
      await apiPost(`/matches/${match.id}/predictions`, { innings, over, bucket })
      const result = await apiGet<LeaderboardResponse>(`/matches/${match.id}/leaderboard`)
      set({ leaderboard: result.leaderboard })
    } catch (error) {
      const message = error instanceof ApiError && error.status === 409
        ? error.message
        : error instanceof Error ? error.message : 'Could not submit your prediction.'
      set({ predictionError: message })
      throw error
    }
  },
  askMatch: async (question) => {
    set({ askError: null, askAnswer: null })
    const match = useMatchStore.getState().activeMatch
    if (!match) throw new Error('No active match is available.')
    try {
      const result = await apiPost<{ answer: string }>(
        `/matches/${match.id}/ask`,
        { question },
      )
      set({ askAnswer: result.answer })
    } catch (error) {
      const message = error instanceof Error ? error.message : 'Could not ask about this match.'
      set({ askError: message })
      throw error
    }
  },
}))
