# Server

Ktor (Netty) app shell in `app/`; one capability per `modules/<cap>/` (added from checkpoint 4.2d).

- `app/` wires modules and owns cross-cutting concerns: `/health`, JSON logging, PowerSync JWKS/JWT (`Auth.kt`).
- Wire DTOs come from `:shared:contract`; never redefine them here.
- Manual wiring only (no DI framework). Tests are Kotest `FunSpec`, no mocks.
- Server config lives in `app/src/main/resources/application.yaml` (`EngineMain`); ports come from env.
- The PowerSync JWT signing key is in-memory and regenerated on every start.
- Run with `just server`; `just smoke` starts it on demand.
