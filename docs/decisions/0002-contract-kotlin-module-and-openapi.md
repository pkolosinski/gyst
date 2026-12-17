# 0002: API Contract — Shared Kotlin Module + OpenAPI for Web

## Context

GYST has three apps: a Ktor server (Kotlin), an Android app (Kotlin), and a React web app (TypeScript). With PowerSync handling Android's offline reads from local SQLite, the HTTP API covers:

- Write mutations (used by both Android's `uploadData()` and web),
- Web reads (since web is online-only),
- Local auth/token issuance for PowerSync.

Contract changes must be explicit and machine-checked, and generated code must remain machine-owned.

## Options

1. **Shared Kotlin `:contract` module + OpenAPI for web** — Pure Kotlin Gradle module with `@Serializable` DTOs shared natively between `server/` and `android/`, plus a committed `openapi.yaml` (verified by a server test so it cannot drift) that generates TypeScript types and client for `web/` (`openapi-typescript` + `openapi-fetch`).
2. **OpenAPI-first generating both Kotlin and TypeScript** — Single YAML source generating both Kotlin and TS code. Avoids drift automatically, but Kotlin OpenAPI generators produce non-idiomatic code that fights nullability, sealed classes, and ktlint.

## Decision

Use a **shared Kotlin `:contract` Gradle module** for `server/` and `android/`, paired with a **committed OpenAPI spec** (`contracts/openapi.yaml`) that generates TypeScript types and fetch client for `web/`.

- [ADR 0006](0006-web-codegen-and-lint.md) updates the web generator and fetch client choice to Orval.
- A server test verifies that `contracts/openapi.yaml` matches the server's contract so web types cannot silently drift.
- Generated TypeScript files live under a `generated/` directory and are never hand-edited.

## Consequences

- **Pros:** Compile-time type sharing and idiomatic Kotlin (`kotlinx.serialization`, value/sealed types) between server and Android; strict end-to-end TypeScript types on web without noisy Kotlin codegen.
- **Cons:** Requires maintaining the OpenAPI drift check in `server/` and running TS codegen in `web/` whenever the contract changes.
