# Bootstrap Step 4: Walking Skeleton Plan & Guidelines

Status: Step 4 complete (accepted 2026-12-21). Written 2026-12-15.
Parent plan: `docs/work/2026-12-09-agent-workflow.md` (§9 step 4).

This file is self-contained: a fresh session can execute any checkpoint below without the conversation that produced it.

---

## 1. Goal & Scope

Stand up all three apps (`server/`, `web/`, `android/`), the shared contract (`:contract` + `contracts/openapi.yaml`), self-hosted `PostgreSQL` + `PowerSync` runtime, one disposable synced capability (`ping`) end to end, `justfile` workflows, module boundary lints, screenshot & e2e checks, the multi-client offline/conflict sync scenario test, `just new-module`, `lefthook`, and GitHub Actions CI.

Why `ping` instead of `tasks`: `ping` (`id`, `label`, `done`, `updated_at`) exercises 100% of the architecture without prematurely locking `tasks` schemas or UI before Step 5 (Design Exploration) and Step 6 (`/spec tasks`). Deleting `ping` in Step 6 also verifies "design for deletion".

---

## 2. Architecture & Stack Decisions (Step 4)

1. **Gradle & Module Sharing (`:shared` container + `:sync-client`):**
   - Single root Gradle multi-project build (`dev.pkolosinski.gyst`, JVM 25 toolchain): `:shared:arch-guard`, `:shared:contract`, `:sync-client`, `:server:app`, `:server:modules:<cap>`, `:android:app`, `:android:modules:<cap>`, `:sync-test` (`:shared` is a container only and must never have its own `src`). The root `build.gradle.kts` anchors the shared Kotlin plugin classpath (approved in `4.4b`).
   - Capability modules stay separate between server (`:server:modules:<cap>`) and Android (`:android:modules:<cap>`), sharing wire DTOs/value types through `:shared:contract`.
   - `:sync-client` is a small Kotlin Multiplatform (`jvm` + `android`) infrastructure module holding `AppSchema` and `GystBackendConnector` (`com.powersync:core`), so `:android:app` and the headless JVM `:sync-test` execute the exact same sync code.
2. **Server SQL:** **Flyway + jOOQ**. Flyway `.sql` migrations are the single schema source of truth; jOOQ Kotlin classes generate into `build/generated/source/jooq` (gitignored, never hand-edited).
3. **DI & Kotlin Tests:** Manual constructor/function wiring (no DI framework). **Kotest** locked exclusively to **`FunSpec`** across the entire repo (enforced by Konsist). **No MockK.**
4. **Identifiers:** Client-generated **ULIDs** (26-char Crockford Base32 strings via `ulid-creator` in Kotlin and `ulid` in TypeScript), stored as `VARCHAR(26)` / `TEXT` (`id TEXT PRIMARY KEY` in PowerSync SQLite).
5. **Compose Screenshots:** **Paparazzi** (JVM Compose snapshots, no Robolectric).
6. **Sync Test & CI:** Multi-client offline/reconnect/conflict sync test uses **2 real JVM `PowerSyncDatabase` instances + Ktor HTTP web client** against the Docker stack (fast, deterministic in GitHub Actions). **Maestro** Android emulator smoke runs locally (`just e2e-android`).

---

## 3. Implementation Rules & Guidelines

1. **Pause After Every Checkpoint (Mandatory User Gate):**
   - Multiple checkpoints may be completed in one session, **but the agent must STOP after completing a single checkpoint**, paste the verification command output, and **wait for explicit user acceptance** before committing and starting the next checkpoint.
   - Use a **strong model** across Step 4 checkpoints (build setup, migrations, sync, contracts, reference patterns).
2. **CLI Initialization & Official Guidelines (Ask First):**
   - Projects and tools must be initialized via their official CLI generators (`gradle init`, `pnpm create vite`, `pnpm create playwright`, `lefthook install`, etc.) — never hand-rolled from memory.
   - **Always ask the user before running any CLI initializer or installer**, showing the exact command and arguments.
   - Follow each tool/framework's current official project layout and guidelines (Gradle Version Catalogs + convention plugins, current AGP + Compose multi-module conventions, official Ktor plugin/routing layout, official Vite `react-ts` template).
