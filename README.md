<div align="center">

# 🏏 Krikbuzz Live

**Every ball. Every moment. All in one place.**

Live cricket scores, ball-by-ball updates, match chat, fan predictions, and match-aware AI features.

<a href="https://krikbuzz-live.200630.xyz/"><img src="https://img.shields.io/badge/OPEN%20LIVE%20APP-1F8A5B?style=for-the-badge&logo=cricket&logoColor=white" alt="Open the live app"></a>
<a href="https://krikbuzz-live.200630.xyz/docs"><img src="https://img.shields.io/badge/EXPLORE%20THE%20API-174A73?style=for-the-badge&logo=readthedocs&logoColor=white" alt="Explore API docs"></a>

</div>

[![Backend image workflow](https://img.shields.io/github/actions/workflow/status/DedSec2050/krikbuzz-live/publish-backend-image.yml?branch=dev&label=backend%20image)](https://github.com/DedSec2050/krikbuzz-live/actions/workflows/publish-backend-image.yml)
[![Java 25](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)](https://www.oracle.com/java/technologies/downloads/)
[![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![React 19](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)](https://react.dev/)
[![TypeScript](https://img.shields.io/badge/TypeScript-7-3178C6?logo=typescript&logoColor=white)](https://www.typescriptlang.org/)

> The image badge reports the Docker Hub publishing workflow on `dev`; it is not a test-suite badge. The current workflow builds and publishes the backend image only.

## Jump in

<table>
  <tr>
    <td align="center" width="50%">
      <h3>🏏 Follow the action</h3>
      <p>Live scores, match updates, chat, and fan predictions.</p>
      <a href="https://krikbuzz-live.200630.xyz/"><img src="https://img.shields.io/badge/VIEW%20LIVE%20MATCHES-1F8A5B?style=for-the-badge" alt="View live matches"></a>
    </td>
    <td align="center" width="50%">
      <h3>🧭 Build with Krikbuzz</h3>
      <p>Explore the interactive API and feature documentation.</p>
      <a href="https://krikbuzz-live.200630.xyz/docs"><img src="https://img.shields.io/badge/BROWSE%20API%20DOCS-174A73?style=for-the-badge" alt="Browse API docs"></a>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <h3>🛠️ Run it yourself</h3>
      <p>Set up the backend, database, and cache with the deployment guide.</p>
      <a href="infra/README.md"><img src="https://img.shields.io/badge/DEPLOYMENT%20GUIDE-6655A5?style=for-the-badge" alt="Read the deployment guide"></a>
    </td>
    <td align="center" width="50%">
      <h3>🏗️ Understand the system</h3>
      <p>See the architecture, data model, and design trade-offs.</p>
      <a href="ARCHITECTURE.md"><img src="https://img.shields.io/badge/ARCHITECTURE-485563?style=for-the-badge" alt="Read the architecture guide"></a>
    </td>
  </tr>
</table>

Backend health: [check the live service](https://krikbuzz-backend.200630.xyz/actuator/health) · Backend publishing: [workflow details](.github/workflows/publish-backend-image.yml)

## Features and status

| Feature | Status | Notes |
| --- | --- | --- |
| Match centre and live scores | Available | React match centre, REST snapshot/history endpoints, authenticated WebSocket updates, and PostgreSQL replay after reconnect. |
| Demo match simulator | Available, configurable | Controlled by `SIMULATOR_ENABLED`; disabled by the production Compose configuration. Local properties may enable it. |
| Fan accounts and admin role | Available | Signup creates fan accounts. The admin account is bootstrapped from `ADMIN_EMAIL` and `ADMIN_PASSWORD`. |
| Over predictions and leaderboard | Available | One prediction per user, match, innings, and eligible over; scores are calculated when an over completes. |
| Match chat | Available | Persisted chat, rate limiting, WebSocket delivery, and optional server-side Azure Content Safety moderation. |
| Ask Match | Optional integration | Requires Azure AI Foundry configuration. Numerical claims are checked against the available match context. |
| AI ball commentary | Optional integration | Requires commentary and Azure AI Foundry settings; generated commentary is persisted and replayable. |
| Wicket push notifications | Optional integration | Requires HTTPS (or localhost), browser permission, VAPID keys, and backend configuration. |
| Frontend endpoint documentation | Available | Browse the docs page at `/#/docs` when the frontend is running. |
| Backend image publishing | Available on `dev` | A push to `dev` publishes `latest`, `dev`, and `sha-<commit>` tags to the configured Docker Hub repository. |

“Available” describes code present in this repository; optional services still require valid local or deployment configuration.

## Quick start

### Requirements

- Java 25 for running and testing the backend outside containers.
- Node.js and npm for the frontend.
- Podman Compose or Docker Compose for the backend, PostgreSQL, and Redis containers.

To deploy the backend and data services to a Debian/Ubuntu VM, configure the root `.env` for PostgreSQL and Redis and `.env.deploy` for backend runtime settings. Start the data services and backend with the Podman Compose commands in [infra/README.md](infra/README.md), then copy and run [`scripts/setup-https.sh`](scripts/setup-https.sh) on the VM to configure HTTPS.

### Configure the backend containers

From the repository root, copy the tracked template to the ignored local environment file:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
if (-not (Test-Path .env.deploy)) { Copy-Item .env.example .env.deploy }
```

If `.env` already exists, preserve its credentials and merge any missing variable names from `.env.example`. Use `.env` for PostgreSQL and Redis settings, and `.env.deploy` for backend runtime settings. Keep `DB_USERNAME`, `DB_PASSWORD`, and `REDIS_PASSWORD` consistent across both files. Set `JWT_SECRET` and `ADMIN_PASSWORD` in `.env.deploy`; the admin password must be at least 12 characters. Generate a JWT secret, for example, with `openssl rand -base64 32`.

The root `.env.example` is the template for both Compose environment files and selects the `prod` profile. It intentionally does not contain passwords or provider keys. For local HTTP development, set `FRONTEND_URL`, `CORS_ALLOWED_ORIGINS`, and `WEBSOCKET_ALLOWED_ORIGINS` to `http://localhost:3000`, and set `AUTH_REFRESH_COOKIE_SECURE=false` in `.env.deploy` so the refresh cookie works over HTTP. Do not use those local-only settings in production.

Start the data services and backend as separate stacks:

```powershell
podman network create krikbuzz-network
podman compose --env-file .env -f infra\docker-compose.data.yaml up -d
podman compose --env-file .env.deploy -f infra\docker-compose.yaml up --build -d
```

If `krikbuzz-network` already exists, skip its creation. Replace `podman` with `docker` to use Docker Compose. Check the backend at <http://localhost:8080/api/health>. For logs, updates, and safe shutdown commands, see [infra/README.md](infra/README.md). Do not use `down -v` unless you intend to delete persistent data.

### Start the frontend

In another terminal:

```powershell
if (-not (Test-Path frontend\.env.local)) { Copy-Item frontend\.env.example frontend\.env.local }
Set-Location frontend
npm ci
npm run dev
```

Open <http://localhost:3000>. By default, Vite uses `http://localhost:8080/api` for REST and `ws://localhost:8080/ws` for WebSockets. Override those URLs in `frontend/.env.local` when needed.

### Run the checks

Backend, from `backend\krikbuzz-live`:

```powershell
.\mvnw.cmd test
```

Frontend, from `frontend`:

```powershell
npm run lint
npm run build
```

Some backend integration tests use Testcontainers and may require a working Docker-compatible runtime.

## Test logins

The repository does not ship a shared demo password or a pre-seeded fan account.

- **Fan:** create a local account at <http://localhost:3000/#/register>, then sign in at `/#/login`. Signup passwords must be 8–72 characters and no more than 72 UTF-8 bytes.
- **Admin (local test phase):** sign in with `admin@krikbuzz.local`. Use the `ADMIN_PASSWORD` value from your ignored root `.env`; keep the password out of tracked files and rotate it before production.

The backend creates the configured admin only when that email is not already in the database. Changing `ADMIN_PASSWORD` later does not reset an existing account's password. Keep `.env` local and never publish real test credentials in this README or commit them.

## AI feature and data-use log

This section documents what the current integrations send and persist. It is **not** a per-user AI request history, token counter, or cost dashboard; the application does not currently expose those usage analytics.

| Feature | Provider/configuration | Data sent to provider | App-side persistence |
| --- | --- | --- | --- |
| Ask Match | Azure AI Foundry; enable `AZURE_FOUNDRY_ENABLED` and provide its endpoint, API key, and deployment. | The fan's question and the match context assembled for that answer. | The answer is returned to the caller; the AI request/response is not saved as a usage record. |
| Ball commentary | Select `AI_COMMENTARY_MODE=ai` with `AI_COMMENTARY_ENABLED` and `AZURE_FOUNDRY_ENABLED` for Azure AI Foundry, or `AI_COMMENTARY_MODE=template` for local templates without an AI call. | AI mode sends recorded delivery facts, including player names and wicket details, to Azure. Template mode uses those same delivery facts locally. | Both modes save commentary in PostgreSQL and use the same replay and live WebSocket delivery to the frontend. |

Template mode includes varied delivery-aware lines for wickets, boundaries, runs, extras, and dot balls. It retains the recorded batter and bowler names, and does not make an AI provider request.
| Chat moderation | Azure Content Safety; enable `AZURE_CONTENT_SAFETY_ENABLED` and configure its endpoint/key. | The normalized submitted chat text is analyzed before it can be persisted. | Approved chat is stored as chat history; rejected messages are not saved. No moderation usage ledger is stored. |

If an integration is disabled, its corresponding provider call is not made. Do not send sensitive personal data in questions or chat. Review the configured provider's data handling terms before enabling an integration in a deployment.

## Configuration references

- Backend/container variables: [.env.example](.env.example)
- Frontend API and WebSocket variables: [frontend/.env.example](frontend/.env.example)
- PowerShell and Bash Spring-property sync scripts: [scripts/](scripts/)
- Deployment commands and Docker Hub publishing setup: [infra/README.md](infra/README.md)
- System diagram, data model, and trade-offs: [ARCHITECTURE.md](ARCHITECTURE.md)

## Backend image publishing

The GitHub Actions workflow runs only on pushes to `dev`. Add `DOCKERHUB_USERNAME` and `DOCKERHUB_TOKEN` as repository Actions secrets and create the public Docker Hub repository `krikbuzz-live-backend`. The workflow builds `backend/krikbuzz-live` and publishes `latest`, `dev`, and `sha-<commit>` tags. It does not publish images from `main`, and it does not run the test suites.

## Stack

- **Backend:** Spring Boot 4.2, Java 25, Spring Security, JPA, Flyway, PostgreSQL, Redis, and WebSockets.
- **Frontend:** React 19, TypeScript, Vite, Tailwind CSS, and Zustand.
- **Optional integrations:** Azure AI Foundry, Azure Content Safety, and browser Web Push.
