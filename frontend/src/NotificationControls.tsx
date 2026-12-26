import { useEffect, useRef, useState } from 'react'
import { Bell, BellOff } from 'lucide-react'
import { apiDelete, apiGet, apiPostEmpty, apiPut } from './api'
import { useAuthStore } from './authStore'
import './NotificationControls.css'

type PushStatus = 'checking' | 'off' | 'on' | 'unsupported'

interface VapidPublicKeyResponse {
  publicKey: string
}

interface MatchNotificationPreferenceResponse {
  matchId: string
  wicketsEnabled: boolean
}

function supportsPushNotifications() {
  return typeof window !== 'undefined'
    && window.isSecureContext
    && 'Notification' in window
    && 'serviceWorker' in navigator
    && 'PushManager' in window
}

function getApplicationServerKey(publicKey: string) {
  try {
    const base64 = publicKey.replace(/-/g, '+').replace(/_/g, '/')
    const padded = base64.padEnd(Math.ceil(base64.length / 4) * 4, '=')
    const decoded = atob(padded)
    return Uint8Array.from(decoded, (character) => character.charCodeAt(0))
  } catch {
    throw new Error('The server returned an invalid Web Push public key.')
  }
}

function withTimeout<T>(promise: Promise<T>, message: string, timeoutMs = 12_000) {
  let timeoutId: number | undefined
  const timeout = new Promise<never>((_, reject) => {
    timeoutId = window.setTimeout(() => reject(new Error(message)), timeoutMs)
  })

  return Promise.race([promise, timeout]).finally(() => {
    if (timeoutId !== undefined) window.clearTimeout(timeoutId)
  })
}

async function getBrowserSubscription() {
  const registration = await withTimeout(
    navigator.serviceWorker.getRegistration('/'),
    'Checking the browser service worker timed out.',
  )
  return registration
    ? withTimeout(
      registration.pushManager.getSubscription(),
      'Checking the browser push subscription timed out.',
    )
    : null
}

function waitForActiveServiceWorker(registration: ServiceWorkerRegistration) {
  return new Promise<ServiceWorker>((resolve, reject) => {
    let worker: ServiceWorker | null = null
    let finished = false
    const timeoutId = window.setTimeout(() => {
      finish(undefined, new Error('The service worker did not activate. Check /sw.js, then reload the page and try again.'))
    }, 12_000)

    function finish(activeWorker?: ServiceWorker, error?: Error) {
      if (finished) return
      finished = true
      window.clearTimeout(timeoutId)
      registration.removeEventListener('updatefound', inspect)
      worker?.removeEventListener('statechange', inspect)
      if (error) reject(error)
      else if (activeWorker) resolve(activeWorker)
      else reject(new Error('The service worker did not become active. Reload the page and try again.'))
    }

    function inspect() {
      if (registration.active?.state === 'activated') {
        finish(registration.active)
        return
      }

      const candidate = registration.installing ?? registration.waiting
      if (candidate && candidate !== worker) {
        worker?.removeEventListener('statechange', inspect)
        worker = candidate
        worker.addEventListener('statechange', inspect)
      }

      if (worker?.state === 'redundant') {
        finish(undefined, new Error('The service worker failed to install. Check the browser console and try again.'))
      }
    }

    registration.addEventListener('updatefound', inspect)
    inspect()
  })
}

async function enablePushNotifications(onProgress: (message: string) => void) {
  if (!supportsPushNotifications()) {
    throw new Error('Push notifications require a supported browser and a secure connection.')
  }

  onProgress('Waiting for browser notification permission…')
  const currentPermission = Notification.permission
  const permission = currentPermission === 'default'
    ? await Notification.requestPermission()
    : currentPermission
  if (permission !== 'granted') {
    throw new Error(permission === 'denied'
      ? 'Notifications are blocked for this site. Allow them in your browser settings, then try again.'
      : 'Notification permission was not granted.')
  }

  onProgress('Fetching the VAPID public key…')
  const { publicKey } = await withTimeout(
    apiGet<VapidPublicKeyResponse>('/notifications/vapid-public-key'),
    'The backend did not respond while fetching the VAPID public key.',
  )
  if (!publicKey) throw new Error('The server did not provide a Web Push public key.')

  onProgress('Installing the notification service worker…')
  let registration = await withTimeout(
    navigator.serviceWorker.getRegistration('/'),
    'Checking the existing service worker timed out.',
  )
  if (registration && !registration.active && !registration.installing && !registration.waiting) {
    onProgress('Recovering an inactive service worker…')
    await withTimeout(
      registration.unregister(),
      'Removing the inactive service worker timed out.',
    )
    registration = undefined
  }
  registration ??= await withTimeout(
    navigator.serviceWorker.register('/sw.js'),
    'Service worker registration timed out while loading /sw.js.',
  )
  await waitForActiveServiceWorker(registration)

  onProgress('Creating this device’s push subscription…')
  const existingSubscription = await withTimeout(
    registration.pushManager.getSubscription(),
    'Checking this device’s push subscription timed out.',
  )
  const subscription = existingSubscription ?? await withTimeout(
    registration.pushManager.subscribe({
      userVisibleOnly: true,
      applicationServerKey: getApplicationServerKey(publicKey),
    }),
    'The browser push service did not respond in time. Check your connection and retry.',
    20_000,
  )
  const serialized = subscription.toJSON()

  if (!subscription.endpoint || !serialized.keys?.p256dh || !serialized.keys.auth) {
    throw new Error('The browser returned an incomplete push subscription.')
  }

  onProgress('Saving the subscription to your account…')
  await withTimeout(
    apiPostEmpty('/notifications/push-subscriptions', {
      endpoint: subscription.endpoint,
      keys: {
        p256dh: serialized.keys.p256dh,
        auth: serialized.keys.auth,
      },
    }),
    'The backend did not respond while saving this device’s subscription.',
  )

  return subscription
}