3. **Newest Verified Stable Versions & Current Docs:**
   - Never guess dependency or plugin versions from training data. Query Maven Central / Gradle Plugin Portal / npm / Docker Hub for the **newest stable release** of every dependency before adding it, and use **Context7** (`context7` MCP), **PowerSync Docs** (`powersync` MCP), and the **`powersync-kotlin` Git reference** to verify current library APIs and configuration syntax before writing code.
   - Only pin a slightly older version if a verified upstream compatibility constraint requires it (e.g., Kotlin compiler ↔ Paparazzi / Compose / PowerSync), and state that constraint clearly when proposing `libs.versions.toml` or `package.json`.
   - Batch edits to any `ask`-gated file (`libs.versions.toml`, `settings.gradle.kts`, `package.json`, `compose.yaml`, `migrations/*`) into a single pass per checkpoint.
4. **Anti-Bloat & Flat Modules (1–3 Files):**
   - **Server (`:server:modules:<cap>`):** `<Cap>Module.kt` holds `fun Route.<cap>Module(db: DSLContext)` + handlers/jOOQ queries in one flat package; split an `internal` file only past ~150 lines.
   - **Web (`web/src/modules/<cap>/`):** `index.ts` (public export) + `<Cap>Section.tsx` (component + co-located `useQuery`/`useMutation` on Orval-generated fetch functions). No UI component library, router, or i18n in Step 4.
   - **Android (`:android:modules:<cap>`):** `<Cap>Screen.kt` (public `@Composable` entry point) + `internal` PowerSync state/repository file.
   - **Forbidden without a second real implementation:** `*Facade`, `*Service`, `*UseCase`, `*CommandRoutes`/`*QueryRoutes` splits, `*WriteStore`/`*ReadStore` interfaces, `InMemory*Store`, one-file-per-hook (`useCreateX.ts`).
5. **Testing & Comments:**
   - Kotlin specs are named `*Spec` and extend Kotest `FunSpec` (enforced by Konsist). `mockk` is never added.
   - `// given` / `// when` / `// then` comments in tests are welcome. Restating-the-code comments and decorative banners in production code are forbidden; comment only *why* a non-obvious constraint exists.
   - Server integration specs share one singleton Testcontainers PostgreSQL instance per JVM test run (`TRUNCATE ... CASCADE` in `beforeEach`).
6. **Sync, jOOQ & Contract Lockstep:**
   - Write endpoints use ULIDs and `updated_at` (`TIMESTAMPTZ`). When an incoming mutation is older than stored data (`incoming.updated_at < stored.updated_at`), the server **ignores the stale update and returns `200 OK`** so PowerSync completes the local CRUD transaction and streams the winning server state back down.
   - `just check` verifies zero drift across Ktor routes ↔ `contracts/openapi.yaml` ↔ `web/src/generated/api.ts` once `4.2d` adds the server-side check.
7. **Backpressure & Actionable Lint Errors:**
   - Every `just check` step runs through `scripts/run-quiet.sh` (`✓ <step>` on pass, full output + immediate stop on fail).
   - Every custom Konsist test and `eslint-plugin-boundaries` rule includes a 1-sentence error message explaining how to fix the violation.
   - All ports and DB/Compose names read from environment variables (`COMPOSE_PROJECT_NAME`, `GYST_PG_PORT`, `GYST_POWERSYNC_PORT`, `GYST_SERVER_PORT`, `GYST_WEB_PORT`) so parallel worktrees never collide.

---

## 4. Checkpoint Status

| Checkpoint | Title | Status |
|---|---|---|
| `4.1a` | Local CLI Check & Quiet `justfile` Skeleton | done |
| `4.1b` | Root Gradle Init, Newest Version Catalog & Static Analysis | done |
| `4.1c` | Shared `:shared:contract` Module & `contracts/openapi.yaml` | done |
| `4.2a` | Docker Compose (`PostgreSQL` + `PowerSync` Open Edition) | done |
| `4.2b` | Ktor Server App Shell, Structured Logs & Local JWKS/JWT Auth | done |
| `4.2c` | Flyway Migration + jOOQ Codegen + Testcontainers Base | done |
| `4.2d` | Server `ping` Module, Integration Spec & OpenAPI Drift Spec | done |
| `4.3a` | Vite Scaffold, Newest Deps, Boundary Lint & OpenAPI Codegen | done (moved ahead of `4.2c`; accepted 2026-12-17) |
| `4.3b` | Web `ping` Module | done (accepted 2026-12-20) |
| `4.3c` | Playwright Setup & Web E2E | done (accepted 2026-12-20) |
| `4.4a` | Android App Shell & Paparazzi Smoke | done (accepted 2026-12-20) |
| `4.4b` | Shared `:sync-client` PowerSync Infrastructure | done (accepted 2026-12-20) |
| `4.4c` | Android `ping` Module, Paparazzi Snapshots & Maestro Flow | done |
| `4.5a` | Headless Multi-Client Sync Scenario Test (`:sync-test`) | done; deferred verification passed during `4.5b` |
| `4.5b` | `just new-module`, Lefthook, GitHub Actions CI & Docs | done (accepted 2026-12-21) |

