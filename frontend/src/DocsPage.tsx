import { useEffect, useMemo, useRef, useState } from 'react'
import {
  Activity,
  ArrowRight,
  Bell,
  BookOpen,
  Check,
  ChevronRight,
  Code2,
  Copy,
  KeyRound,
  Layers3,
  Search,
  ShieldCheck,
  Sparkles,
  Terminal,
  Trophy,
  Waypoints,
  Zap,
} from 'lucide-react'
import type { LucideIcon } from 'lucide-react'
import { API_BASE_URL } from './apiConfig'
import { useAuthStore } from './authStore'
import './DocsPage.css'

type Endpoint = {
  id: string
  method: 'GET' | 'POST' | 'PUT' | 'DELETE'
  path: string
  title: string
  description: string
  access: string
  success: string
  returns: string
  requestExample?: string
  requestNote?: string
  errors: string[]
}

type EndpointGroup = {
  id: string
  title: string
  description: string
  endpoints: Endpoint[]
}

const endpointGroups: EndpointGroup[] = [
  {
    id: 'health',
    title: 'Health',
    description: 'Check whether the backend is responding.',
    endpoints: [
      {
        id: 'health-check',
        method: 'GET',
        path: '/api/health',
        title: 'Check API health',
        description: 'Returns a small liveness payload and does not require authentication.',
        access: 'Public',
        success: '200 OK',
        returns: '`{ "status": "ok" }`.',
        errors: [],
      },
    ],
  },
  {
    id: 'authentication',
    title: 'Authentication',
    description: 'Create a fan account and manage access and refresh tokens.',
    endpoints: [
      {
        id: 'signup',
        method: 'POST',
        path: '/api/auth/signup',
        title: 'Create an account',
        description: 'Registers a new fan and starts an authenticated session. The response includes a short-lived access token; the refresh token is set in an HTTP-only cookie.',
        access: 'Public',
        success: '201 Created',
        returns: '`token` and `user` (`id`, `name`, `email`, `role`). Sets the `krikbuzz_refresh` cookie.',
        requestExample: '{\n  "email": "fan@example.com",\n  "password": "secure-pass-123",\n  "name": "Alex Fan"\n}',
        requestNote: 'Email must be valid; name is 2–100 characters; password is at least 8 characters and no more than 72 UTF-8 bytes.',
        errors: ['400 — Request validation failed.', '409 — An account already exists for this email.'],
      },
      {
        id: 'login',
        method: 'POST',
        path: '/api/auth/login',
        title: 'Sign in',
        description: 'Verifies account credentials and issues a new access token and refresh cookie.',
        access: 'Public',
        success: '200 OK',
        returns: '`token` and `user` (`id`, `name`, `email`, `role`). Sets the `krikbuzz_refresh` cookie.',
        requestExample: '{\n  "email": "fan@example.com",\n  "password": "secure-pass-123"\n}',
        errors: ['400 — Request validation failed.', '401 — Email or password is incorrect.'],
      },
      {
        id: 'refresh',
        method: 'POST',
        path: '/api/auth/refresh',
        title: 'Refresh a session',
        description: 'Exchanges the refresh cookie for a new access token and rotated refresh cookie. The previous refresh token is revoked.',
        access: 'Refresh cookie',
        success: '200 OK',
        returns: '`token` and `user`; replaces the `krikbuzz_refresh` cookie.',
        requestNote: 'Send the `krikbuzz_refresh` cookie issued during signup or login. No JSON body is needed.',
        errors: ['401 — Refresh cookie is missing, expired, invalid, or revoked.'],
      },
      {
        id: 'logout',
        method: 'POST',
        path: '/api/auth/logout',
        title: 'Sign out',
        description: 'Revokes the refresh token when present and clears the refresh cookie. Safe to call when the client has no cookie.',
        access: 'Public',
        success: '204 No Content',
        returns: 'No response body. Clears the `krikbuzz_refresh` cookie.',
        requestNote: 'Send the `krikbuzz_refresh` cookie if one is stored. No JSON body is needed.',
        errors: [],
      },
    ],
  },
  {
    id: 'matches',
    title: 'Matches & live scores',
    description: 'Read match scorecards, delivery history, and paged AI commentary.',
    endpoints: [
      {
        id: 'list-matches',
        method: 'GET',
        path: '/api/matches',
        title: 'List matches',
        description: 'Returns matches from newest to oldest, including current innings score summaries.',
        access: 'Signed-in users',
        success: '200 OK',
        returns: 'A JSON array of matches with team names, venue, status, latest ball sequence, and innings score details. An empty array means no matches are available.',
        errors: ['401 — A valid access token is required.'],
      },
      {
        id: 'match-balls',
        method: 'GET',
        path: '/api/matches/{id}/balls',
        title: 'Get ball events',
        description: 'Returns recorded deliveries after a sequence cursor, in ascending sequence order. The cursor is exclusive.',
        access: 'Signed-in users',
        success: '200 OK',
        returns: '`{ "balls": [...] }`. Each ball includes batter and bowler names, runs, extras, delivery type, wicket type, and sequence.',
        requestNote: 'Optional query: `since` (integer, minimum 0; defaults to `0`). The response only contains balls whose sequence is greater than `since`.',
        errors: ['400 — The sequence cursor is negative.', '401 — A valid access token is required.', '404 — Match was not found.'],
      },
      {
        id: 'match-commentary',
        method: 'GET',
        path: '/api/matches/{id}/commentary',
        title: 'Get AI commentary',
        description: 'Returns commentary after a ball-sequence cursor. Use `nextSince` as the next cursor when `hasMore` is true.',
        access: 'Signed-in users',
        success: '200 OK',
        returns: '`commentaries`, `nextSince`, and `hasMore`. Commentary entries include their ball sequence, over, text, provider, and creation time.',
        requestNote: 'Optional query: `since` (minimum 0, default `0`) and `limit` (1–100, default `50`).',
        errors: ['400 — Negative cursor or limit outside 1–100.', '401 — A valid access token is required.', '404 — Match was not found.'],
      },
      {
        id: 'commentary-status',
        method: 'GET',
        path: '/api/ai/commentary/status',
        title: 'Check commentary availability',
        description: 'Reports whether commentary is available and identifies whether the configured mode uses AI or built-in templates.',
        access: 'Signed-in users',
        success: '200 OK',
        returns: '`available` indicates whether commentary is enabled and usable; `mode` is either `ai` or `template`.',
        errors: ['401 — A valid access token is required.'],
      },
    ],
  },
  {
    id: 'notifications',
    title: 'Push notifications',
    description: 'Register browser subscriptions and manage per-match wicket alerts. Use HTTPS (or localhost), grant notification permission, and configure app.web-push.enabled=true, the VAPID key pair, subject, and frontend URL on the backend.',
    endpoints: [
      {
        id: 'vapid-public-key',
        method: 'GET',
        path: '/api/notifications/vapid-public-key',
        title: 'Get the Web Push public key',
        description: 'Returns the application server key used by the browser Push API. The backend must have Web Push configured before this route can return a key.',
        access: 'Signed-in users',
        success: '200 OK',
        returns: '`{ "publicKey": "<base64url-encoded VAPID key>" }`.',
        errors: ['401 — A valid access token is required.', '503 — Web Push is not configured on the backend.'],
      },
      {
        id: 'register-push-subscription',
        method: 'POST',
        path: '/api/notifications/push-subscriptions',
        title: 'Register this browser',
        description: 'Associates a browser Push API subscription with the signed-in user so the server can send wicket alerts to this device.',
        access: 'Signed-in users',
        success: '201 Created',
        returns: 'No response body. The endpoint and encryption keys are stored for the authenticated user.',
        requestExample: '{\n  "endpoint": "https://push-service.example/subscription/…",\n  "keys": {\n    "p256dh": "<subscription public key>",\n    "auth": "<auth secret>"\n  }\n}',
        requestNote: 'Use the `endpoint`, `p256dh`, and `auth` values from `PushSubscription.toJSON()`. The endpoint must use HTTPS.',
        errors: ['400 — Endpoint or subscription keys are invalid.', '401 — A valid access token is required.', '409 — This endpoint is already registered to another user.'],
      },
      {
        id: 'delete-push-subscription',
        method: 'DELETE',
        path: '/api/notifications/push-subscriptions',
        title: 'Remove this browser',
        description: 'Removes the matching subscription belonging to the authenticated user. Clients should also call `unsubscribe()` on the browser subscription.',
        access: 'Signed-in users',
        success: '204 No Content',
        returns: 'No response body.',
        requestNote: 'Required query parameter: `endpoint` (the subscription endpoint; URL-encode it).',
        errors: ['400 — The endpoint query parameter is missing.', '401 — A valid access token is required.'],
      },
      {
        id: 'update-match-notification-preference',
        method: 'PUT',
        path: '/api/matches/{matchId}/notifications',
        title: 'Set match wicket alerts',
        description: 'Creates or updates the signed-in user’s wicket-alert preference for one match. No read endpoint is currently available; clients should retain the last selected value.',
        access: 'Signed-in users',
        success: '200 OK',
        returns: '`{ "matchId": "<uuid>", "wicketsEnabled": true }`.',
        requestExample: '{\n  "wicketsEnabled": true\n}',
        requestNote: '`wicketsEnabled` is required. Set it to `false` to stop creating wicket deliveries for this match.',
        errors: ['400 — `wicketsEnabled` is missing or invalid.', '401 — A valid access token is required.', '404 — Match was not found.'],
      },
    ],
  },
  {
    id: 'predictions',
    title: 'Predictions & leaderboard',
    description: 'Let fans predict an over’s runs and see scored standings.',
    endpoints: [
      {
        id: 'submit-prediction',
        method: 'POST',
        path: '/api/matches/{matchId}/predictions',
        title: 'Submit an over prediction',
        description: 'Submits one runs-bucket prediction for the next eligible over in an innings. Any delivery locks that over, including a wide or no-ball.',
        access: 'Fan role',
        success: '201 Created',
        returns: 'A prediction with match and innings IDs, over, selected bucket, status, points, and creation time.',
        requestExample: '{\n  "innings": 1,\n  "over": 1,\n  "bucket": "6-10"\n}',
        requestNote: '`innings` must be 1 or 2; `over` must be the next eligible over; `bucket` must be `0-5`, `6-10`, or `11+`.',
        errors: ['400 — Invalid fields or unsupported bucket.', '401/403 — Sign-in required; fan role required.', '404 — Match, innings, or user not found.', '409 — Over is locked, prediction already exists, or predictions are closed.'],
      },
      {
        id: 'leaderboard',
        method: 'GET',
        path: '/api/matches/{matchId}/leaderboard',
        title: 'Get the match leaderboard',
        description: 'Returns ranked users and scored prediction totals for one match.',
        access: 'Fan or admin role',
        success: '200 OK',
        returns: '`matchId` and a `leaderboard` array. Each entry contains rank, user ID, display name, total points, and number of scored predictions.',
        errors: ['401/403 — Sign-in required; fan or admin role required.', '404 — Match was not found.'],
      },
    ],
  },
  {
    id: 'chat',
    title: 'Match chat',
    description: 'Read match-room history and send moderated fan messages.',
    endpoints: [
      {
        id: 'chat-history',
        method: 'GET',
        path: '/api/matches/{matchId}/chat',
        title: 'Get chat history',
        description: 'Returns up to 100 messages ordered by creation time for the match.',
        access: 'Fan or admin role',
        success: '200 OK',
        returns: '`matchId` and `messages`; each message includes its author, text, and creation time.',
        errors: ['401/403 — Sign-in required; fan or admin role required.', '404 — Match was not found.'],
      },
      {
        id: 'send-chat',
        method: 'POST',
        path: '/api/matches/{matchId}/chat',
        title: 'Send a chat message',
        description: 'Trims and moderates the message before saving it to the match room. Chat is rate-limited per user and match.',
        access: 'Fan role',
        success: '201 Created',
        returns: 'The saved chat message, including message ID, match ID, author, text, and creation time.',
        requestExample: '{\n  "text": "Great shot!"\n}',
        requestNote: '`text` must not be blank and may contain at most 2,000 characters. The rate limiter allows a burst of five messages and replenishes one token every two seconds.',
        errors: ['400 — Blank or overlong message.', '401/403 — Sign-in required; fan role required.', '404 — Match or user not found.', '422 — Message rejected by moderation.', '429 — Rate limit exceeded.', '503 — Rate limiter unavailable.'],
      },
    ],
  },
  {
    id: 'assistant',
    title: 'Match assistant',
    description: 'Ask a question grounded in the selected match’s available data.',
    endpoints: [
      {
        id: 'ask-match',
        method: 'POST',
        path: '/api/matches/{matchId}/ask',
        title: 'Ask about a match',
        description: 'Answers a question using the selected match context. Answers with unverified numbers are not returned as factual results.',
        access: 'Fan or admin role',
        success: '200 OK',
        returns: '`{ "answer": "..." }`. When the AI provider is unavailable or cannot verify an answer, the API returns a fallback answer with HTTP 200.',
        requestExample: '{\n  "question": "How many runs has the home team scored?"\n}',
        requestNote: '`question` must not be blank and may contain at most 500 characters.',
        errors: ['400 — Blank or overlong question.', '401/403 — Sign-in required; fan or admin role required.', '404 — Match was not found.'],
      },
    ],
  },
]