async function disablePushNotifications(onProgress: (message: string) => void) {
  if (!supportsPushNotifications()) {
    throw new Error('Push notifications are not supported in this browser.')
  }

  const subscription = await getBrowserSubscription()
  if (!subscription) return

  onProgress('Removing this device’s subscription…')
  await withTimeout(
    apiDelete(`/notifications/push-subscriptions?endpoint=${encodeURIComponent(subscription.endpoint)}`),
    'The backend did not respond while removing this device’s subscription.',
  )
  const unsubscribed = await subscription.unsubscribe()
  if (!unsubscribed) {
    throw new Error('The server removed this device, but the browser could not clear its local subscription.')
  }
}

function getPreferenceStorageKey(userId: string, matchId: string) {
  return `krikbuzz:wicket-alert:${userId}:${matchId}`
}

export function NotificationControl() {
  const user = useAuthStore((state) => state.user)
  const userId = user?.id
  const [open, setOpen] = useState(false)
  const [permission, setPermission] = useState<NotificationPermission>(() =>
    supportsPushNotifications() ? Notification.permission : 'default')
  const [subscriptionStatus, setSubscriptionStatus] = useState<{
    userId: string
    status: 'off' | 'on'
  } | null>(null)
  const [busy, setBusy] = useState(false)
  const [progress, setProgress] = useState('')
  const [message, setMessage] = useState('')
  const containerRef = useRef<HTMLDivElement>(null)
  const status: PushStatus = !userId
    ? 'off'
    : !supportsPushNotifications()
      ? 'unsupported'
      : subscriptionStatus?.userId === userId
        ? subscriptionStatus.status
        : 'checking'

  useEffect(() => {
    let active = true
    if (!userId || !supportsPushNotifications()) return
    void getBrowserSubscription()
      .then((subscription) => {
        if (active) {
          setSubscriptionStatus({ userId, status: subscription ? 'on' : 'off' })
        }
      })
      .catch((error: unknown) => {
        if (active) {
          setSubscriptionStatus({ userId, status: 'off' })
          setMessage(error instanceof Error ? error.message : 'Could not check this device’s push settings.')
        }
      })

    return () => { active = false }
  }, [userId])

  useEffect(() => {
    if (!open) return
    function closeOnOutsideClick(event: MouseEvent) {
      if (event.target instanceof Node && !containerRef.current?.contains(event.target)) {
        setOpen(false)
      }
    }
    function closeOnEscape(event: KeyboardEvent) {
      if (event.key === 'Escape') setOpen(false)
    }
    document.addEventListener('mousedown', closeOnOutsideClick)
    document.addEventListener('keydown', closeOnEscape)
    return () => {
      document.removeEventListener('mousedown', closeOnOutsideClick)
      document.removeEventListener('keydown', closeOnEscape)
    }
  }, [open])

  useEffect(() => {
    if (!open || !supportsPushNotifications()) return
    function syncPermission() {
      setPermission(Notification.permission)
    }
    window.addEventListener('focus', syncPermission)
    document.addEventListener('visibilitychange', syncPermission)
    return () => {
      window.removeEventListener('focus', syncPermission)
      document.removeEventListener('visibilitychange', syncPermission)
    }
  }, [open])

  async function updatePushSetting(enable: boolean) {
    if (!userId) return
    setBusy(true)
    setProgress('')
    setMessage('')
    try {
      if (enable) {
        await enablePushNotifications(setProgress)
        setSubscriptionStatus({ userId, status: 'on' })
        setMessage('Wicket push alerts are enabled on this device.')
      } else {
        await disablePushNotifications(setProgress)
        setSubscriptionStatus({ userId, status: 'off' })
        setMessage('Push alerts are disabled on this device.')
      }
    } catch (error) {
      setMessage(error instanceof Error ? error.message : 'Could not update push notification settings.')
    } finally {
      setBusy(false)
      setProgress('')
      if (typeof window !== 'undefined' && 'Notification' in window) {
        setPermission(Notification.permission)
      }
    }
  }

  return (
    <div className="notification-control" ref={containerRef}>
      <button
        type="button"
        className="icon-button notification-button"
        aria-label="Push notification settings"
        aria-expanded={open}
        aria-controls="notification-settings"
        onClick={() => setOpen((current) => !current)}
      >
        {status === 'on' ? <Bell size={18} /> : <BellOff size={18} />}
        {status === 'on' && <i />}
      </button>
      {open && (
        <section className="notification-popover" id="notification-settings" aria-label="Push notification settings">
          <div className="notification-popover-heading">
            <span className="notification-popover-icon"><Bell size={16} /></span>
            <div><strong>Match notifications</strong><small>Wicket alerts on this device</small></div>
          </div>
          {!user ? (
            <div className="notification-popover-body">
              <p>Sign in to enable push notifications and choose which matches send wicket alerts.</p>
              <a className="notification-action" href="#/login" onClick={() => setOpen(false)}>Sign in</a>
            </div>
          ) : status === 'unsupported' ? (
            <div className="notification-popover-body">
              <p>Push notifications need a supported browser and HTTPS (localhost is supported for development).</p>
            </div>
          ) : (
            <div className="notification-popover-body">
              <p role="status">{busy
                ? progress
                : status === 'checking'
                ? 'Checking this device…'
                : status === 'on'
                  ? 'This device is subscribed to wicket alerts.'
                  : 'This device is not subscribed to push alerts.'}</p>
              {permission === 'denied' ? (
                <p className="notification-permission-help">
                  Notifications are blocked for this site. Open the site controls beside the address bar, go to
                  Site settings, and change Notifications to Allow. Return here and retry. The browser will not
                  show its permission prompt again until this setting changes.
                </p>
              ) : permission === 'default' ? (
                <p className="notification-permission-help">
                  Select Enable push alerts and choose Allow in the browser prompt.
                </p>
              ) : null}
              <button
                type="button"
                className="notification-action"
                disabled={busy || status === 'checking'}
                onClick={() => { void updatePushSetting(status !== 'on') }}
              >
                {busy
                  ? 'Working…'
                  : status === 'on'
                    ? 'Turn off on this device'
                    : permission === 'denied'
                      ? 'Retry after allowing notifications'
                      : 'Enable push alerts'}
              </button>
              <p className="notification-hint">Choose wicket alerts separately on each match card.</p>
            </div>
          )}
          {message && <p className="notification-message" role="status">{message}</p>}
          <a className="notification-docs-link" href="/docs" onClick={() => setOpen(false)}>Notification API docs</a>
        </section>
      )}
    </div>
  )
}