Next step: start Step 5 (Design Exploration).

`4.2d` deviation (user-approved): migrations, jOOQ codegen, `Database.kt` and `TestDatabase` moved into new `:server:db` (testFixtures) so `:server:modules:ping` can use generated jOOQ code without a cycle with `:server:app`. Maestro and Lefthook installations are deferred until `4.4c` and `4.5b`.

---

2026-12-20 — OpenCode verification blocker: both `ktlintFormat` and `just check` fail in the affected OpenCode shell. The shell's macOS Mach bootstrap port is `0x0`; Directory Services lookup fails (see [OpenCode #55941](https://github.com/anomalyco/opencode/issues/55941)). Java itself exits 139 with an empty environment and starts when given `HOME`. A minimal process-isolated Gradle worker reproduces that result, independent of ktlint. Skipping ktlint tasks does not verify the full check. To recover the affected shell, resume OpenCode from a regular macOS terminal with `opencode --standalone --continue`, verify that `id -un` resolves the username, and rerun plain `just check` in OpenCode. `just smoke` passed with Docker Desktop running.

2026-12-20 — Verification in a working OpenCode shell: plain `just check` and `just smoke` passed; `./gradlew check --rerun-tasks --console=plain` executed 59 tasks and passed 19 tests. The audit found remaining gaps in accepted checkpoints: `4.1b` checks capability imports but does not check Gradle project dependencies, `4.2d` checks OpenAPI paths and methods but does not check schema parity, and `4.2b` left a private-key file tracked in Git that the current in-memory issuer does not use.

The affected shell also returned `ENOTFOUND` for `registry.npmjs.org` during the web OpenAPI check. pnpm could not verify the lockfile against its supply-chain policies because registry lookups failed.

## 5. Checkpoint Briefs

### Phase 4.1 — Workspace, Root Gradle & Contract

#### `4.1a` — Local CLI Check & Quiet `justfile` Skeleton
- **Goal:** Ensure required CLI tools are available and establish the quiet fail-fast runner + worktree-isolated `justfile`.
- **Ask first:** Installing any missing local CLI tool (`just`, `lefthook`, `maestro`).
- **Files:** `scripts/run-quiet.sh`, `justfile`, `.env.example`.
- **Scope:**
  - Check local availability of `just`, `lefthook`, `docker`, `java`, `pnpm`, Android SDK (`adb`/`emulator`), and `maestro`. Ask before installing missing tools.
  - Write `scripts/run-quiet.sh <label> <cmd...>` (`✓ <label>` on exit 0; `✗ <label>` + output + exit non-zero on failure).
  - Create root `justfile` with env-var defaults (`COMPOSE_PROJECT_NAME`, `GYST_PG_PORT=5432`, `GYST_POWERSYNC_PORT=8080`, `GYST_SERVER_PORT=8081`, `GYST_WEB_PORT=5173`) and initial `check` / `smoke` recipes.
- **Verify:** `just check` and `just smoke` succeed with `✓` output.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

#### `4.1b` — Root Gradle Init, Newest Version Catalog & Static Analysis
- **Goal:** Initialize the single root Gradle build with newest compatible versions, `ktlint`, Kotest (`FunSpec`), and root Konsist architecture checks.
- **Ask first:** Running `gradle init`; editing `settings.gradle.kts` and `gradle/libs.versions.toml`.
- **Files:** `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/*`, `build-logic/*` (minimal official convention plugins), root Konsist spec (`ArchitectureSpec.kt`).
- **Scope:**
  - Initialize Gradle wrapper/project via `gradle init` and align with official Gradle multi-project + `build-logic` convention plugin layout (`quiet`/plain console friendly).
  - Resolve newest stable versions from Maven Central / Gradle Plugin Portal — explicitly verifying compatibility across **Kotlin, AGP, Compose, Paparazzi, PowerSync Kotlin SDK, Ktor, jOOQ, Flyway, Kotest, Konsist, ktlint, Testcontainers, `ulid-creator`**.
  - Configure `ktlint` (reading `.editorconfig`) and Konsist `ArchitectureSpec` (`FunSpec`) asserting:
    1. Every `*Spec` class extends Kotest `FunSpec`.
    2. Everything in `:server:modules:<cap>` and `:android:modules:<cap>` outside the module root package is `internal`.
    3. Capability modules never depend on other capability modules.
  - Wire `./gradlew check` into `just check`.
