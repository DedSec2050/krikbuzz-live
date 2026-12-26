#!/usr/bin/env bash
set -euo pipefail

readonly DOMAIN="krikbuzz-backend.200630.xyz"
readonly DEPLOY_USER="azureuser"
readonly DEPLOY_DIRECTORY_NAME="krikbuzz-live-deploy"
readonly CONTAINER_NAME="krikbuzz-backend"
readonly CONTAINER_IMAGE="docker.io/marsalsoren/krikbuzz-live-backend:latest"
readonly BACKEND_PORT="8080"
readonly ACME_WEBROOT="/var/www/letsencrypt"
readonly SITE_FILE="/etc/nginx/sites-available/krikbuzz-live"
readonly SITE_LINK="/etc/nginx/sites-enabled/krikbuzz-live"
readonly MANAGED_MARKER="# Managed by Krikbuzz Live HTTPS setup script"
readonly LEGACY_MARKER="# Managed by Krikbuzz Live port-80 exposure script"

usage() {
  printf '%s\n' \
    "Usage: sudo bash setup-https.sh" \
    "Run this on the VM. It moves the backend to localhost:8080 and configures Nginx TLS."
}

fail() {
  printf 'Error: %s\n' "$1" >&2
  exit 1
}

if [[ "${1:-}" == "--help" || "${1:-}" == "-h" ]]; then
  usage
  exit 0
fi

