# Web

React + TypeScript, online only. Use TanStack Query for server state and surface a disconnected state when the API is unreachable.

- Put each capability in `src/modules/<cap>/`. Export its public entry point from `index.ts`, keep implementation and queries colocated, and compose sibling capabilities in `src/App.tsx`.
- Orval generates the native-fetch functions and types in `src/generated/` from `../contracts/openapi.yaml`. Run `pnpm api:generate` after an approved contract change; never hand-edit the output.
- Run `pnpm dev` from `web/`. Vite uses `GYST_WEB_PORT` (default `5173`) and proxies API requests to `GYST_SERVER_PORT` (default `8081`). Start Ktor with `just server` from the repo root.
- After each web change, run `pnpm format` from `web/` to format files and sort imports. Prettier skips Orval output and the pnpm lockfile.
- `just check` runs OpenAPI drift, Prettier, Oxlint (including module boundaries), and TypeScript checks.
