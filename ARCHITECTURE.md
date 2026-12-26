# Krikbuzz Live architecture

This guide describes the current implementation and how to develop, test, and run it. Treat the source code and Flyway migrations as authoritative when implementation details change.

## System overview

Krikbuzz Live is a single-page React application backed by a Spring Boot API. PostgreSQL stores durable application and match data. Redis supports cross-instance live event fan-out and chat rate limiting.

```mermaid
flowchart LR
    Browser["Browser<br/>React + TypeScript + Zustand"]
    API["Spring Boot backend<br/>REST API + WebSocket"]
    PG[("PostgreSQL<br/>durable state")]
    Redis[("Redis<br/>Pub/Sub + rate limits")]
    AI["Optional AI providers<br/>commentary, Ask Match, moderation"]
    Push["Browser push services<br/>VAPID / Web Push"]

    Browser -->|"HTTPS JSON<br/>JWT access token"| API
    Browser <-->|"WSS /ws<br/>match events, chat, commentary"| API
    API <-->|"JPA + Flyway"| PG
    API <-->|"Pub/Sub + rate limiting"| Redis
    API <-->|"optional outbound requests"| AI
    API -->|"queued wicket notifications"| Push
    Push -->|"browser notification"| Browser
```

### Main components

| Component | Responsibility |
| --- | --- |
| `frontend/` | React 19, TypeScript, Vite, Tailwind CSS, and Zustand. Provides public pages, authentication, and the live match centre. |
| `identity/` | Signup/login, JWT access tokens, refresh-token lifecycle, and role-based authorization. |
| `match/` | Match and innings queries, scoring, simulator, durable event outbox, and push-notification preferences/deliveries. |
| `websocket/` | Authenticated match WebSocket connections, replay, local session fan-out, and Redis Pub/Sub integration. |
| `chat/` | Match chat history and writes, moderation integration, rate limiting, and WebSocket fan-out. |
| `prediction/` | Over-run predictions, scoring, and match leaderboard. |
| `ai/` | Ask Match responses and generated commentary, including persistence and replay. |
| `health/` | Basic application health endpoint. |
| `config/` | Shared Spring configuration, security, persistence, and Redis wiring. |

The frontend is a small SPA with hash-based navigation (for example `/#/match-centre`). Its API and WebSocket base URLs are configured independently.

## Request and event flows

### Match ball and live updates

The database is the source of truth. A ball is committed together with match state and the outbox records needed for downstream work. This avoids relying on an in-memory event as the only record of a committed delivery.

```mermaid
sequenceDiagram
    participant Engine as Match engine
    participant DB as PostgreSQL
    participant Worker as Outbox workers
    participant Redis
    participant Nodes as Backend instances
    participant Browser
    participant AI as AI provider

    Engine->>DB: Save ball, update innings/match, score completed-over prediction
    Engine->>DB: Insert ball-recorded and applicable follow-up outbox events
    Note over Engine,DB: All writes participate in the ball transaction
    DB-->>Worker: Committed pending outbox work
    Worker->>Redis: Publish live ball event
    Redis-->>Nodes: Deliver Pub/Sub event to subscribed instances
    Nodes-->>Browser: WebSocket event (type: ball)
    Worker->>AI: Generate commentary when enabled
    AI-->>Worker: Commentary result
    Worker->>DB: Persist commentary and its publication event
    Worker->>Redis: Publish commentary event
    Redis-->>Nodes: Deliver commentary to subscribed instances
    Nodes-->>Browser: WebSocket event (type: commentary)
    Worker->>DB: Claim and track wicket push deliveries when applicable
```

The frontend uses the match's last ball sequence when reconnecting. The backend replays missed balls and commentary from PostgreSQL, then sends subsequent live events. The HTTP ball-history endpoint can also recover a sequence gap. Redis Pub/Sub is a delivery mechanism, not durable history; replay comes from PostgreSQL.

