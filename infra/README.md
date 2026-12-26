# Backend container deployment

The backend image uses Java 25, runs as a non-root user, and starts with the Spring `prod` profile. The backend and data services have separate Compose files and share the external `krikbuzz-network`. PostgreSQL and Redis are not published to the host; only the backend is bound to localhost for a TLS reverse proxy.

## Configure

1. If the root `.env` does not exist, copy `.env.example` to `.env`. If it already exists, merge only the missing variable names; do not overwrite existing credentials.
2. Set strong unique values for `DB_PASSWORD`, `REDIS_PASSWORD`, `ADMIN_PASSWORD`, and `JWT_SECRET`. Generate a JWT key with `openssl rand -base64 32`.
3. Use `postgres` as the hostname in `DB_URL` and `redis` for `REDIS_HOST`; these are the service names on the shared Compose network. Set `FRONTEND_URL`, `CORS_ALLOWED_ORIGINS`, and `WEBSOCKET_ALLOWED_ORIGINS` to the frontend's exact HTTPS origin.
4. Keep optional AI and push features disabled unless their provider credentials are configured. For push, provide the VAPID public/private key pair and a `VAPID_SUBJECT`.
5. Store `.env` securely on the deployment host; do not commit it. For orchestrators, pass the same variables through the platform's secret manager instead of baking them into the image.

The sync scripts read `application.properties` and `application-local.properties`, with local-profile values taking precedence for duplicate properties. They exclude `spring.profiles.active`, use matching environment-variable names from the production profile where available, and convert other property names using Spring Boot's environment-variable naming rules (uppercase, dots to underscores, and hyphens removed). Compose passes the resulting `.env` variables into the backend container.

To add missing values to the root `.env` without replacing existing values:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\sync-properties-to-env.ps1
```

Use `-WhatIf` to preview, `-FillEmpty` to populate existing blank entries, or `-Overwrite` to replace existing values with the property-file values. The script prints variable names and counts, never their values.

The equivalent Bash script works in Bash, Git Bash, and Linux:

```bash
bash ./scripts/sync-properties-to-env.sh
```

Use `--what-if` to preview, `--fill-empty` to populate blank entries, or `--overwrite` to replace existing values with property-file values. It also preserves existing values by default and never prints them.

## Remote VM deployment

Use the root `.env` for PostgreSQL and Redis and `.env.deploy` for backend runtime settings. Keep both out of version control; keep `DB_USERNAME`, `DB_PASSWORD`, and `REDIS_PASSWORD` consistent between them. Copy `.env.deploy` to the VM over SSH. PostgreSQL and Redis should not be exposed publicly.

After the data services are running, the HTTPS setup script uses the existing `.env.deploy`, binds the backend to `127.0.0.1:8080`, and configures Nginx TLS for `https://krikbuzz-backend.200630.xyz`. Copy and run it from the VM directory containing `.env.deploy`:

```bash
scp scripts/setup-https.sh azureuser@172.198.141.191:/tmp/setup-https.sh
ssh azureuser@172.198.141.191 'cd ~/krikbuzz-live-deploy && sudo bash /tmp/setup-https.sh'
```

Allow inbound TCP ports 80 and 443 in the Azure network security group. If Cloudflare proxying is enabled, use Full (strict) after the Let's Encrypt certificate is issued.

## Start the data services and backend separately

For manual deployment from the repository root, create the shared network once:

```powershell
podman network create krikbuzz-network
```

If the network already exists, skip that command. Start PostgreSQL and Redis first:

```powershell
podman compose --env-file .env -f infra\docker-compose.data.yaml up -d
```

Wait until both data services report `healthy` in the data stack's `ps` output, then build and start the backend:

```powershell
podman compose --env-file .env.deploy -f infra\docker-compose.yaml up --build -d
```

Check each stack and follow backend logs with:

```powershell
podman compose --env-file .env -f infra\docker-compose.data.yaml ps
podman compose --env-file .env.deploy -f infra\docker-compose.yaml ps
podman compose --env-file .env.deploy -f infra\docker-compose.yaml logs -f backend
```

For Docker, replace `podman` with `docker` in the network and Compose commands. The backend listens on port `8080` inside its container and is mapped to `127.0.0.1:${BACKEND_PORT}` on the host. Configure a TLS reverse proxy to forward HTTP and WebSocket traffic to that port. Database migrations run through Flyway on application startup; persistent data is stored in named Compose volumes.

Stop the backend and data services separately, without removing persistent volumes:

```powershell
podman compose --env-file .env.deploy -f infra\docker-compose.yaml down
podman compose --env-file .env -f infra\docker-compose.data.yaml down
```

## Publish the backend image to Docker Hub

Create a public Docker Hub repository named `krikbuzz-live-backend`. In the GitHub repository, add these Actions secrets under **Settings > Secrets and variables > Actions**:

- `DOCKERHUB_USERNAME`: your Docker Hub username
- `DOCKERHUB_TOKEN`: a Docker Hub access token with permission to push images

The workflow at `.github/workflows/publish-backend-image.yml` runs on every push to the `dev` branch. It builds only `backend/krikbuzz-live` and publishes `latest`, `dev`, and commit-specific `sha-<commit>` tags. The Dockerfile skips Maven tests; run the backend test suite separately before publishing when required.

Production frontend builds default to `https://krikbuzz-backend.200630.xyz/api` and `wss://krikbuzz-backend.200630.xyz/ws`; override `VITE_API_URL` or `VITE_WS_URL` in the frontend build environment if the API domain changes.
