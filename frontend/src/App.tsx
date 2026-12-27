import { useEffect, useState, type FormEvent } from 'react'
import {
  ArrowDownRight,
  ArrowRight,
  ArrowUpRight,
  Activity,
  Check,
  ChevronDown,
  CircleDot,
  Eye,
  EyeOff,
  Menu,
  MessageCircle,
  Play,
  Send,
  ShieldCheck,
  Sparkles,
  Trophy,
  UserRound,
  X,
  Zap,
} from 'lucide-react'
import { useAuthStore } from './authStore'
import { useMatchStore, type MatchSummary } from './matchStore'
import { MatchWicketAlertControl, NotificationControl } from './NotificationControls'
import DocsPage from './DocsPage'
import './App.css'

const currentYear = new Date().getFullYear()

type Page = 'home' | 'login' | 'register' | 'match-centre' | 'docs'

function getPage(): Page {
  const hashRoute = window.location.hash.replace('#', '').split('?')[0]
  const route = hashRoute || window.location.pathname
  if (route === '/login') return 'login'
  if (route === '/register') return 'register'
  if (route === '/match-centre') return 'match-centre'
  if (route === '/docs') return 'docs'
  return 'home'
}

function usePage() {
  const [page, setPage] = useState<Page>(getPage)

  useEffect(() => {
    const updatePage = () => setPage(getPage())
    const handleRouteClick = (event: MouseEvent) => {
      if (!(event.target instanceof Element) || !event.target.closest('a[href^="#/"]')) return
      window.setTimeout(updatePage, 0)
    }

    window.addEventListener('hashchange', updatePage)
    document.addEventListener('click', handleRouteClick)
    return () => {
      window.removeEventListener('hashchange', updatePage)
      document.removeEventListener('click', handleRouteClick)
    }
  }, [])

  return page
}

function Brand({ light = false }: { light?: boolean }) {
  return (
    <a className={`brand ${light ? 'brand-light' : ''}`} href="#/" aria-label="Krikbuzz home">
      <span className="brand-mark"><CircleDot size={22} strokeWidth={2.5} /></span>
      <span>krik<span className="brand-accent">buzz</span></span>
    </a>
  )
}

function WicketEventTooltip() {
  const notice = useMatchStore((state) => state.wicketNotice)
  const dismiss = useMatchStore((state) => state.dismissWicketNotice)

  useEffect(() => {
    if (!notice) return
    const timeoutId = window.setTimeout(() => dismiss(notice.id), 2000)
    return () => window.clearTimeout(timeoutId)
  }, [notice, dismiss])

  if (!notice) return null

  return (
    <div key={notice.id} className="wicket-event-tooltip" role="status" aria-live="polite" aria-atomic="true">
      <span className="wicket-event-icon" aria-hidden="true"><CircleDot size={19} /></span>
      <span className="wicket-event-copy">
        <strong>WICKET!</strong>
        <span>{notice.batter} is out · {notice.wicketType} · Over {notice.over}</span>
      </span>
    </div>
  )
}

function Header() {
  const user = useAuthStore((state) => state.user)
  const logout = useAuthStore((state) => state.logout)
  const [menuOpen, setMenuOpen] = useState(false)

  return (
    <header className="site-header">
      <div className="header-inner">
        <Brand />
        <nav className={`main-nav ${menuOpen ? 'nav-open' : ''}`} aria-label="Main navigation">
          <a className="nav-link" href="#/">The game is on</a>
          {user ? (
            <a className="nav-link active" href="#/match-centre">Match centre <span className="live-dot" /></a>
          ) : (
            <>
              <a className="nav-link" href="#fixtures">Fixtures</a>
              <a className="nav-link" href="#stories">Stories</a>
            </>
          )}
          <a className="nav-link" href="/docs">API docs</a>
        </nav>
        <div className="header-actions">
          <NotificationControl />
          {user ? (
            <div className="signed-in">
              <span className="avatar"><UserRound size={17} /></span>
              <span className="signed-in-name">{user.name}</span>
              <span className="role-badge">{user.role}</span>
              <a className="header-login" href="#/match-centre">Match centre</a>
              <button className="text-button" onClick={() => { void logout() }}>Sign out</button>
            </div>
          ) : (
            <>
              <a className="header-login" href="#/login">Log in</a>
              <a className="button button-dark button-small" href="#/register">Join free <ArrowRight size={15} /></a>
            </>
          )}
        </div>
        <button className="menu-toggle icon-button" aria-label="Toggle navigation" onClick={() => setMenuOpen(!menuOpen)}>
          {menuOpen ? <X size={21} /> : <Menu size={21} />}
        </button>
      </div>
    </header>
  )
}

