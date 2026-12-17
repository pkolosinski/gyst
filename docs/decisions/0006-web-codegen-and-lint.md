# 0006: Web Codegen and Lint

## Context

The web app needs a typed client from `contracts/openapi.yaml` and lint rules that keep capability modules independent. The Vite scaffold uses Oxlint and TypeScript 7. The generators and linters should work with the current stable app compiler.

## Options

1. Keep the original `openapi-typescript` + `openapi-fetch` and ESLint setup. This keeps declaration-only generation and runs the boundary plugin in its native linter, but the current generator and the scaffold's `typescript-eslint` integration declare peer ranges below TypeScript 7.
2. Use Orval for models and native-fetch operations, and load `eslint-plugin-boundaries` in Oxlint. This works with the scaffold's TypeScript compiler; Oxlint's JavaScript plugin interface is still alpha.

## Decision

Use Orval's native-fetch client output, with TanStack Query hooks and caching owned by the capability modules. Use Oxlint with `eslint-plugin-boundaries` for dependency rules and run TypeScript checking separately. This updates the web tooling choice in [ADR 0002](0002-contract-kotlin-module-and-openapi.md).

## Consequences

- Generated types and fetch functions live in `web/src/generated/`; `just check` verifies them with Orval's drift check.
- Boundary lint depends on the Oxlint JavaScript plugin interface and its TypeScript import resolver. The app may import a module's `index.ts`, and capability modules may not import siblings.