const features: {
  title: string
  description: string
  groupId: string
  icon: LucideIcon
  tone: string
}[] = [
  {
    title: 'Live scorecards',
    description: 'Follow innings totals, run rates, and ball-by-ball deliveries.',
    groupId: 'matches',
    icon: Activity,
    tone: 'lime',
  },
  {
    title: 'Fan predictions',
    description: 'Predict runs for an upcoming over and climb the leaderboard.',
    groupId: 'predictions',
    icon: Trophy,
    tone: 'gold',
  },
  {
    title: 'Matchday chat',
    description: 'Share the moment in moderated, rate-limited match rooms.',
    groupId: 'chat',
    icon: Waypoints,
    tone: 'blue',
  },
  {
    title: 'Wicket push alerts',
    description: 'Subscribe a browser and choose which matches send wicket notifications.',
    groupId: 'notifications',
    icon: Bell,
    tone: 'violet',
  },
  {
    title: 'AI match assistant',
    description: 'Ask match-specific questions and get grounded answers.',
    groupId: 'assistant',
    icon: Sparkles,
    tone: 'violet',
  },
]

const API_ORIGIN = API_BASE_URL.replace(/\/api$/, '')
const WEBSOCKET_BASE_URL = API_ORIGIN
  .replace(/^https:/, 'wss:')
  .replace(/^http:/, 'ws:')
  + '/ws'