The WebSocket endpoint is `/ws`. The handshake requires a valid access token, `matchId`, and a non-negative `since` sequence query parameter. Browser clients send the `krikbuzz` and `bearer.<access-token>` WebSocket subprotocols; `commentarySince` is optional and defaults to `0`. The connection is server-to-client for live events; sending a text message from the client is not a supported operation.

### Authentication

The API returns a short-lived access JWT and sets a refresh token in an HttpOnly cookie named `krikbuzz_refresh`. The refresh token is stored server-side as a hash and can be revoked. The frontend keeps the access token in memory and sends it as a bearer token; API requests include credentials so the refresh cookie is available. Production must serve the cookie over HTTPS (`AUTH_REFRESH_COOKIE_SECURE=true`).

Role checks are applied by Spring Security. `FAN` users can submit chat messages and predictions; `FAN` and `ADMIN` users can read chat and leaderboards. Authentication and route access not called out in this guide are governed by the backend security configuration.

## HTTP API map

The API base path is `/api`. Bodies and responses are JSON unless an endpoint returns no content. `matchId` and other IDs are UUIDs.

| Method and path | Purpose |
| --- | --- |
| `POST /auth/signup` | Create an account; returns `201`, an auth response, and the refresh cookie. |
| `POST /auth/login` | Authenticate; returns an auth response and refresh cookie. |
| `POST /auth/refresh` | Exchange the refresh cookie for a new access token/session. |
| `POST /auth/logout` | Revoke the refresh token and clear the cookie; returns `204`. |
| `GET /health` | Basic health response. |
| `GET /matches` | List matches and current innings summaries. |
| `GET /matches/{id}/balls?since={sequence}` | Return balls after the supplied sequence; `since` defaults to `0`. |
| `GET /matches/{id}/commentary?since={sequence}&limit={count}` | Page persisted commentary; defaults are `since=0` and `limit=50`. |
| `GET /matches/{matchId}/chat` | Read match chat history. |
| `POST /matches/{matchId}/chat` | Send a chat message as a fan; returns `201`. |
| `POST /matches/{matchId}/predictions` | Submit a prediction as a fan; returns `201`. |
| `GET /matches/{matchId}/leaderboard` | Read match prediction standings. |
| `POST /matches/{matchId}/ask` | Ask a question about the match. |
| `GET /notifications/vapid-public-key` | Retrieve the configured Web Push public key; unavailable when push is not configured. |
| `POST /notifications/push-subscriptions` | Register the authenticated user's browser push subscription; returns `201`. |
| `DELETE /notifications/push-subscriptions?endpoint={url}` | Remove the authenticated user's subscription; returns `204`. |
| `PUT /matches/{matchId}/notifications` | Update the authenticated user's notification preference for a match. |

The backend's interactive API documentation, where enabled, is separate from this architecture guide. For request DTOs, validation rules, and exact response shapes, use the controller and DTO source as the definitive reference.

## Data model

Flyway migrations in `backend/krikbuzz-live/src/main/resources/db/migration/` define the relational schema. The diagram focuses on the principal foreign-key relationships; it omits individual columns and indexes.