if (($# > 0)); then
  usage >&2
  exit 2
fi

if ((EUID != 0)); then
  fail "Run on the VM with sudo: sudo bash setup-https.sh"
fi

for command_name in apt-get systemctl getent runuser curl; do
  if ! command -v "$command_name" >/dev/null 2>&1; then
    fail "Required command not found: $command_name"
  fi
done

if ! getent passwd "$DEPLOY_USER" >/dev/null; then
  fail "Deployment account '$DEPLOY_USER' does not exist on this VM."
fi

DEPLOY_HOME="$(getent passwd "$DEPLOY_USER" | cut -d: -f6)"
DEPLOY_UID="$(id -u "$DEPLOY_USER")"
DEPLOY_DIRECTORY="$DEPLOY_HOME/$DEPLOY_DIRECTORY_NAME"
BACKEND_ENV_FILE="$PWD/.env.deploy"
RUNTIME_DIRECTORY="/run/user/$DEPLOY_UID"

if [[ ! -f "$BACKEND_ENV_FILE" ]]; then
  fail "Backend environment file not found: $BACKEND_ENV_FILE"
fi

if ! command -v podman >/dev/null 2>&1; then
  fail "Podman is not installed. Install the backend deployment prerequisites first."
fi

apt-get update
apt-get install -y ca-certificates certbot curl nginx

if [[ -e "$SITE_FILE" ]] &&
  ! grep -Fqx "$MANAGED_MARKER" "$SITE_FILE" &&
  ! grep -Fqx "$LEGACY_MARKER" "$SITE_FILE"; then
  fail "Refusing to overwrite an unmanaged Nginx site: $SITE_FILE"
fi
if [[ -L "$SITE_LINK" ]]; then
  if [[ "$(readlink -f "$SITE_LINK")" != "$SITE_FILE" ]]; then
    fail "Refusing to replace an Nginx link that points elsewhere: $SITE_LINK"
  fi
elif [[ -e "$SITE_LINK" ]]; then
  fail "Refusing to replace an unmanaged Nginx path: $SITE_LINK"
fi

if command -v loginctl >/dev/null 2>&1; then
  loginctl enable-linger "$DEPLOY_USER"
fi
systemctl start "user@$DEPLOY_UID.service"
if [[ ! -d "$RUNTIME_DIRECTORY" ]]; then
  fail "Rootless Podman runtime directory is unavailable: $RUNTIME_DIRECTORY"
fi

run_as_deploy_user() {
  runuser -u "$DEPLOY_USER" -- env \
    HOME="$DEPLOY_HOME" \
    USER="$DEPLOY_USER" \
    LOGNAME="$DEPLOY_USER" \
    XDG_RUNTIME_DIR="$RUNTIME_DIRECTORY" \
    DBUS_SESSION_BUS_ADDRESS="unix:path=$RUNTIME_DIRECTORY/bus" \
    PATH="/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin" \
    "$@"
}

if ! run_as_deploy_user podman network exists krikbuzz-network; then
  fail "Podman network 'krikbuzz-network' is missing. Start the data services before running this script."
fi

printf '%s\n' "Starting the backend on localhost:$BACKEND_PORT using the existing .env.deploy..."
run_as_deploy_user podman run \
  --replace \
  --name "$CONTAINER_NAME" \
  --network krikbuzz-network \
  --restart unless-stopped \
  --env-file "$BACKEND_ENV_FILE" \
  -p "127.0.0.1:$BACKEND_PORT:8080" \
  -e SPRING_PROFILES_ACTIVE=prod \
  -d \
  "$CONTAINER_IMAGE"

backend_ready=false
for attempt in {1..60}; do
  if curl --fail --silent --max-time 5 "http://127.0.0.1:$BACKEND_PORT/api/health" >/dev/null; then
    backend_ready=true
    break
  fi
  sleep 5
done
if [[ "$backend_ready" != "true" ]]; then
  fail "Backend did not become healthy on localhost:$BACKEND_PORT. Check its Podman logs."
fi

mkdir -p "$ACME_WEBROOT"
if command -v ufw >/dev/null 2>&1 && ufw status 2>/dev/null | grep -q '^Status: active'; then
  ufw allow 80/tcp
  ufw allow 443/tcp
fi

if [[ -e "$SITE_FILE" ]]; then
  if ! grep -Fqx "$MANAGED_MARKER" "$SITE_FILE" && ! grep -Fqx "$LEGACY_MARKER" "$SITE_FILE"; then
    fail "Refusing to overwrite an unmanaged Nginx site: $SITE_FILE"
  fi
  SITE_BACKUP="$(mktemp)"
  cp -a "$SITE_FILE" "$SITE_BACKUP"
else
  SITE_BACKUP=""
fi

if [[ -L "$SITE_LINK" ]]; then
  SITE_LINK_TARGET="$(readlink -f "$SITE_LINK")"
  if [[ "$SITE_LINK_TARGET" != "$SITE_FILE" ]]; then
    fail "Refusing to replace an Nginx link that points elsewhere: $SITE_LINK"
  fi
elif [[ -e "$SITE_LINK" ]]; then
  fail "Refusing to replace an unmanaged Nginx path: $SITE_LINK"
fi

SITE_EXISTED=false
if [[ -n "$SITE_BACKUP" ]]; then
  SITE_EXISTED=true
fi
SITE_LINK_CREATED=false
SITE_CHANGED=false

rollback_nginx_on_error() {
  local exit_code=$?
  trap - EXIT
  if ((exit_code != 0)) && [[ "$SITE_CHANGED" == "true" ]]; then
    printf '%s\n' "Setup failed; restoring the previous managed Nginx site." >&2
    if [[ "$SITE_EXISTED" == "true" ]]; then
      if ! cp -a "$SITE_BACKUP" "$SITE_FILE"; then
        printf 'Could not restore the previous Nginx site from %s\n' "$SITE_BACKUP" >&2
      fi
    else
      rm -f "$SITE_FILE"
    fi
    if [[ "$SITE_LINK_CREATED" == "true" ]]; then
      rm -f "$SITE_LINK"
    fi
    if nginx -t >/dev/null 2>&1; then
      systemctl reload nginx || printf '%s\n' "Nginx reload failed during rollback." >&2
    fi
    printf '%s\n' "The backend remains bound to localhost; resolve the error and rerun this script." >&2
  fi
  if [[ -n "$SITE_BACKUP" ]]; then
    rm -f "$SITE_BACKUP"
  fi
  exit "$exit_code"
}
trap rollback_nginx_on_error EXIT

write_nginx_site() {
  local tls_ready="$1"
  cat > "$SITE_FILE" <<EOF
$MANAGED_MARKER
map \$http_upgrade \$krikbuzz_connection_upgrade {
    default upgrade;
    ''      close;
}

server {
    listen 80;
    server_name $DOMAIN;

    location ^~ /.well-known/acme-challenge/ {
        root $ACME_WEBROOT;
    }

EOF

  if [[ "$tls_ready" == "true" ]]; then
    cat >> "$SITE_FILE" <<EOF
    location / {
        return 301 https://\$host\$request_uri;
    }
}

server {
    listen 443 ssl;
    server_name $DOMAIN;

    ssl_certificate /etc/letsencrypt/live/$DOMAIN/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/$DOMAIN/privkey.pem;
    ssl_protocols TLSv1.2 TLSv1.3;
    add_header Strict-Transport-Security "max-age=31536000" always;

    location / {
        proxy_pass http://127.0.0.1:$BACKEND_PORT;
        proxy_http_version 1.1;
        proxy_set_header Host \$host;
        proxy_set_header X-Real-IP \$remote_addr;
        proxy_set_header X-Forwarded-For \$proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto https;
        proxy_set_header Upgrade \$http_upgrade;
        proxy_set_header Connection \$krikbuzz_connection_upgrade;
        proxy_read_timeout 3600s;
    }
}
EOF
  else
    cat >> "$SITE_FILE" <<EOF
    location / {
        return 503;
    }
}
EOF
  fi

  chown root:root "$SITE_FILE"
  chmod 0644 "$SITE_FILE"
}

verify_acme_webroot() {
  local probe_file probe_name probe_content probe_response
  probe_content="krikbuzz-acme-webroot-ok"
  mkdir -p "$ACME_WEBROOT/.well-known/acme-challenge"
  chmod 0755 "$ACME_WEBROOT" "$ACME_WEBROOT/.well-known" "$ACME_WEBROOT/.well-known/acme-challenge"
  probe_file="$(mktemp "$ACME_WEBROOT/.well-known/acme-challenge/probe.XXXXXX")"
  probe_name="${probe_file##*/}"
  printf '%s' "$probe_content" > "$probe_file"
  chmod 0644 "$probe_file"

  if ! probe_response="$(curl --fail --silent --show-error --max-time 10 \
    --resolve "$DOMAIN:80:127.0.0.1" \
    "http://$DOMAIN/.well-known/acme-challenge/$probe_name")"; then
    rm -f "$probe_file"
    fail "Nginx cannot serve the ACME challenge from $ACME_WEBROOT."
  fi
  rm -f "$probe_file"
  if [[ "$probe_response" != "$probe_content" ]]; then
    fail "Nginx returned unexpected content for the ACME webroot check."
  fi
}

SITE_CHANGED=true
if [[ ! -L "$SITE_LINK" ]]; then
  ln -s "$SITE_FILE" "$SITE_LINK"
  SITE_LINK_CREATED=true
fi

if [[ -f "/etc/letsencrypt/live/$DOMAIN/fullchain.pem" && -f "/etc/letsencrypt/live/$DOMAIN/privkey.pem" ]]; then
  write_nginx_site true
  nginx -t
  systemctl enable --now nginx
else
  write_nginx_site false
  nginx -t
  systemctl enable --now nginx
  systemctl reload nginx
  verify_acme_webroot
  certbot certonly \
    --non-interactive \
    --agree-tos \
    --register-unsafely-without-email \
    --webroot \
    --webroot-path "$ACME_WEBROOT" \
    --domain "$DOMAIN"
  write_nginx_site true
  nginx -t
fi

mkdir -p /etc/letsencrypt/renewal-hooks/deploy
cat > /etc/letsencrypt/renewal-hooks/deploy/krikbuzz-reload-nginx <<'EOF'
#!/bin/sh
set -e
systemctl reload nginx
EOF
chown root:root /etc/letsencrypt/renewal-hooks/deploy/krikbuzz-reload-nginx
chmod 0755 /etc/letsencrypt/renewal-hooks/deploy/krikbuzz-reload-nginx

systemctl enable --now certbot.timer
systemctl reload nginx
curl --fail --silent --show-error --max-time 10 \
  --resolve "$DOMAIN:443:127.0.0.1" \
  "https://$DOMAIN/api/health" >/dev/null

SITE_CHANGED=false
printf 'HTTPS is ready: https://%s\n' "$DOMAIN"
printf '%s\n' "Ensure TCP ports 80 and 443 are allowed in the VM's cloud firewall/network security group."