const quickStart = `curl -H "Authorization: Bearer <access-token>" \\
  ${API_ORIGIN}/api/matches`

function CodeBlock({ code, label }: { code: string; label: string }) {
  const [copyMessage, setCopyMessage] = useState('')

  async function copyCode() {
    if (!navigator.clipboard) {
      setCopyMessage('Clipboard unavailable; select and copy the code.')
      return
    }

    try {
      await navigator.clipboard.writeText(code)
      setCopyMessage('Copied')
    } catch {
      setCopyMessage('Copy failed; select and copy the code.')
    }
  }

  return (
    <div className="docs-code-block">
      <div className="docs-code-top">
        <span><Terminal size={13} /> {label}</span>
        <button type="button" onClick={() => { void copyCode() }} aria-label={`Copy ${label}`}>
          {copyMessage === 'Copied' ? <Check size={13} /> : <Copy size={13} />}
          {copyMessage || 'Copy'}
        </button>
      </div>
      <pre><code>{code}</code></pre>
    </div>
  )
}

function EndpointCard({ endpoint }: { endpoint: Endpoint }) {
  return (
    <article className="docs-endpoint" id={endpoint.id}>
      <div className="docs-endpoint-top">
        <div className="docs-endpoint-route">
          <span className={`docs-method method-${endpoint.method.toLowerCase()}`}>{endpoint.method}</span>
          <code>{endpoint.path}</code>
        </div>
        <span className="docs-access"><ShieldCheck size={12} /> {endpoint.access}</span>
      </div>
      <div className="docs-endpoint-body">
        <div className="docs-endpoint-intro">
          <h3>{endpoint.title}</h3>
          <p>{endpoint.description}</p>
        </div>
        <div className="docs-contract-grid">
          <section className="docs-contract">
            <h4>Request</h4>
            {endpoint.requestExample
              ? <CodeBlock code={endpoint.requestExample} label="application/json" />
              : <p>{endpoint.requestNote ?? 'No request body. Include the match UUID in the path when required.'}</p>}
            {endpoint.requestExample && endpoint.requestNote && <p className="docs-contract-note">{endpoint.requestNote}</p>}
          </section>
          <section className="docs-contract">
            <h4>Successful response <span className="docs-status">{endpoint.success}</span></h4>
            <p>{endpoint.returns}</p>
            {endpoint.errors.length > 0 && (
              <div className="docs-errors">
                <h5>Other responses</h5>
                <ul>{endpoint.errors.map((error) => <li key={error}>{error}</li>)}</ul>
              </div>
            )}
          </section>
        </div>
      </div>
    </article>
  )
}