```mermaid
erDiagram
    USERS ||--o{ REFRESH_TOKENS : owns
    USERS ||--o{ PREDICTIONS : submits
    USERS ||--o{ CHAT_MESSAGES : writes
    USERS ||--o{ PUSH_SUBSCRIPTIONS : registers
    USERS ||--o{ MATCH_NOTIFICATION_PREFERENCES : configures

    MATCHES ||--o{ MATCH_INNINGS : contains
    MATCH_INNINGS ||--o{ BALLS : contains
    MATCHES ||--o{ PREDICTIONS : receives
    MATCH_INNINGS ||--o{ PREDICTIONS : scores
    MATCHES ||--o{ CHAT_MESSAGES : hosts
    MATCHES ||--o{ AI_COMMENTARY : has
    BALLS ||--o| AI_COMMENTARY : describes
    MATCHES ||--o{ EVENT_OUTBOX : emits
    MATCHES ||--o{ MATCH_NOTIFICATION_PREFERENCES : configures

    EVENT_OUTBOX ||--o{ PUSH_NOTIFICATION_DELIVERIES : schedules
    PUSH_SUBSCRIPTIONS ||--o{ PUSH_NOTIFICATION_DELIVERIES : receives

    USERS {
        uuid id PK
        string name
        string email UK
        string password_hash
        string role
    }
    MATCHES {
        uuid id PK
        string home_team
        string away_team
        string venue
        string status
        int current_innings
        long last_ball_seq
    }
    MATCH_INNINGS {
        uuid id PK
        uuid match_id FK
        int innings_number
        string batting_team
        string bowling_team
        int total_runs
        int wickets
        int legal_balls
    }
    BALLS {
        uuid id PK
        uuid match_id FK
        uuid innings_id FK
        long sequence_number
        int over_number
        string striker
        string non_striker
        string bowler
        string wicket_type
        string dismissed_batter
    }
    PREDICTIONS {
        uuid id PK
        uuid user_id FK
        uuid match_id FK
        uuid innings_id FK
        int over_number
        string bucket
        int points
    }
    CHAT_MESSAGES {
        uuid id PK
        uuid match_id FK
        uuid user_id FK
        string message_text
        datetime created_at
    }
    AI_COMMENTARY {
        uuid id PK
        uuid match_id FK
        uuid ball_id
        string commentary_text
    }
    REFRESH_TOKENS {
        uuid id PK
        uuid user_id FK
        string token_hash UK
        datetime expires_at
        datetime revoked_at
    }
    EVENT_OUTBOX {
        uuid id PK
        uuid match_id FK
        string event_type
        string aggregate_type
        uuid aggregate_id
        long sequence_number
        string status
    }
    PUSH_SUBSCRIPTIONS {
        uuid id PK
        uuid user_id FK
        string endpoint UK
        string p256dh
        string auth
    }
    MATCH_NOTIFICATION_PREFERENCES {
        uuid id PK
        uuid user_id FK
        uuid match_id FK
        boolean wickets_enabled
    }
    PUSH_NOTIFICATION_DELIVERIES {
        uuid id PK
        uuid outbox_event_id FK
        uuid subscription_id FK
        string status
        int attempts
    }
```

### Modeling notes and trade-offs

- **PostgreSQL is authoritative.** Match state, users, predictions, chat, commentary, outbox records, and push delivery state are durable. Redis is used for Pub/Sub and rate limiting, so a Redis event is not a replacement for database replay.
- **Names are stored as strings.** Team and player names on matches, innings, and balls are snapshots rather than foreign keys to normalized team/player/roster tables. This keeps the simulator and match records simple, but makes canonical identity, roster changes, and cross-match player statistics harder to model.
- **Ball ordering is explicit.** A match-wide sequence number is unique per match; innings also own their ball rows through a composite relationship. This supports deterministic replay and protects against attaching a ball to an innings in another match.
- **Predictions are constrained by unique user/match/innings/over.** The stored bucket is evaluated when an over completes, and points/status are updated instead of replacing prediction history.
- **Outbox processing is eventually consistent.** The ball and outbox row commit together; workers publish or process follow-up tasks afterward. This protects against lost work during a process restart, at the cost of asynchronous updates, retries, and operational state to monitor.
- **Refresh sessions are revocable while access tokens remain stateless.** Hashed refresh-token rows allow logout/revocation without storing bearer credentials in plaintext; short-lived access tokens reduce the window before a revoked session stops being accepted.
- **AI and push are optional integrations.** They can be disabled or left unconfigured; enabling them adds external-service availability, credentials, latency, and retry considerations.

## Configuration and deployment

### Local configuration

Backend properties are split between `application.properties`, `application-local.properties`, and `application-prod.properties`. The local profile expects working PostgreSQL and Redis connections. Do not commit credentials; use environment variables or a local ignored `.env`.

The backend uses Flyway on startup and Hibernate schema validation (`ddl-auto=validate`). Add a new versioned migration for schema changes; do not edit an already-applied migration. The `scripts/sync-properties-to-env.ps1` and `.sh` scripts can merge Spring properties into `.env`; they exclude `spring.profiles.active` and preserve existing values by default. See [infra/README.md](infra/README.md) for options and deployment details.

