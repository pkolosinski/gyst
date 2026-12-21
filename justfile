set dotenv-load := true

worktree_slug := replace_regex( lowercase(file_name(justfile_directory())), "[^a-z0-9_-]", "-" )

export COMPOSE_PROJECT_NAME := env("COMPOSE_PROJECT_NAME", worktree_slug)
export GYST_PG_PORT := env("GYST_PG_PORT", "5432")
export GYST_PG_USER := env("GYST_PG_USER", "gyst")
export GYST_PG_PASSWORD := env("GYST_PG_PASSWORD", "gyst")
export GYST_PG_DB := env("GYST_PG_DB", "gyst")
export GYST_POWERSYNC_DB := env("GYST_POWERSYNC_DB", "powersync")
export GYST_POWERSYNC_PORT := env("GYST_POWERSYNC_PORT", "8080")
export GYST_SERVER_PORT := env("GYST_SERVER_PORT", "8081")
export GYST_WEB_PORT := env("GYST_WEB_PORT", "5173")
export ANDROID_HOME := env("ANDROID_HOME", env("HOME", "") + "/Library/Android/sdk")

default:
    @just --list

# Fast static analysis, formatting, boundary lints, and unit tests
check:
    @./scripts/run-quiet.sh "workspace config" test -x scripts/run-quiet.sh -a -f .env.example
    @./scripts/run-quiet.sh "gradle check + Android screenshots" ./gradlew check :android:modules:ping:verifyPaparazziDebug --quiet
    @./scripts/run-quiet.sh "web OpenAPI drift" pnpm --dir web run api:check
    @./scripts/run-quiet.sh "web format" pnpm --dir web run format:check
    @./scripts/run-quiet.sh "web lint" pnpm --dir web run lint
    @./scripts/run-quiet.sh "web typecheck" pnpm --dir web run typecheck

# Start PostgreSQL + PowerSync and wait until they are healthy
up:
    @./scripts/run-quiet.sh "compose up" docker compose up --detach --wait --wait-timeout 120

# Stop the stack; pass -v to also drop data volumes
down *args:
    @docker compose down {{ args }}

# Show recent container logs (optionally for specific services)
logs *services:
    @docker compose logs --tail=200 {{ services }}

# Run the Ktor server in the foreground
server:
    ./gradlew :server:app:run

# Run Playwright against the live web and server apps (requires `just up`)
e2e-web:
    pnpm --dir web exec playwright test

# Run browser and multi-client sync scenarios against the live stack (requires `just up`)
e2e: e2e-web
    ./scripts/smoke.sh ./gradlew :sync-test:test -PgystSyncTest --console=plain

# Install the debug app and run Maestro (requires a booted emulator, `just up`, and `just server`)
e2e-android:
    ./gradlew :android:app:installDebug
    maestro test android/maestro/smoke.yaml

# Record Android Paparazzi goldens
screenshot:
    @./scripts/run-quiet.sh "record Android screenshots" ./gradlew :android:modules:ping:recordPaparazziDebug --quiet

# Verify local toolchain and live runtime health (requires `just up`)
smoke:
    @./scripts/smoke.sh

# Scaffold a capability in server, Android, and web
new-module name:
    @bash ./scripts/new-module.sh {{ quote(name) }}