- **Verify:** `just check` runs `ktlintCheck` + Konsist `ArchitectureSpec` and prints `✓`.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

#### `4.1c` — Shared `:shared:contract` Module & `contracts/openapi.yaml`
- **Goal:** Define the shared Kotlin wire DTOs and OpenAPI 3.1 contract for `ping` and PowerSync auth.
- **Ask first:** Editing `settings.gradle.kts` (to include `:shared:contract`).
- **Files:** `shared/contract/build.gradle.kts`, `shared/contract/src/main/kotlin/dev/pkolosinski/gyst/contract/PingContract.kt`, `shared/contract/src/main/kotlin/dev/pkolosinski/gyst/contract/AuthContract.kt`, `shared/contract/src/test/kotlin/.../ContractSerializationSpec.kt`, `contracts/openapi.yaml`.
- **Scope:**
  - `@Serializable` DTOs using ULID string IDs and ISO-8601 `Instant` timestamps (`PingDto`, `UpsertPingRequest`, `PowerSyncTokenResponse`).
  - Matching `contracts/openapi.yaml` covering `/health`, `/.well-known/jwks.json`, `/api/auth/powersync-token`, and `GET/PUT/DELETE /api/pings`.
  - Round-trip serialization `FunSpec` in `:shared:contract`.
- **Verify:** `just check` passes.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

---

### Phase 4.2 — Docker Runtime & Ktor Server

#### `4.2a` — Docker Compose (`PostgreSQL` + `PowerSync` Open Edition)
- **Goal:** Run self-hosted PostgreSQL (logical replication + dual DBs) and PowerSync Service Open Edition (telemetry disabled) via Docker Compose.
- **Ask first:** Creating `compose.yaml`.
- **Files:** `compose.yaml`, `docker/postgres/init-dbs.sh`, `powersync/service.yaml`, `powersync/sync-config.yaml`, `justfile` (`up`, `down`, `logs`).
- **Scope:**
  - `postgres:18.7` (Debian; exact pin, user decision) with `wal_level=logical`. Postgres 19 is out, but PowerSync Service CI only tests 11–18 (`powersync-service` `.github/workflows/test.yml`), so stay on 18.x until 19 is in that matrix. Init script creates the `powersync` publication, a read-only `powersync_role` replication role in `gyst`, and the `powersync` bucket storage DB owned by `powersync_storage`.
  - `journeyapps/powersync-service:1.31.1` (newest stable; `1.32.0` is a GitHub pre-release with no Docker tag) Open Edition with `telemetry.disable_telemetry_sharing: true`, Postgres bucket storage, JWKS URI pointing to Ktor on the host (`host.docker.internal`), and a Sync Streams (`edition: 3`) `sync-config.yaml` replicating `pings`. File names follow current PowerSync docs (`sync_rules` is deprecated).
  - Wire `just up` (waits for healthchecks), `just down`, and `just logs`.
- **Verify:** `just up` starts containers cleanly; `docker compose ps` shows healthy services.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

#### `4.2b` — Ktor Server App Shell, Structured Logs & Local JWKS/JWT Auth
- **Goal:** Boot `:server:app` with JSON logging, `/health`, local RSA/EdDSA JWKS endpoint, and PowerSync JWT minting verified end-to-end against PowerSync Service.
- **Ask first:** Editing `settings.gradle.kts` / `gradle/libs.versions.toml` if any auth/crypto artifact is needed.
- **Files:** `server/AGENTS.md`, `server/app/build.gradle.kts`, `server/app/src/main/kotlin/dev/pkolosinski/gyst/server/App.kt`, `server/app/src/main/kotlin/dev/pkolosinski/gyst/server/Auth.kt`, `server/app/src/main/resources/logback.xml`, `server/app/src/test/kotlin/.../AuthSpec.kt`, `justfile` (`smoke`).
- **Scope:**
  - Official Ktor server setup (`ContentNegotiation` kotlinx.json, structured JSON Logback encoder).
  - `GET /health`, `GET /.well-known/jwks.json`, `GET /api/auth/powersync-token` issuing signed JWTs for local single-user v1 (`sub = "local-user"`).
  - Update `just smoke` to verify Postgres connectivity, Ktor `/health`, and PowerSync accepting a Ktor-issued token.