The important runtime settings include database and Redis connection values, JWT and admin bootstrap credentials, allowed frontend and WebSocket origins, simulator enablement, AI provider settings, and Web Push/VAPID settings. Keep optional integrations disabled until their credentials and origin configuration are ready.

### Container layout

The backend and stateful data services have separate Compose files:

- `infra/docker-compose.data.yaml` runs PostgreSQL and Redis with named persistent volumes.
- `infra/docker-compose.yaml` runs the backend on the shared external `krikbuzz-network`.

Create the shared network once, start the data stack, then start the backend. From the repository root, the main commands are:

```powershell
podman network create krikbuzz-network
podman compose --env-file .env -f infra\docker-compose.data.yaml up -d
podman compose --env-file .env.deploy -f infra\docker-compose.yaml up --build -d
```

Use the corresponding `down` commands without `-v` to stop services while preserving database and Redis volumes. Replace `podman` with `docker` when using Docker Compose. The backend container listens on port `8080`; Compose binds it to localhost for a TLS reverse proxy. Forward WebSocket upgrades through the proxy as well as HTTPS API requests.

The backend image uses a multi-stage Java 25 build and runs as a non-root user with the `prod` profile. The GitHub Actions workflow `.github/workflows/publish-backend-image.yml` builds only the backend and publishes on pushes to `dev`. It requires `DOCKERHUB_USERNAME` and `DOCKERHUB_TOKEN` repository secrets. See [infra/README.md](infra/README.md) before deploying or publishing.

## Developer guide

### Prerequisites

- Java 25 and the included Maven wrapper for backend work.
- Node.js and npm for the frontend.
- PostgreSQL and Redis for running the full application locally; use the data Compose file if preferred.
- A Docker-compatible runtime may be needed by integration tests that use Testcontainers.

### Start the backend

Configure local database, Redis, and required application values first. From PowerShell:

```powershell
cd backend\krikbuzz-live
.\mvnw.cmd spring-boot:run
```

The application listens on port `8080`. Startup runs Flyway migrations before Hibernate validates the schema. The base development properties enable the simulator and AI commentary; check profile overrides and disable either feature when you do not want those background behaviors.

Run backend tests from the same directory:

```powershell
.\mvnw.cmd test
```

### Start the frontend

In another terminal:

```powershell
cd frontend
npm ci
npm run dev
```

The Vite development server uses port `3000`. Defaults point to `http://localhost:8080/api` and `ws://localhost:8080/ws`. Override them in `frontend/.env.local` when the backend uses another address:

```dotenv
VITE_API_URL=http://localhost:8080/api
VITE_WS_URL=ws://localhost:8080/ws
```

Useful frontend checks:

```powershell
npm run lint
npm run build
```

### Making changes

1. Keep HTTP controllers thin; put validation and business rules in the owning module's service.
2. Keep persistent schema changes in a new Flyway migration and update the relevant entity/repository in the same change.
3. Use PostgreSQL as the durable record. For work that must follow a committed match mutation, write an outbox event in the same transaction rather than relying only on an in-process callback.
4. Preserve replay ordering when changing live event payloads or sequence handling. Update both the REST replay path and WebSocket consumer as needed.
5. Add focused tests for new behavior. Run the relevant backend tests or frontend lint/build, then review `git diff --check`.
6. Never commit `.env`, provider credentials, signing keys, or production secrets.

## Operational cautions

- Do not use `compose down -v` unless you intend to delete persistent volumes.
- Use `postgres` and `redis` as service hostnames from the backend container; `localhost` inside a container refers to that container.
- Configure exact HTTPS frontend origins for CORS and WebSocket origin checks.
- Use strong deployment-only values for JWT, database, Redis, and admin credentials. Do not rely on development defaults in production.
- Redis Pub/Sub does not retain messages. If a browser misses an update, reconnect/replay from PostgreSQL rather than treating Redis as the event log.