function useMatchListRefresh(enabled: boolean) {
  const refreshMatchList = useMatchStore((state) => state.refreshMatchList)

  useEffect(() => {
    if (!enabled) return

    let refreshing = false
    const refresh = () => {
      if (refreshing || document.visibilityState === 'hidden') return
      refreshing = true
      void refreshMatchList().finally(() => { refreshing = false })
    }
    const intervalId = window.setInterval(refresh, 15_000)
    document.addEventListener('visibilitychange', refresh)
    return () => {
      window.clearInterval(intervalId)
      document.removeEventListener('visibilitychange', refresh)
    }
  }, [enabled, refreshMatchList])
}

function teamScore(match: MatchSummary, team: string) {
  const innings = match.innings
    .filter((score) => score.battingTeam === team)
    .at(-1)
  return innings ? `${innings.totalRuns}/${innings.wickets}` : '—'
}

function MatchCard({ match }: { match: MatchSummary }) {
  const isLive = match.status === 'LIVE'
  const innings = match.innings.find((score) => score.inningsNumber === match.currentInnings)

  return (
    <article className="match-card">
      <div className="match-meta">
        <span className={`match-status ${isLive ? 'status-live' : 'status-next'}`}>
          {isLive && <i className="live-dot" />}
          {isLive ? `LIVE · INNINGS ${match.currentInnings || 1}` : match.status}
        </span>
        <span className="match-time">{innings ? `${innings.overs} OVERS` : match.venue}</span>
      </div>
      <div className="teams">
        <div className="team-row">
          <span className="team-flag">{match.homeTeam === 'India' ? '🇮🇳' : '🏏'}</span>
          <span className="team-name">{match.homeTeam}</span>
          <strong className="team-score">{teamScore(match, match.homeTeam)}</strong>
        </div>
        <div className="team-row">
          <span className="team-flag">{match.awayTeam === 'Australia' ? '🇦🇺' : '🏏'}</span>
          <span className="team-name">{match.awayTeam}</span>
          <strong className="team-score">{teamScore(match, match.awayTeam)}</strong>
        </div>
      </div>
      <p className="match-note">{match.venue} · {match.lastBallSeq} deliveries</p>
      <MatchWicketAlertControl matchId={match.id} />
    </article>
  )
}

