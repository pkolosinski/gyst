#!/usr/bin/env bash
# Verifies the live runtime: Postgres, Ktor /health, and PowerSync accepting a Ktor-issued token.
# Requires `just up`. Starts Ktor itself if nothing is listening on GYST_SERVER_PORT.
# An optional command runs against the healthy stack before Ktor is stopped.
set -euo pipefail

server_port="${GYST_SERVER_PORT:-8081}"
powersync_port="${GYST_POWERSYNC_PORT:-8080}"
server_url="http://localhost:${server_port}"

step() {
    ./scripts/run-quiet.sh "$@"
}

server_pid=""
server_log="$(mktemp)"
cleanup() {
    [ -n "$server_pid" ] && kill "$server_pid" 2>/dev/null || true
    rm -f "$server_log"
}
trap cleanup EXIT

wait_for_health() {
    for _ in $(seq 1 90); do
        curl -fsS -m 2 "${server_url}/health" >/dev/null 2>&1 && return 0
        sleep 1
    done
    echo "Ktor did not become healthy at ${server_url}/health. Server log:" >&2
    cat "$server_log" >&2
    return 1
}

if ! curl -fsS -m 2 "${server_url}/health" >/dev/null 2>&1; then
    ./gradlew :server:app:run --quiet >"$server_log" 2>&1 &
    server_pid=$!
fi

powersync_accepts_token() {
    local response token status
    response="$(curl -fsS -m 5 "${server_url}/api/auth/powersync-token")"
    token="$(printf '%s' "$response" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')"
    [ -n "$token" ] || { echo "no token in response: $response" >&2; return 1; }
    # A valid token opens the sync stream (200, then curl times out); a rejected one gets 401.
    status="$(curl -sS -m 3 -o /dev/null -w '%{http_code}' -X POST \
        -H "Authorization: Bearer ${token}" -H 'Content-Type: application/json' \
        -d '{"buckets":[],"raw_data":true,"client_id":"smoke"}' \
        "http://localhost:${powersync_port}/sync/stream" || true)"
    [ "$status" = "200" ] || { echo "PowerSync answered HTTP ${status}, expected 200" >&2; return 1; }
}

step "local cli toolchain" sh -c 'command -v docker >/dev/null && command -v java >/dev/null && command -v pnpm >/dev/null'
step "postgres reachable" docker compose exec -T postgres pg_isready -U "${GYST_PG_USER:-gyst}" -d "${GYST_PG_DB:-gyst}"
step "ktor /health" bash -c "$(declare -f wait_for_health); server_url=$server_url server_log=$server_log wait_for_health"
if [ -n "$server_pid" ]; then
    # The signing key is regenerated per start and PowerSync only re-fetches the JWKS every few minutes.
    step "powersync reloads jwks" docker compose restart --timeout 5 powersync
    step "powersync healthy" docker compose up --detach --wait --wait-timeout 120 powersync
fi
step "powersync accepts ktor token" bash -c "$(declare -f powersync_accepts_token); server_url=$server_url powersync_port=$powersync_port powersync_accepts_token"
if [ "$#" -gt 0 ]; then
    "$@"
fi
