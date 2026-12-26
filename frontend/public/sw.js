self.addEventListener('push', (event) => {
  let payload = {}
  try {
    payload = event.data ? event.data.json() : {}
  } catch {
    payload = { title: 'Krikbuzz', body: 'A new match update is available.' }
  }

  const options = {
    body: payload.body || 'A new match update is available.',
    tag: payload.tag || 'krikbuzz-match-update',
    data: payload.data || {},
  }
  event.waitUntil(self.registration.showNotification(payload.title || 'Krikbuzz', options))
})

self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  const dataUrl = event.notification.data && event.notification.data.url
  let target = new URL(dataUrl || '/', self.location.origin)
  if (target.origin !== self.location.origin) target = new URL('/', self.location.origin)
  target.hash = '/match-centre'

  event.waitUntil(self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then(async (windows) => {
    const existing = windows.find((client) => new URL(client.url).origin === target.origin)
    if (existing) {
      await existing.navigate(target.href)
      return existing.focus()
    }
    return self.clients.openWindow(target.href)
  }))
})