- **Verify:** `just up`, `just smoke`, and `just check` pass.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

#### `4.2c` — Flyway Migration + jOOQ Codegen + Testcontainers Base
- **Goal:** Wire Flyway SQL migrations as the schema source of truth generating jOOQ Kotlin code, backed by a fast singleton Testcontainers PostgreSQL test fixture.
- **Ask first:** Creating `server/app/src/main/resources/db/migration/V1__ping.sql`.
- **Files:** `server/app/src/main/resources/db/migration/V1__ping.sql`, Gradle jOOQ codegen config (`server/db` or `server/app`), `server/app/src/main/kotlin/.../Database.kt`, Testcontainers Postgres test helper.
- **Scope:**
  - `V1__ping.sql`: `pings (id VARCHAR(26) PRIMARY KEY, label TEXT NOT NULL, done BOOLEAN NOT NULL, updated_at TIMESTAMPTZ NOT NULL)`.
  - Gradle jOOQ `KotlinGenerator` generating from Flyway SQL into `build/generated/source/jooq` (cached on migration inputs).
  - HikariCP + Flyway startup runner + singleton Testcontainers PostgreSQL (`TRUNCATE` helper for `beforeEach`).
- **Verify:** `just check` runs Flyway + jOOQ codegen and passes tests.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

#### `4.2d` — Server `ping` Module, Integration Spec & OpenAPI Drift Spec
- **Goal:** Ship `:server:modules:ping`, verify real DB/HTTP behaviour including stale-conflict LWW handling, and enforce OpenAPI route/schema parity.
- **Ask first:** Editing `settings.gradle.kts` (`:server:modules:ping`).
- **Files:** `server/modules/ping/build.gradle.kts`, `server/modules/ping/src/main/kotlin/dev/pkolosinski/gyst/server/modules/ping/PingModule.kt`, `server/modules/ping/src/test/kotlin/.../PingModuleSpec.kt`, `server/app/src/test/kotlin/.../OpenApiDriftSpec.kt`.
- **Scope:**
  - Flat `PingModule.kt`: `GET /api/pings`, idempotent LWW `PUT /api/pings/{id}` (returns `200 OK` without overwriting when `incoming.updatedAt < stored.updatedAt`), `DELETE /api/pings/{id}`.
  - `PingModuleSpec` (`FunSpec` with `// given` / `// when` / `// then`): create, list, toggle, delete, and stale-write ignored with `200 OK`.
  - `OpenApiDriftSpec` (`FunSpec`): verifies registered Ktor routes/methods match `contracts/openapi.yaml`.
  - Verify Konsist boundary rules run against `:server:modules:ping`.
- **Verify:** `just check` and `just smoke` pass.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

---

### Phase 4.3 — Web App

#### `4.3a` — Vite Scaffold, Newest Deps, Boundary Lint & OpenAPI Codegen
- **Goal:** Initialize `web/` via official Vite CLI, add newest packages, enforce module boundaries via Oxlint, and generate TypeScript API types and fetch functions from `contracts/openapi.yaml` ([ADR 0006](../decisions/0006-web-codegen-and-lint.md)).
- **Ask first:** Running `pnpm create vite`; editing `web/package.json` / running `pnpm add`.
- **Files:** `web/AGENTS.md`, `web/package.json`, `web/pnpm-lock.yaml`, `web/pnpm-workspace.yaml`, `web/tsconfig*.json`, `web/vite.config.ts`, `web/.oxlintrc.json`, `web/orval.config.ts`, `web/src/generated/api.ts`, `justfile`.
- **Scope:**
  - User scaffolds `web/` using `pnpm create vite` (`react-ts` template with Oxlint).
  - Add newest versions of `@tanstack/react-query`, `ulid`, and dev dependencies `orval`, `vitest`, `eslint-plugin-boundaries`, and `eslint-import-resolver-typescript`.
  - Load `eslint-plugin-boundaries` in Oxlint so `src/modules/<cap>/*` internals are private (`index.ts` is the sole public entry point) and modules cannot import sibling modules, with remediation hints in rule messages.
  - Generate `web/src/generated/api.ts` with Orval and add OpenAPI drift check + `pnpm lint` + `pnpm typecheck` to `just check`. Proxy development API requests to Ktor using the shared environment ports.
  - Format web files and sort imports with Prettier, excluding Orval output and the pnpm lockfile. Run formatting after each web change and verify it in `just check`.
