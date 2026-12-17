# Architecture

One-page map of GYST's system architecture. Rationale and alternatives live in `docs/decisions/`.

## Apps & Runtime

| Component | Stack | Role |
|---|---|---|
| `server/` | Kotlin, Ktor, PostgreSQL, Flyway | Authoritative write API, web read API, JWT/JWKS token issuer for PowerSync. |
| PowerSync Service | Self-hosted Open Edition (`disable_telemetry_sharing: true`) | Streams PostgreSQL logical replication (`wal_level = logical`) to Android clients in real time. Uses a separate database on the same Postgres instance for bucket storage. |
| `android/` | Kotlin, Jetpack Compose, PowerSync Kotlin SDK (SQLite) | Offline-first mobile app. Reads reactively (`Flow`) from local SQLite; writes locally and uploads queued mutations to Ktor via `uploadData()`. |
| `web/` | React, TypeScript, TanStack Query | Online-only desktop browser app. Reads and writes directly against Ktor HTTP endpoints and surfaces disconnected state honestly. |
| `:contract` | Shared Kotlin Gradle module + `contracts/openapi.yaml` | `@Serializable` DTOs shared natively by `server/` and `android/`; Orval generates web types and native-fetch functions from `openapi.yaml` under `web/src/generated/`. A server test checks routes against the spec. |

## Data & Sync Flow

```
Android (offline-first)
  ├─ Reads:  PowerSync local SQLite (Flow) ◄── WebSocket stream ── PowerSync Service ◄── PG logical replication ──┐
  └─ Writes: local SQLite → uploadData() ──── HTTP/JSON ─────────► Ktor Server ──────── SQL (Flyway schema) ────► PostgreSQL
                                                                      ▲                                              │
Web (online-only) ─────────────────────────── HTTP/JSON ──────────────┘                                              │
                                             (TanStack Query)       (also hosts PowerSync bucket DB) ────────────────┘
```

- **Auth (v1):** Ktor exposes a local JWKS endpoint and mints JWTs for PowerSync (single local user in v1; designed so future accounts/profiles/sharing pass user claims into PowerSync Sync Rules without changing the architecture).
- **Network (v1):** Personal Wi-Fi (LAN) only. No public ports, no VPN/VPS, no third-party runtime services. Android works offline away from home and syncs automatically when back on home Wi-Fi.

## Module Boundaries & Evolution

- **One module = one capability** in every app (`server/modules/<cap>/`, `android/modules/<cap>/`, `web/src/modules/<cap>/`), each with one public entry point.
- **Boundary enforcement (lint only):**
  - Kotlin (`server/`, `android/`): one Gradle module per capability + a Konsist test enforcing public-API-only cross-module access.
  - Web (`web/`): Oxlint with `eslint-plugin-boundaries` enforces public entry points and forbids sibling capability imports.
- **Design for deletion:** Capability modules are rebuilt from `docs/capabilities/<name>.md` when requirements change. Persisted schemas (Flyway migrations) and the `:contract` / `openapi.yaml` boundary evolve only through explicit migrations.