function DocsPage() {
  const user = useAuthStore((state) => state.user)
  const [search, setSearch] = useState('')
  const searchInputRef = useRef<HTMLInputElement>(null)
  const normalizedSearch = search.trim().toLowerCase()

  useEffect(() => {
    if (user) return

    void useAuthStore.getState().refresh().catch((error: unknown) => {
      useAuthStore.setState({
        authError: error instanceof Error
          ? error.message
          : 'Your session could not be restored.',
      })
    })
  }, [user])

  const filteredGroups = useMemo(() => endpointGroups.map((group) => {
    const groupMatches = `${group.title} ${group.description}`.toLowerCase().includes(normalizedSearch)
    const endpoints = normalizedSearch && !groupMatches
      ? group.endpoints.filter((endpoint) => (
        `${endpoint.title} ${endpoint.path} ${endpoint.description} ${endpoint.method}`.toLowerCase().includes(normalizedSearch)
      ))
      : group.endpoints
    return { ...group, endpoints }
  }).filter((group) => group.endpoints.length > 0), [normalizedSearch])

  useEffect(() => {
    const previousTitle = document.title
    document.title = 'API docs — Krikbuzz'
    return () => { document.title = previousTitle }
  }, [])

  useEffect(() => {
    function focusSearch(event: KeyboardEvent) {
      const target = event.target
      if (
        event.key === '/'
        && !(target instanceof HTMLElement && (
          target.isContentEditable
          || target.tagName === 'INPUT'
          || target.tagName === 'TEXTAREA'
        ))
      ) {
        event.preventDefault()
        searchInputRef.current?.focus()
      }
    }

    document.addEventListener('keydown', focusSearch)
    return () => document.removeEventListener('keydown', focusSearch)
  }, [])

  function scrollTo(id: string) {
    document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }

  return (
    <div className="docs-page">
      <div className="docs-topbar">
        <div className="docs-topbar-inner">
          <a className="docs-brand" href="#/" aria-label="Krikbuzz home">
            <span className="docs-brand-mark"><BookOpen size={17} /></span>
            <span>krik<span>buzz</span><small>DEVELOPER DOCS</small></span>
          </a>
          <div className="docs-topbar-links">
            <span className="docs-version"><i /> API v1</span>
            <a href="https://github.com/DedSec2050/krikbuzz-live" target="_blank" rel="noreferrer">Repository <ArrowRight size={13} /></a>
            {user
              ? <a href="#/match-centre">Match centre</a>
              : <a className="docs-signin" href="#/login">Sign in</a>}
          </div>
        </div>
      </div>

      <div className="docs-shell">
        <aside className="docs-sidebar" aria-label="Documentation navigation">
          <div className="docs-search-wrap">
            <Search size={15} />
            <input
              ref={searchInputRef}
              aria-label="Search API documentation"
              placeholder="Search endpoints…"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />
            <kbd>/</kbd>
          </div>
          <nav className="docs-side-nav">
            <span className="docs-nav-label">GET STARTED</span>
            <button type="button" onClick={() => scrollTo('docs-overview')}><BookOpen size={15} /> Overview</button>
            <button type="button" onClick={() => scrollTo('quick-start')}><Terminal size={15} /> Quick start</button>
            <button type="button" onClick={() => scrollTo('features')}><Zap size={15} /> Features</button>
            <button type="button" onClick={() => scrollTo('authentication-guide')}><ShieldCheck size={15} /> Authentication</button>
            <span className="docs-nav-label docs-endpoint-nav-label">API REFERENCE <span>{endpointGroups.reduce((total, group) => total + group.endpoints.length, 0)}</span></span>
            {endpointGroups.map((group) => (
              <button key={group.id} type="button" onClick={() => scrollTo(group.id)}>
                <ChevronRight size={14} /> {group.title}
              </button>
            ))}
            <button type="button" onClick={() => scrollTo('websocket')}><Waypoints size={15} /> Live WebSocket</button>
          </nav>
          <div className="docs-sidebar-help">
            <span className="docs-help-icon"><Code2 size={15} /></span>
            <strong>Building something?</strong>
            <p>Explore the API and bring your cricket ideas to life.</p>
            <a href="https://github.com/DedSec2050/krikbuzz-live" target="_blank" rel="noreferrer">View project <ArrowRight size={13} /></a>
          </div>
        </aside>

        <main className="docs-main">
          <nav className="docs-breadcrumbs" aria-label="Breadcrumb">
            <a href="#/">Home</a><ChevronRight size={13} /><a href="/docs">Developer</a><ChevronRight size={13} /><span>API reference</span>
          </nav>

          <section id="docs-overview" className="docs-hero">
            <div className="docs-hero-copy">
              <span className="docs-eyebrow"><span /> DEVELOPER RESOURCES</span>
              <h1>Build for the<br /><em>love of the game.</em></h1>
              <p>Everything you need to connect with live cricket: scores, matchday conversations, fan predictions, and match-aware AI.</p>
              <div className="docs-hero-actions">
                <button type="button" className="docs-primary-button" onClick={() => scrollTo('quick-start')}>Get started <ArrowRight size={15} /></button>
                <button type="button" className="docs-secondary-button" onClick={() => scrollTo('matches')}>Browse endpoints <ChevronRight size={15} /></button>
              </div>
            </div>
            <div className="docs-hero-visual" aria-hidden="true">
              <div className="docs-hero-orbit docs-orbit-one" />
              <div className="docs-hero-orbit docs-orbit-two" />
              <div className="docs-hero-ball">🏏</div>
              <div className="docs-hero-terminal"><span><i /><i /><i /></span><code>GET /api/matches</code><b>200 OK</b><small>Every ball. In real time.</small></div>
              <span className="docs-hero-stamp">CRICKET<br />MEETS CODE</span>
            </div>
            <div className="docs-hero-meta">
              <span><Code2 size={14} /> REST API</span>
              <span><ShieldCheck size={14} /> JWT AUTH</span>
              <span><Activity size={14} /> LIVE EVENTS</span>
              <span className="docs-meta-openapi">OPENAPI 3.1</span>
            </div>
          </section>

          <section id="quick-start" className="docs-section docs-quick-start">
            <div className="docs-section-heading">
              <span className="docs-section-kicker">01 / QUICK START</span>
              <h2>Make your first call.</h2>
              <p>The API is served by the backend on port 8080 by default. Protected routes need a bearer access token.</p>
            </div>
            <div className="docs-quick-panel">
              <div className="docs-base-url"><span>BASE URL</span><code>{API_ORIGIN}</code><span className="docs-local-badge">LOCAL DEFAULT</span></div>
              <CodeBlock code={quickStart} label="cURL" />
              <div className="docs-tip"><Sparkles size={15} /><p>Use <code>POST /api/auth/login</code> to get an access token, then include it as <code>Authorization: Bearer &lt;token&gt;</code> on protected requests.</p></div>
            </div>
          </section>

          <section id="features" className="docs-section">
            <div className="docs-section-heading">
              <span className="docs-section-kicker">02 / WHAT YOU CAN BUILD</span>
              <h2>One API. Every part of matchday.</h2>
              <p>Compose a fan experience around live data and shared moments.</p>
            </div>
            <div className="docs-feature-grid">
              {features.map(({ title, description, groupId, icon: Icon, tone }) => (
                <button type="button" key={title} className="docs-feature-card" onClick={() => scrollTo(groupId)}>
                  <span className={`docs-feature-icon tone-${tone}`}><Icon size={18} /></span>
                  <strong>{title}</strong>
                  <p>{description}</p>
                  <span className="docs-feature-link">Explore endpoints <ArrowRight size={13} /></span>
                </button>
              ))}
            </div>
          </section>

          <section id="authentication-guide" className="docs-section docs-auth-guide">
            <div className="docs-section-heading">
              <span className="docs-section-kicker">03 / ACCESS & SECURITY</span>
              <h2>Authentication, made clear.</h2>
              <p>Access tokens protect match data and fan actions. Refresh tokens stay in an HTTP-only cookie.</p>
            </div>
            <div className="docs-auth-grid">
              <article className="docs-auth-card">
                <span className="docs-auth-icon"><KeyRound size={17} /></span>
                <div><h3>Access token</h3><p>Sign up or log in to receive a JWT. Send it in the <code>Authorization</code> header as a bearer token.</p></div>
                <code className="docs-inline-example">Authorization: Bearer eyJ…</code>
              </article>
              <article className="docs-auth-card">
                <span className="docs-auth-icon cookie-icon"><ShieldCheck size={17} /></span>
                <div><h3>Refresh cookie</h3><p>The API sets <code>krikbuzz_refresh</code> as an HTTP-only, SameSite=Lax cookie scoped to <code>/api/auth</code>.</p></div>
                <code className="docs-inline-example">POST /api/auth/refresh</code>
              </article>
            </div>
            <div className="docs-role-note"><ShieldCheck size={15} /><p><strong>Role-based access:</strong> fans can post chat and predictions; fans and admins can view leaderboards and ask the match assistant. Read endpoints require a valid access token unless marked public.</p></div>
          </section>

          <section className="docs-section docs-reference-section">
            <div className="docs-reference-heading">
              <div>
                <span className="docs-section-kicker">04 / API REFERENCE</span>
                <h2>Endpoints</h2>
                <p>Every route, request, response, and common error in one place.</p>
              </div>
              <label className="docs-inline-search"><Search size={14} /><input value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Filter endpoints" aria-label="Filter endpoints" /></label>
            </div>
            <div className="docs-endpoint-count">{filteredGroups.reduce((total, group) => total + group.endpoints.length, 0)} ENDPOINTS</div>
            {filteredGroups.length === 0 && (
              <div className="docs-empty-search"><Search size={18} /><strong>No matching endpoints</strong><span>Try a route such as “/api/matches” or a feature such as “chat”.</span></div>
            )}
            {filteredGroups.map((group) => (
              <section className="docs-endpoint-group" id={group.id} key={group.id}>
                <div className="docs-group-heading"><span><Layers3 size={15} /></span><div><h3>{group.title}</h3><p>{group.description}</p></div></div>
                {group.endpoints.map((endpoint) => <EndpointCard endpoint={endpoint} key={endpoint.id} />)}
              </section>
            ))}
          </section>

          <section id="websocket" className="docs-section docs-websocket-section">
            <div className="docs-section-heading">
              <span className="docs-section-kicker">05 / REAL-TIME STREAM</span>
              <h2>Stay connected to every ball.</h2>
              <p>The WebSocket feed replays missed events after your cursor, then streams new match activity.</p>
            </div>
            <div className="docs-websocket-card">
              <div className="docs-ws-heading"><span><Waypoints size={17} /></span><div><h3>Match event stream</h3><p>WebSocket · authenticated · match-scoped</p></div><b>WS</b></div>
              <CodeBlock
                code={`${WEBSOCKET_BASE_URL}?matchId=<match-uuid>&since=0&commentarySince=0`}
                label="Connection URL"
              />
              <div className="docs-ws-details">
                <div><strong>Required</strong><p><code>matchId</code> — UUID of the match to follow.</p></div>
                <div><strong>Optional cursors</strong><p><code>since</code> and <code>commentarySince</code> — sequence cursors, each defaults to <code>0</code>.</p></div>
                <div><strong>Browser auth</strong><p>Pass <code>bearer.&lt;access-token&gt;</code> and the <code>krikbuzz</code> WebSocket subprotocol.</p></div>
              </div>
              <div className="docs-event-types">
                <span><i className="event-ball" /> Ball · <code>{'{"type":"ball", ...}'}</code></span>
                <span><i className="event-commentary" /> Commentary · <code>{'{"type":"commentary","commentary":{...}}'}</code></span>
                <span><i className="event-chat" /> Chat · <code>{'{"type":"chat","message":{...}}'}</code></span>
              </div>
            </div>
          </section>

          <div className="docs-bottom-cta">
            <span><BookOpen size={17} /></span>
            <div><strong>Ready to get in the game?</strong><p>Start with match data, then build something fans will love.</p></div>
            <button type="button" onClick={() => scrollTo('quick-start')}>Back to quick start <ArrowRight size={14} /></button>
          </div>

          <footer className="docs-footer">
            <a href="#/">Krikbuzz <span>·</span> For the love of the game</a>
            <span>API reference · v1</span>
            <a href="https://github.com/DedSec2050/krikbuzz-live" target="_blank" rel="noreferrer">Source repository <ArrowRight size={12} /></a>
          </footer>
        </main>
      </div>
    </div>
  )
}

export default DocsPage