- **Verify:** `just check` passes.
- **Verification:** `just check`, `just smoke`, `pnpm build`, and a fresh frozen web install passed. Temporary checks confirmed that Oxlint accepts public entry points from the app and rejects private and sibling imports, Orval detects a changed spec, Vite proxies `/health` to Ktor on the configured ports, and Prettier sorts imports while preserving side-effect import order.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

#### `4.3b` — Web `ping` Module
- **Goal:** Build the single-page `ping` UI in `web/src/modules/ping/` with honest server-disconnected handling.
- **Files:** `web/src/modules/ping/index.ts`, `web/src/modules/ping/PingSection.tsx`, `web/src/App.tsx`.
- **Scope:**
  - Plain semantic HTML + minimal CSS (no component framework before Step 5).
  - List pings, create ping (client ULID + `updatedAt`), toggle `done`, delete ping via TanStack Query and Orval-generated fetch functions.
  - Surface a clear disconnected banner and disable/guard mutations honestly when Ktor is unreachable (ADR 0004).
- **Verify:** `just check` passes; app renders cleanly against `just up`.
- **Verification (2026-12-20):** `just up`, `just smoke`, `just check`, and `pnpm build` passed. A browser check against the live stack verified create, toggle, delete, and persistence after reload. Simulated failures verified that an unconfirmed write is surfaced, the last loaded list stays visible with mutations disabled when disconnected, retry restores editing, and an initial outage blocks creation. The disconnected view fit at 360 px without horizontal scrolling.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

#### `4.3c` — Playwright Setup & Web E2E
- **Goal:** Verify web create/toggle persistence and honest offline/disconnected behaviour automatically with Playwright, and wire Playwright MCP.
- **Ask first:** Running Playwright CLI init/browser install; editing `web/package.json`; adding Playwright MCP (`opencode mcp add playwright -- npx -y @playwright/mcp@latest`).
- **Files:** `web/playwright.config.ts`, `web/e2e/ping.spec.ts`, `justfile` (`e2e-web`), `opencode.jsonc`.
- **Scope:**
  - Configure Playwright using `GYST_WEB_PORT` / `GYST_SERVER_PORT` and register Playwright MCP (`opencode mcp add playwright -- npx -y @playwright/mcp@latest`).
  - Test 1: Create and toggle a ping, reload page, assert state persisted in PostgreSQL.
  - Test 2: Simulate unreachable API / network failure and assert the disconnected state is shown instead of silent optimistic success.
- **Verify:** `just up && just e2e-web && just check` pass; `opencode mcp list` shows `playwright` connected.
- **Verification (2026-12-20):** `just up && just e2e-web && just check` passed; both Chromium tests passed against the live stack. `GYST_WEB_PORT=15173 GYST_SERVER_PORT=18081 just e2e-web` also passed. `opencode mcp list` showed `playwright` connected. The official initializer was run without an explicit version, and only Chromium was installed.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

---

### Phase 4.4 — Android App & PowerSync Client

#### `4.4a` — Android App Shell & Paparazzi Smoke
- **Goal:** Set up `:android:app` following current official AGP + Jetpack Compose guidelines and prove Paparazzi JVM screenshot verification works.
- **Ask first:** Editing `settings.gradle.kts` / `gradle/libs.versions.toml` (if any Android convention adjustments are needed).
- **Files:** `android/AGENTS.md`, `android/app/build.gradle.kts`, `android/app/src/main/AndroidManifest.xml`, `android/app/src/main/kotlin/dev/pkolosinski/gyst/android/MainActivity.kt`, placeholder Paparazzi test, `justfile` (`screenshot`).
- **Scope:**
  - Minimal Compose `MainActivity` + configurable `SERVER_URL` and `POWERSYNC_URL` via `BuildConfig` (defaulting to `10.0.2.2` ports for emulator, overridable via Gradle property/env for LAN).
  - Configure Paparazzi and wire `just screenshot` (`recordPaparazziDebug` / `verifyPaparazziDebug` in `just check`).
  - Confirm root Konsist rules inspect `:android:*` sources.
- **Verify:** `just screenshot` and `just check` pass.
- **Verification (2026-12-20):** `just screenshot`, `just check`, and `just smoke` passed. The
  debug APK declares target SDK 33 (user choice); compile SDK 37.1 is required by the Compose
  BOM. Paparazzi `2.0.0-alpha06` rendered the app shell and verified its golden. Generated
  `BuildConfig` values confirmed emulator defaults, port overrides, LAN environment values, and
  Gradle property precedence. Konsist rejected a temporary Android spec that did not extend
  `FunSpec`, and passed after the probe was removed. The first APK build installed SDK 37.1 and
  hit a Gradle daemon metaspace limit; a retry with a temporary JVM memory override succeeded.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

