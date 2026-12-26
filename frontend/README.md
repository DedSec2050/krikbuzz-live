# Krikbuzz frontend

Responsive cricket scores landing page with login, registration, and a protected match centre. The UI uses Tailwind CSS, and Zustand manages the signed-in user and access-token lifecycle.

## Pages and roles

- `/` is the public “The game is on” landing page with fixtures and scores.
- `/match-centre` requires a signed-in session and restores the session from the refresh cookie when needed.
- Fans get predictions, leaderboard, Ask the Match, and writable fan chat.
- Admins get a live operations overview, ball feed, leaderboard, Ask the Match, and read-only fan chat. Fan-only actions are not shown to admins; backend role checks remain authoritative.
- Successful login and registration open the match centre. Its header links back to the public landing page.
- The chat composer locally masks recognized English, Hindi, and Hinglish profanity, shows a moderation notice, and does not send that message to the API. After four blocked attempts, chat is paused for one minute. Backend AI moderation remains authoritative for other content and rejected messages are not persisted.

## Run locally

```sh
npm install
npm run dev
```

The Vite dev server runs on port `3000`. Copy `.env.example` to `.env.local` if your Spring API or WebSocket uses a different address. The app expects:

- `POST /api/auth/login` with `{ "email", "password" }`
- `POST /api/auth/signup` with `{ "name", "email", "password" }`
- `POST /api/auth/refresh` with the refresh token in an HttpOnly cookie
- `POST /api/auth/logout` to revoke the refresh token and clear its cookie

Authentication responses return `{ "token", "user": { "id", "name", "email", "role" } }`. Refresh is an HttpOnly cookie; the access token stays in memory and is renewed one minute before its JWT expiry. The backend must allow credentialed CORS from `http://localhost:3000`. Live scores use `/api/matches` and `/api/matches/{id}/balls`; the WebSocket endpoint is `/ws`.

For the current split backend/data Compose setup and startup commands, follow the repository-root [deployment guide](../infra/README.md). It starts PostgreSQL and Redis from `infra/docker-compose.data.yaml` and the backend separately from `infra/docker-compose.yaml`.