function HomePage() {
  const [selectedTab, setSelectedTab] = useState('All matches')
  const hasSession = useAuthStore((state) => Boolean(state.accessToken))
  const authError = useAuthStore((state) => state.authError)
  const activeMatch = useMatchStore((state) => state.activeMatch)
  const matches = useMatchStore((state) => state.matches)
  const loadingMatches = useMatchStore((state) => state.loading)
  const matchError = useMatchStore((state) => state.error)
  const socketStatus = useMatchStore((state) => state.socketStatus)
  const loadMatchCentre = useMatchStore((state) => state.loadMatchCentre)
  const disconnect = useMatchStore((state) => state.disconnect)
  const tabs = ['All matches', 'International', 'T20 League', 'Women']

  useMatchListRefresh(hasSession)

  useEffect(() => {
    if (!hasSession) {
      void useAuthStore.getState().refresh().catch((error: unknown) => {
        useAuthStore.setState({
          authError: error instanceof Error ? error.message : 'Your session could not be restored.',
        })
      })
      return () => disconnect()
    }

    void loadMatchCentre()
    return () => disconnect()
  }, [hasSession, loadMatchCentre, disconnect])

  const currentInnings = activeMatch?.innings.find(
    (innings) => innings.inningsNumber === activeMatch.currentInnings,
  )

  return (
    <div className="home-page">
      <Header />
      {authError && <div className="session-notice" role="status">{authError}<button onClick={() => useAuthStore.setState({ authError: null })} aria-label="Dismiss notification"><X size={15} /></button></div>}
      <main>
        <section className="hero-section">
          <div className="hero-glow" />
          <div className="hero-content">
            <div className="eyebrow"><span className="eyebrow-icon"><Zap size={13} fill="currentColor" /></span> THE GAME, LIVE</div>
            <h1>Cricket is better<br />when it&apos;s <span>together.</span></h1>
            <p className="hero-copy">Every score. Every story. Every last-ball finish.<br className="desktop-break" /> Your front-row seat to the world of cricket.</p>
            <div className="hero-buttons">
              <a className="button button-lime" href="#fixtures">Explore live scores <ArrowRight size={17} /></a>
              <a className="button button-outline" href="#stories"><Play size={15} fill="currentColor" /> See what&apos;s new</a>
            </div>
            <div className="hero-proof">
              <div className="avatar-stack"><span>🏏</span><span>🏆</span><span>💬</span></div>
              <p><strong>Join 2M+ fans</strong><br />who live every ball</p>
              <span className="proof-divider" />
              <div className="rating"><span>★★★★★</span><small>4.9 fan rating</small></div>
            </div>
          </div>
          <div className="hero-art" aria-label="Cricket match live score illustration">
            <div className="art-orbit orbit-one" /><div className="art-orbit orbit-two" />
            <div className="art-sun"><span>🏏</span></div>
            <div className="hero-score-card">
              <div className="score-card-top"><span>{activeMatch?.status === 'LIVE' && <i className="live-dot" />}{activeMatch ? activeMatch.status : 'MATCH CENTRE'}</span><span>{activeMatch?.venue ?? 'KRIKBUZZ LIVE'}</span></div>
              {activeMatch ? (
                <>
                  <div className="score-team"><span className="score-flag">{activeMatch.homeTeam === 'India' ? '🇮🇳' : '🏏'}</span><span>{activeMatch.homeTeam}</span><strong>{teamScore(activeMatch, activeMatch.homeTeam)}</strong></div>
                  <div className="score-team"><span className="score-flag">{activeMatch.awayTeam === 'Australia' ? '🇦🇺' : '🏏'}</span><span>{activeMatch.awayTeam}</span><strong>{teamScore(activeMatch, activeMatch.awayTeam)}</strong></div>
                  <div className="score-card-bottom"><span>{currentInnings ? `${currentInnings.overs} overs · RR ${currentInnings.runRate.toFixed(2)}` : activeMatch.status}</span><ArrowUpRight size={16} /></div>
                </>
              ) : (
                <p className="score-card-empty">
                  {hasSession ? loadingMatches ? 'Loading the live score…' : matchError ?? 'No match is live right now.' : 'Log in to follow the live score.'}
                </p>
              )}
            </div>
            <div className="floating-tag tag-top"><span className="tag-icon"><Sparkles size={16} /></span><span><b>What a finish!</b><small>Last ball. One run.</small></span></div>
            <div className="floating-tag tag-bottom"><div className="mini-bars"><i /><i /><i /><i /><i /><i /><i /></div><span><b>Match momentum</b><small>India are on a roll</small></span><ArrowUpRight className="trend-up" size={17} /></div>
            <div className="art-stamp"><span>EST.</span><strong>2008</strong><span>FOR THE LOVE<br />OF THE GAME</span></div>
          </div>
          <div className="hero-bottom-note"><span>01 — 03</span><div /><span>SCROLL TO EXPLORE</span><ChevronDown size={15} /></div>
        </section>

        <section id="fixtures" className="scores-section section-wrap">
          <div className="section-heading">
            <div><div className="section-kicker"><span className="live-dot" /> IT&apos;S HAPPENING</div><h2>The game is <span>on.</span></h2><p>All the action, as it unfolds. Don&apos;t blink.</p></div>
            <a className="all-scores-link" href="#fixtures">All fixtures & scores <ArrowRight size={16} /></a>
          </div>
          <div className="score-toolbar">
            <div className="match-tabs" role="tablist" aria-label="Match categories">
              {tabs.map((tab) => <button key={tab} role="tab" aria-selected={selectedTab === tab} className={selectedTab === tab ? 'tab-active' : ''} onClick={() => setSelectedTab(tab)}>{tab}</button>)}
            </div>
            <button className="date-picker"><span className="date-number">24</span><span>DECEMBER<br /><b>THURSDAY</b></span><ChevronDown size={14} /></button>
          </div>
          <div className="match-grid">
            {loadingMatches && <p className="match-state" role="status">Loading matches…</p>}
            {!loadingMatches && !hasSession && <p className="match-state">Sign in to load live match data. <a href="#/login">Log in <ArrowRight size={13} /></a></p>}
            {!loadingMatches && hasSession && matchError && <p className="match-state match-state-error" role="alert">{matchError}</p>}
            {!loadingMatches && hasSession && !matchError && matches.length === 0 && <p className="match-state">No matches are available right now.</p>}
            {matches.map((match) => <MatchCard key={match.id} match={match} />)}
          </div>
          <div className="score-footer"><span><span className={`live-dot ${socketStatus === 'live' ? '' : 'live-dot-muted'}`} /> {socketStatus === 'live' ? 'LIVE UPDATES CONNECTED' : socketStatus === 'reconnecting' ? 'RECONNECTING TO LIVE FEED' : `${matches.length} MATCHES`}</span><a href={hasSession ? '#/match-centre' : '#/login'}>Open match centre <ArrowRight size={14} /></a></div>
        </section>

        <section id="stories" className="stories-section">
          <div className="section-wrap stories-inner">
            <div className="story-copy">
              <div className="section-kicker kicker-dark"><Sparkles size={13} /> MORE THAN A SCOREBOARD</div>
              <h2>For the moments<br />that <span>make the game.</span></h2>
              <p>Big match energy. Dressing-room stories. That shot you need to watch again. Get closer to the game you love.</p>
              <a className="button button-dark" href="#/register">Find your cricket people <ArrowRight size={16} /></a>
            </div>
            <div className="story-cards">
              <article className="story-card story-feature">
                <div className="story-visual visual-green"><span className="story-number">01</span><div className="story-ball">🏏</div><span className="story-label">THE BIG READ · 6 MIN</span></div>
                <div className="story-card-copy"><span>THE CULTURE</span><h3>More than a match. It&apos;s our whole world.</h3><a href="#/register" aria-label="Read the story"><ArrowUpRight size={17} /></a></div>
              </article>
              <article className="story-card story-small">
                <div className="story-visual visual-orange"><span className="story-number">02</span><div className="story-ball">🔥</div><span className="story-label">HIGHLIGHTS · 2 MIN</span></div>
                <div className="story-card-copy"><span>REPLAY IT</span><h3>The six that broke the internet.</h3><a href="#/register" aria-label="Watch highlights"><ArrowUpRight size={17} /></a></div>
              </article>
            </div>
          </div>
        </section>

        <section className="community-strip section-wrap">
          <div className="community-icon"><Trophy size={22} /></div>
          <div><strong>Every fan has a seat here.</strong><p>Make your account. Pick your teams. Never miss a moment.</p></div>
          <a className="button button-lime" href="#/register">Get in the game <ArrowRight size={16} /></a>
          <span className="strip-decoration">KRIKBUZZ · EST. 2008</span>
        </section>
      </main>
      <footer className="site-footer"><div className="footer-inner"><Brand light /><span>For the love of the game. © {currentYear} Krikbuzz</span><div><a href="#fixtures">Scores</a><a href="#stories">Stories</a><a href="/docs">API docs</a><a href="#/login">Log in</a></div></div></footer>
    </div>
  )
}