#### `4.4b` — Shared `:sync-client` PowerSync Infrastructure
- **Goal:** Implement the PowerSync SQLite `AppSchema` and `GystBackendConnector` once in `:sync-client` (`jvm` + `android`) so Android and `:sync-test` run identical sync plumbing.
- **Ask first:** Editing `settings.gradle.kts` (`:sync-client`).
- **Files:** `sync-client/build.gradle.kts`, `sync-client/src/commonMain/kotlin/dev/pkolosinski/gyst/sync/AppSchema.kt`, `sync-client/src/commonMain/kotlin/dev/pkolosinski/gyst/sync/GystBackendConnector.kt`, `sync-client/src/jvmTest/kotlin/.../ConnectorSpec.kt`.
- **Scope:**
  - `AppSchema` defining `pings` (`label`, `done`, `updated_at`; PowerSync provides `id TEXT PRIMARY KEY`).
  - `GystBackendConnector` using Ktor client: `fetchCredentials()` calls `/api/auth/powersync-token`; `uploadData()` iterates `database.getNextCrudTransaction()`, sends `PUT`/`DELETE /api/pings/{id}`, and calls `tx.complete()`.
- **Verify:** `just check` passes.
- **Implementation:** The shared schema and connector use the existing DTOs from `:shared:contract`
  on JVM and Android. The connector reconstructs a full PUT from the queued values for a partial
  SQLite update and completes a transaction only after all of its requests succeed. The approved
  root `build.gradle.kts` resolved duplicate Kotlin plugin loading. Ktor was updated to 3.6.3.
- **Verification (2026-12-20):** The Android target compiled, all three connector JVM specs
  passed against a real local PowerSync SQLite database and a Ktor mock HTTP engine, and the shared
  contract specs passed. `just check`, `just smoke`, and both Chromium tests in `just e2e-web`
  passed with a temporary `GRADLE_OPTS` override (`-Xmx1536m -XX:MaxMetaspaceSize=768m`) after the
  first full build exhausted the daemon's default metaspace. Plain `just check` then passed too.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

#### `4.4c` — Android `ping` Module, Paparazzi Snapshots & Maestro Flow
- **Goal:** Build `:android:modules:ping` with offline-first SQLite reads/writes, honest sync indicator, Paparazzi snapshots, a local Maestro smoke flow, and Maestro MCP.
- **Ask first:** Editing `settings.gradle.kts` (`:android:modules:ping`); adding Maestro MCP (`opencode mcp add maestro -- "$(command -v maestro || echo ~/.maestro/bin/maestro)" mcp`).
- **Files:** `android/modules/ping/build.gradle.kts`, `android/modules/ping/src/main/kotlin/dev/pkolosinski/gyst/android/modules/ping/PingScreen.kt`, `android/modules/ping/src/main/kotlin/.../PingRepository.kt` (`internal`), Paparazzi snapshot test, `android/maestro/smoke.yaml`, `justfile` (`e2e-android`), `opencode.jsonc`.
- **Scope:**
  - `PingRepository` (`internal`): reactive `db.watch("SELECT * FROM pings ...")` `Flow`, local SQLite `INSERT`/`UPDATE`/`DELETE` with ULID IDs, plus PowerSync connection status `Flow`.
  - `PingScreen` (sole public entry point): renders pings, add/toggle controls, and honest offline/syncing status badge. Wired into `:android:app`.
  - Paparazzi snapshot tests for synced list + offline/unsynced state; Maestro flow `android/maestro/smoke.yaml` wired to `just e2e-android`; register Maestro MCP.
- **Verify:** `just screenshot` and `just check` pass (plus `just e2e-android` if an emulator is booted); `opencode mcp list` shows `maestro` connected.
- **Implementation:** The Android app uses one persistent PowerSync database. The ping module reads
  and writes local SQLite, and the badge uses both connection status and the upload queue so
  offline edits are shown as waiting to sync. Paparazzi captures the synced and offline lists.
  `just e2e-android` installs the debug APK and runs a create, toggle, relaunch, and delete smoke
  flow against the live stack.
- **Verification:** `just screenshot`, `just check`, and `just smoke` passed. The debug APK built
  with a temporary Gradle JVM memory override (`-Xmx1536m -XX:MaxMetaspaceSize=768m`) after the
  default daemon ran out of metaspace. Maestro reported zero syntax errors and `opencode mcp list`
  showed `maestro` connected. No Android emulator was configured or running, so the flow was not
  executed on a device.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