export function MatchWicketAlertControl({ matchId }: { matchId: string }) {
  const user = useAuthStore((state) => state.user)
  if (!user) return null

  return (
    <MatchWicketAlertControlForUser
      key={`${user.id}:${matchId}`}
      userId={user.id}
      matchId={matchId}
    />
  )
}

function readWicketPreference(userId: string, matchId: string) {
  try {
    const saved = localStorage.getItem(getPreferenceStorageKey(userId, matchId))
    return {
      enabled: saved === null ? null : saved === 'true',
      error: '',
    }
  } catch {
    return {
      enabled: null,
      error: 'This browser could not read the saved alert setting.',
    }
  }
}

function MatchWicketAlertControlForUser({
  userId,
  matchId,
}: {
  userId: string
  matchId: string
}) {
  const [preference, setPreference] = useState(() => readWicketPreference(userId, matchId))
  const [busy, setBusy] = useState(false)

  async function savePreference(wicketsEnabled: boolean) {
    setBusy(true)
    setPreference((current) => ({ ...current, error: '' }))
    try {
      const preference = await apiPut<MatchNotificationPreferenceResponse>(
        `/matches/${matchId}/notifications`,
        { wicketsEnabled },
      )
      setPreference({ enabled: preference.wicketsEnabled, error: '' })
      try {
        localStorage.setItem(
          getPreferenceStorageKey(userId, matchId),
          String(preference.wicketsEnabled),
        )
      } catch {
        setPreference({
          enabled: preference.wicketsEnabled,
          error: 'The server saved this preference, but this browser could not remember it for next time.',
        })
      }
    } catch (error) {
      setPreference((current) => ({
        ...current,
        error: error instanceof Error ? error.message : 'Could not save this match’s wicket alert preference.',
      }))
    } finally {
      setBusy(false)
    }
  }

  const enabled = preference.enabled

  return (
    <div className="match-wicket-alert">
      <span>{enabled === null ? 'Wicket alerts not set on this device' : enabled ? 'Wicket alerts on' : 'Wicket alerts off'}</span>
      {enabled === null ? (
        <>
          <button type="button" disabled={busy} onClick={() => { void savePreference(true) }}>Enable</button>
          <button type="button" disabled={busy} onClick={() => { void savePreference(false) }}>Turn off</button>
        </>
      ) : (
        <button
          type="button"
          disabled={busy}
          aria-pressed={enabled}
          onClick={() => { void savePreference(!enabled) }}
        >
          {busy ? 'Saving…' : enabled ? 'Turn off' : 'Turn on'}
        </button>
      )}
      {preference.error && <span className="match-alert-error" role="alert">{preference.error}</span>}
    </div>
  )
}