function LiveMatchCentre() {
  const user = useAuthStore((state) => state.user)
  const activeMatch = useMatchStore((state) => state.activeMatch)
  const activeMatchId = useMatchStore((state) => state.activeMatch?.id)
  const balls = useMatchStore((state) => state.balls)
  const chatMessages = useMatchStore((state) => state.chatMessages)
  const commentary = useMatchStore((state) => state.commentary)
  const commentaryServiceAvailable = useMatchStore((state) => state.commentaryServiceAvailable)
  const leaderboard = useMatchStore((state) => state.leaderboard)
  const chatBlockedUntil = useMatchStore((state) => state.chatBlockedUntil)
  const chatBlockedUserId = useMatchStore((state) => state.chatBlockedUserId)
  const chatCooldownSeconds = useMatchStore((state) => state.chatCooldownSeconds)
  const socketStatus = useMatchStore((state) => state.socketStatus)
  const chatError = useMatchStore((state) => state.chatError)
  const predictionError = useMatchStore((state) => state.predictionError)
  const matchError = useMatchStore((state) => state.error)
  const askError = useMatchStore((state) => state.askError)
  const askAnswer = useMatchStore((state) => state.askAnswer)
  const sendChat = useMatchStore((state) => state.sendChat)
  const submitPrediction = useMatchStore((state) => state.submitPrediction)
  const askMatch = useMatchStore((state) => state.askMatch)
  const refreshCommentaryStatus = useMatchStore((state) => state.refreshCommentaryStatus)
  const [chatText, setChatText] = useState('')
  const [question, setQuestion] = useState('')
  const [bucket, setBucket] = useState('0-5')
  const [formError, setFormError] = useState('')
  const isAdmin = user?.role === 'ADMIN'

  useEffect(() => {
    if (!activeMatchId) return

    void refreshCommentaryStatus()
    const intervalId = window.setInterval(() => {
      void refreshCommentaryStatus()
    }, 15_000)
    return () => window.clearInterval(intervalId)
  }, [activeMatchId, refreshCommentaryStatus])

  useEffect(() => {
    if (!chatBlockedUntil || chatBlockedUserId !== user?.id) return

    const interval = window.setInterval(() => {
      const current = useMatchStore.getState()
      if (
        current.chatBlockedUserId !== chatBlockedUserId
        || current.chatBlockedUntil !== chatBlockedUntil
      ) return

      const remainingSeconds = Math.max(
        0,
        Math.ceil((chatBlockedUntil - Date.now()) / 1000),
      )
      if (remainingSeconds === 0) {
        useMatchStore.setState({
          chatBlockedUntil: null,
          chatBlockedUserId: null,
          chatCooldownSeconds: 0,
          chatError: null,
        })
      } else {
        useMatchStore.setState({ chatCooldownSeconds: remainingSeconds })
      }
    }, 1000)

    return () => window.clearInterval(interval)
  }, [chatBlockedUntil, chatBlockedUserId, user?.id])

  const chatSecondsRemaining = chatBlockedUntil && chatBlockedUserId === user?.id
    ? chatCooldownSeconds
    : 0
  const chatIsBlocked = chatSecondsRemaining > 0

  if (!activeMatch) {
    return (
      <section id="live-centre" className="live-centre section-wrap">
        <div className="live-centre-empty">
          <Activity size={20} />
          <div><h2>Match centre</h2><p>Live match data will appear here when a match is available.</p></div>
        </div>
        {matchError && <p className="match-refresh-error" role="alert">{matchError}</p>}
      </section>
    )
  }

  const inningsNumber = activeMatch.currentInnings || 1
  const innings = activeMatch.innings.find((item) => item.inningsNumber === inningsNumber)
  const nextOver = innings ? Math.floor(innings.legalBalls / 6) + 1 : 1
  const overLocked = Boolean(innings && balls.some(
    (ball) => ball.inningsId === innings.id && ball.over === nextOver,
  ))
  const commentaryBySequence = new Map(commentary.map((item) => [item.sequence, item.text]))

  async function handleChat(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setFormError('')
    try {
      await sendChat(chatText.trim())
      setChatText('')
    } catch (error) {
      setFormError(error instanceof Error ? error.message : 'Could not send your message.')
    }
  }

  async function handlePrediction(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setFormError('')
    try {
      await submitPrediction(inningsNumber, nextOver, bucket)
    } catch (error) {
      setFormError(error instanceof Error ? error.message : 'Could not submit your prediction.')
    }
  }

  async function handleAsk(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setFormError('')
    try {
      await askMatch(question.trim())
    } catch (error) {
      setFormError(error instanceof Error ? error.message : 'The match assistant is unavailable.')
    }
  }

  return (
    <section id="live-centre" className={`live-centre section-wrap ${isAdmin ? 'admin-centre' : 'fan-centre'}`}>
      <div className="live-centre-heading">
        <div><div className="section-kicker"><Activity size={13} /> {isAdmin ? 'ADMIN MATCH OPERATIONS' : 'YOUR MATCH CENTRE'}</div><h2>{isAdmin ? <>Match <span>overview.</span></> : <>Stay in the <span>moment.</span></>}</h2></div>
        <div className={`connection-state ${socketStatus}`}><i />{socketStatus === 'live' ? 'Connected live' : socketStatus === 'reconnecting' ? 'Reconnecting…' : socketStatus === 'connecting' ? 'Connecting…' : 'Offline'}</div>
      </div>
      {matchError && <p className="match-refresh-error" role="alert">{matchError}</p>}
      {isAdmin && (
        <div className="admin-overview" aria-label="Live match operations overview">
          <div className="admin-overview-heading"><ShieldCheck size={17} /><div><strong>Live match monitoring</strong><span>Read-only operations view · server simulator manages deliveries</span></div></div>
          <div className="admin-metrics">
            <div><span>MATCH STATUS</span><strong>{activeMatch.status}</strong></div>
            <div><span>LIVE SEQUENCE</span><strong>#{activeMatch.lastBallSeq}</strong></div>
            <div><span>INNINGS</span><strong>{activeMatch.currentInnings || 1}</strong></div>
            <div><span>DELIVERY FEED</span><strong>{socketStatus === 'live' ? 'Healthy' : 'Reconnecting'}</strong></div>
          </div>
        </div>
      )}
      <div className="centre-grid">
        <div className="centre-main">
          <section className="centre-panel feed-panel">
            <div className="panel-heading"><div><span className="panel-kicker">BALL BY BALL</span><h3>{activeMatch.homeTeam} vs {activeMatch.awayTeam}</h3></div><div className="feed-heading-meta"><span className="commentary-mode-badge ai">AI commentary</span><span className="panel-seq">SEQ {activeMatch.lastBallSeq}</span></div></div>
            <div className="score-summary">
              {activeMatch.innings.map((score) => (
                <div className="innings-score" key={score.id}>
                  <span>{score.battingTeam}</span><strong>{score.totalRuns}/{score.wickets}</strong>
                  <small>{score.overs} overs · RR {score.runRate.toFixed(2)}</small>
                </div>
              ))}
              {activeMatch.innings.length === 0 && <p>Waiting for the first delivery…</p>}
            </div>
            {commentaryServiceAvailable === false && (
              <p className="commentary-service-notice" role="status">
                <strong>AI commentary service is currently unavailable.</strong>
                <span>Live scores and ball-by-ball updates are still active.</span>
              </p>
            )}
            <div className="ball-feed" aria-label="Recent deliveries" aria-live="polite">
              {balls.length === 0 && <p className="feed-empty">Waiting for the first ball…</p>}
              {[...balls].reverse().map((ball) => (
                <article className="ball-item" key={ball.id}>
                  <span className="ball-over">{ball.over}</span>
                  <div className="ball-details">
                    <strong>{ball.wicketType ? `WICKET · ${ball.wicketType.replaceAll('_', ' ')}` : `${ball.totalRuns} ${ball.totalRuns === 1 ? 'run' : 'runs'}`}</strong>
                    <span>{ball.striker} vs {ball.bowler}{ball.extras > 0 ? ` · ${ball.extras} extra` : ''}</span>
                    {commentaryBySequence.has(ball.seq) && <em>{commentaryBySequence.get(ball.seq)}</em>}
                  </div>
                  <small>#{ball.seq}</small>
                </article>
              ))}
            </div>
          </section>

          <section className="centre-panel prediction-panel">
            <div className="panel-heading"><div><span className="panel-kicker">{isAdmin ? 'PREDICTION LEADERBOARD' : 'PREDICT THE OVER'}</span><h3>{isAdmin ? 'Fan prediction standings' : 'How many runs next over?'}</h3></div><span className="panel-icon"><Trophy size={17} /></span></div>
            {!isAdmin && (innings ? (
              <form onSubmit={handlePrediction}>
                <p className="panel-hint">Innings {inningsNumber} · Over {nextOver}{overLocked ? ' · Locked' : ' · Make your call before the first ball'}</p>
                <div className="bucket-options">
                  {['0-5', '6-10', '11+'].map((option) => (
                    <button key={option} type="button" className={bucket === option ? 'bucket-selected' : ''} aria-pressed={bucket === option} disabled={overLocked} onClick={() => setBucket(option)}>{option}</button>
                  ))}
                </div>
                <button className="button button-dark prediction-submit" type="submit" disabled={overLocked}>Lock my prediction <ArrowRight size={15} /></button>
                {predictionError && <p className="inline-error" role="alert">{predictionError}</p>}
                {formError && <p className="inline-error" role="alert">{formError}</p>}
              </form>
            ) : <p className="panel-hint">Predictions open when the innings starts.</p>)}
            <div className="leaderboard">
              <div className="leaderboard-title"><span>LEADERBOARD</span><span>POINTS</span></div>
              {leaderboard.length === 0 && <p className="feed-empty">No scored predictions yet.</p>}
              {leaderboard.slice(0, 5).map((entry) => (
                <div className="leaderboard-row" key={entry.userId}><span className="leader-rank">{entry.rank}</span><span>{entry.name}</span><strong>{entry.totalPoints}</strong></div>
              ))}
            </div>
          </section>
        </div>

        <aside className="centre-side">
          <section className="centre-panel ask-panel">
            <div className="panel-heading"><div><span className="panel-kicker">ASK THE MATCH</span><h3>Curious about the game?</h3></div><span className="panel-icon"><Sparkles size={17} /></span></div>
            <form onSubmit={handleAsk} className="ask-form">
              <label className="sr-only" htmlFor="match-question">Ask a question about this match</label>
              <input id="match-question" value={question} onChange={(event) => setQuestion(event.target.value)} placeholder="Who is currently batting?" maxLength={300} required />
              <button type="submit" aria-label="Ask question"><ArrowRight size={17} /></button>
            </form>
            {askAnswer && <p className="ask-answer"><Sparkles size={14} />{askAnswer}</p>}
            {askError && <p className="inline-error" role="alert">{askError}</p>}
          </section>

          <section className="centre-panel chat-panel">
            <div className="panel-heading"><div><span className="panel-kicker">{isAdmin ? 'CHAT MODERATION VIEW' : 'FAN CHAT'}</span><h3>{isAdmin ? 'Fan conversation' : 'Matchday, together'}</h3></div><span className="panel-icon">{isAdmin ? <ShieldCheck size={17} /> : <MessageCircle size={17} />}</span></div>
            <div className="chat-messages" aria-live="polite">
              {chatMessages.length === 0 && <p className="feed-empty">Say hello to the fans watching with you.</p>}
              {chatMessages.slice(-30).map((message) => (
                <article className={`chat-message ${message.localOnly ? 'chat-message-blocked' : ''}`} key={message.id}><span className="chat-avatar">{message.userName.slice(0, 1).toUpperCase()}</span><div><strong>{message.userName}{message.localOnly && <small> · Not sent</small>}</strong><p>{message.text}</p></div></article>
              ))}
            </div>
            {!isAdmin && <form onSubmit={handleChat} className="chat-form">
              <label className="sr-only" htmlFor="chat-message">Write a chat message</label>
              <input id="chat-message" value={chatText} onChange={(event) => setChatText(event.target.value)} placeholder={chatIsBlocked ? 'Chat temporarily paused' : 'Share the moment…'} maxLength={500} required disabled={chatIsBlocked} />
              <button type="submit" aria-label="Send message" disabled={!chatText.trim() || chatIsBlocked}><Send size={15} /></button>
            </form>}
            {isAdmin && <p className="admin-readonly-note">Admins can review fan chat here; only fans can post.</p>}
            {!isAdmin && chatIsBlocked && <p className="inline-error chat-cooldown-notice" role="alert">Chat is paused for repeated inappropriate messages. You can send messages again in {chatSecondsRemaining} seconds.</p>}
            {!isAdmin && !chatIsBlocked && chatError && <p className="inline-error" role="alert">{chatError}</p>}
          </section>
        </aside>
      </div>
    </section>
  )
}