---

### Phase 4.5 — Sync Proof, Scaffolding, Hooks & CI

#### `4.5a` — Headless Multi-Client Sync Scenario Test (`:sync-test`)
- **Goal:** Prove end-to-end offline sync and deterministic LWW conflict convergence across two PowerSync clients and the web HTTP API.
- **Ask first:** Editing `settings.gradle.kts` (`:sync-test`).
- **Files:** `sync-test/build.gradle.kts`, `sync-test/src/test/kotlin/dev/pkolosinski/gyst/synctest/SyncScenarioSpec.kt`, `justfile` (`e2e`).
- **Scope:**
  - Spins up 2 isolated JVM `PowerSyncDatabase` instances (temp SQLite files) using `:sync-client`'s real `AppSchema` and `GystBackendConnector` + a Ktor HTTP client representing web against the running stack:
    1. **Offline write → reconnect propagation:** Disconnect Client A → insert ULID ping locally → verify absent on Client B & Web → reconnect Client A → assert row streams to Client B's `watch()` `Flow` and appears on Web `GET /api/pings`.
    2. **Conflict convergence:** Client A offline updates ping X at `t1`; Client B online updates ping X at `t2 > t1`; Client A reconnects → assert Client A's upload queue drains (`crud` empty) and Client A, Client B, and Web all converge on `t2`.
   - Wire `just e2e` to run `e2e-web` + `:sync-test`.
- **Verify:** `just up && just e2e && just check` pass.
- **Verification (2026-12-21):** `just up` passed. The two live sync scenarios passed via
  `./scripts/smoke.sh ./gradlew :sync-test:test -PgystSyncTest --console=plain` (2 tests, 0 failures).
  `just e2e` stopped at the browser tests because the matching Chromium headless shell was missing
  from the local Playwright cache. The user deferred browser installation and approved committing
  this checkpoint's implementation. The first `just check` attempt stopped because the Gradle
  daemon ran on Java 21 and Android lint requires Java 25; full verification has no recorded pass.
- **Follow-up:** During `4.5b`, the matching Chromium headless shell (revision 1260) was installed
  and `just up`, `just smoke`, `just check`, and `just e2e` passed on Java 25. Both browser tests
  and both sync scenarios passed.
- **Gate:** Stop, paste output, wait for user acceptance, then commit.

#### `4.5b` — `just new-module`, Lefthook, GitHub Actions CI & Docs
- **Goal:** Complete module scaffolding, pre-commit hooks, GitHub Actions CI, `AGENTS.md` commands, and `opencode.jsonc` path checks.
- **Ask first:** Running `lefthook install`; editing `settings.gradle.kts` if tested, `opencode.jsonc` if adding missing ask-gates.
- **Files:** `scripts/new-module.sh`, `lefthook.yml`, `.github/workflows/ci.yml`, `AGENTS.md`, `opencode.jsonc`, `docs/work/2026-12-09-agent-workflow.md`, `docs/work/2026-12-15-walking-skeleton.md`.
- **Scope:**
  - `just new-module <name>` scaffolds `:server:modules:<name>`, `:android:modules:<name>`, and `web/src/modules/<name>/` + Gradle includes; test by scaffolding a dummy module, running `just check`, and removing it.
  - Configure `lefthook.yml` (fast format/lint on staged files).
  - Create `.github/workflows/ci.yml` running `just up`, `just smoke`, `just check`, and `just e2e`.
  - Fill in `## Commands` in root `AGENTS.md` (keeping file ≤ 60 lines) and review `opencode.jsonc` ask-gates (`contracts/openapi.yaml`, `*powersync/*`).
  - Mark Step 4 complete in `docs/work/2026-12-09-agent-workflow.md`.
- **Verify:** Clean `just check && just e2e` green.
- **Verification (2026-12-21):** `just new-module scaffoldprobe` created all three modules and both
  Gradle includes. A duplicate invocation was rejected and `just check` passed with the probe
  present. The probe and includes were removed. The installed Lefthook hook rejected unformatted
  staged TypeScript, accepted the formatted file, and preserved unstaged changes in a partially
  staged file. `CI=true` with Java 25 and increased Gradle daemon memory passed `just up`,
  `just smoke`, `just check`, and `just e2e` locally. The GitHub Actions workflow YAML was checked
  locally; a hosted run has not been verified.
- **Gate:** Stop, paste output, wait for final Step 4 acceptance, then commit.
