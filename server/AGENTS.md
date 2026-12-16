# Server

Ktor (Netty) app shell in `app/`; schema/DB layer in `db/`; one capability per `modules/<cap>/`.

- `app/` wires modules and owns cross-cutting concerns: `/health`, JSON logging, PowerSync JWKS/JWT (`Auth.kt`).
- `db/` owns Flyway migrations (`src/main/resources/db/migration`), generated jOOQ classes, `pool`/`migrate`, and the Testcontainers `TestDatabase` (test fixtures) shared by app and module specs.
- A module exposes one `fun Route.<cap>Module(db: DSLContext)`; `app/` wires it in `appModule`. Modules never import each other.
- `OpenApiDriftSpec` fails when Ktor routes and `contracts/openapi.yaml` differ.
- Wire DTOs come from `:shared:contract`; never redefine them here.
- Manual wiring only (no DI framework). Tests are Kotest `FunSpec`, no mocks.
- `Main.kt` is an Arrow `SuspendApp`: the Ktor engine is a resource released before the DB pool on SIGTERM/SIGINT; config comes only from `GYST_*` env vars.
- The PowerSync JWT signing key is in-memory and regenerated on every start.
- Run with `just server`; `just smoke` starts it on demand.
- After every change, format the touched module: `./gradlew :<module>:ktlintExec -I scripts/ktlint-exec.init.gradle --no-configuration-cache` (works where the Gradle ktlint worker crashes, e.g. the agent sandbox).