function AuthPage({ mode }: { mode: 'login' | 'register' }) {
  const isRegister = mode === 'register'
  const login = useAuthStore((state) => state.login)
  const register = useAuthStore((state) => state.register)
  const user = useAuthStore((state) => state.user)
  const authError = useAuthStore((state) => state.authError)
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [localError, setLocalError] = useState('')

  useEffect(() => {
    if (user) window.location.hash = '/match-centre'
  }, [user])

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setLocalError('')
    setSubmitting(true)
    try {
      if (isRegister) await register(name.trim(), email.trim(), password)
      else await login(email.trim(), password)
    } catch (error) {
      setLocalError(error instanceof Error ? error.message : 'Something went wrong. Please try again.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <main className="auth-page">
      <section className="auth-aside">
        <div className="auth-aside-top"><Brand light /><a href="#/">Back to home <ArrowRight size={14} /></a></div>
        <div className="auth-pitch">
          <span className="auth-overline"><span className="live-dot" /> YOUR GAME. YOUR PEOPLE.</span>
          <h1>{isRegister ? <>The game is<br />better <em>together.</em></> : <>Good to see<br />you <em>again.</em></>}</h1>
          <p>{isRegister ? 'Scores are just the start. Join a community that feels every ball, celebrates every win, and never leaves early.' : 'Your teams, your matchday, your people. Pick up right where the action left you.'}</p>
          <div className="auth-quote"><div className="quote-stars">★★★★★</div><blockquote>“The only app that understands why I cancelled plans for a Tuesday night game.”</blockquote><div className="quote-person"><span className="quote-avatar">A</span><span><b>Arjun Mehta</b><small>Krikbuzz member since 2021</small></span></div></div>
        </div>
        <div className="aside-bottom"><span>MADE FOR FANS, BY FANS</span><span>EST. 2008 · EVERYWHERE</span></div>
        <div className="aside-decoration aside-circle" /><div className="aside-decoration aside-cross">+</div>
      </section>
      <section className="auth-main">
        <div className="auth-mobile-brand"><Brand /></div>
        <div className="auth-card">
          <div className="auth-card-top"><span className="auth-step">{isRegister ? '01 / JOIN THE CLUB' : 'WELCOME BACK'}</span><span className="secure-label"><ShieldCheck size={14} /> SECURE SIGN IN</span></div>
          <h2>{isRegister ? 'Create your account' : 'Log in to Krikbuzz'}</h2>
          <p className="auth-subtitle">{isRegister ? 'One account. Every cricket moment.' : 'Your cricket world is waiting.'}</p>
          <div className="auth-switch"><a className={!isRegister ? 'switch-active' : ''} href="#/login">Log in</a><a className={isRegister ? 'switch-active' : ''} href="#/register">Create account</a></div>
          <form onSubmit={handleSubmit} className="auth-form">
            {isRegister && <label className="form-field"><span>Your name</span><div className="input-wrap"><UserRound size={17} /><input autoComplete="name" name="name" placeholder="How should we call you?" value={name} onChange={(event) => setName(event.target.value)} required minLength={2} /></div></label>}
            <label className="form-field"><span>Email address</span><div className="input-wrap"><span className="input-at">@</span><input type="email" autoComplete="email" name="email" placeholder="you@example.com" value={email} onChange={(event) => setEmail(event.target.value)} required /></div></label>
            <label className="form-field"><span>Password</span><div className="input-wrap"><ShieldCheck size={17} /><input type={showPassword ? 'text' : 'password'} autoComplete={isRegister ? 'new-password' : 'current-password'} name="password" placeholder={isRegister ? 'At least 8 characters' : 'Enter your password'} value={password} onChange={(event) => setPassword(event.target.value)} required minLength={8} /><button type="button" className="password-toggle" aria-label={showPassword ? 'Hide password' : 'Show password'} onClick={() => setShowPassword(!showPassword)}>{showPassword ? <EyeOff size={17} /> : <Eye size={17} />}</button></div></label>
            {!isRegister && <div className="form-options"><label className="remember-check"><input type="checkbox" /> <span>Keep me signed in</span></label><a href="mailto:support@krikbuzz.com?subject=Password%20reset">Forgot password?</a></div>}
            {(localError || authError) && <p className="form-error" role="alert">{localError || authError}</p>}
            <button className="button button-dark auth-submit" type="submit" disabled={submitting}>{submitting ? 'Please wait…' : isRegister ? 'Create my account' : 'Log in'} {!submitting && <ArrowRight size={17} />}</button>
          </form>
          <div className="auth-legal">{isRegister ? <>By creating an account, you agree to our <a href="mailto:support@krikbuzz.com?subject=Terms">Terms</a> and <a href="mailto:support@krikbuzz.com?subject=Privacy">Privacy Policy</a>.</> : <>New to Krikbuzz? <a href="#/register">Create a free account <ArrowDownRight size={13} /></a></>}</div>
          <div className="auth-bottom-note"><span><Check size={14} /> Your data stays yours</span><span><ShieldCheck size={14} /> Encrypted &amp; secure</span></div>
        </div>
      </section>
    </main>
  )
}

function MatchCentrePage() {
  const user = useAuthStore((state) => state.user)
  const accessToken = useAuthStore((state) => state.accessToken)
  const [sessionRestoreFinished, setSessionRestoreFinished] = useState(false)
  const loadMatchCentre = useMatchStore((state) => state.loadMatchCentre)
  const disconnect = useMatchStore((state) => state.disconnect)

  useMatchListRefresh(Boolean(accessToken && user))

  useEffect(() => {
    let active = true
    if (accessToken && user) {
      void loadMatchCentre()
    } else {
      void useAuthStore.getState().refresh()
        .catch((error: unknown) => {
          useAuthStore.setState({
            authError: error instanceof Error ? error.message : 'Your session could not be restored.',
          })
        })
        .finally(() => {
          if (active) setSessionRestoreFinished(true)
        })
    }
    return () => {
      active = false
      disconnect()
    }
  }, [accessToken, user, loadMatchCentre, disconnect])

  const restoringSession = !user && !sessionRestoreFinished

  useEffect(() => {
    if (sessionRestoreFinished && !user) window.location.hash = '/login'
  }, [sessionRestoreFinished, user])

  if (restoringSession) {
    return <main className="protected-loading" role="status"><Brand /><p>Checking your Krikbuzz session…</p></main>
  }
  if (!user) {
    return <main className="protected-loading"><p>Sign in to open your match centre.</p><a className="button button-dark" href="#/login">Log in <ArrowRight size={15} /></a></main>
  }

  return (
    <div className="home-page match-centre-page">
      <Header />
      <main className="match-centre-main">
        <LiveMatchCentre />
      </main>
      <footer className="site-footer"><div className="footer-inner"><Brand light /><span>For the love of the game. © {currentYear} Krikbuzz</span><div><a href="/docs">API docs</a><a href="#/">The game is on</a><button className="text-button footer-signout" onClick={() => { void useAuthStore.getState().logout() }}>Sign out</button></div></div></footer>
    </div>
  )
}

function App() {
  const page = usePage()
  return (
    <>
      <WicketEventTooltip />
      {page === 'match-centre'
        ? <MatchCentrePage />
        : page === 'docs'
          ? <DocsPage />
          : page === 'login' || page === 'register'
            ? <AuthPage key={page} mode={page} />
            : <HomePage />}
    </>
  )
}

export default App
