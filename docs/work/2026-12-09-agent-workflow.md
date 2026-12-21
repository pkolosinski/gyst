# GYST: agent workflow and harness plan

Status: in progress (bootstrap steps 1–3 done; step 4 next). Written 2026-12-09.
Repo: `~/projects/prywata/gytt` (old code is staged for deletion; history kept in git).

This file is self-contained: a fresh session can implement from it without the conversation that produced it.

---

## 1. Goal

The user (Paweł) wants to build whole full-stack features of GYST by prompting alone, and get code that is clean, concise and to his taste. Agents implement; he decides product and architecture.

### What went wrong before (the problems this plan must solve)

| Problem | Answer in this plan |
|---|---|
| Code not to his taste: noise comments, verbosity, too many layers/files, bad tests, inconsistency | A reference module to copy, strict lint and format, a strong reviewer, `/retro` turns corrections into rules |
| Process too heavy, too slow to reach features | 6 commands, 2 subagents, 2 skills. Nothing is added until a failure repeats |
| Rules ignored | Rules with no exceptions go into tooling (lint, format on write, permissions, CI), not prose |
| Generic, ugly UI | Pick a design direction before building features; the agent screenshots and critiques its own UI |
| Lost context between sessions | State lives in files and git; commands load it automatically |

### Non-negotiable principles (from the user)

1. **The user makes all architectural decisions.** Agents propose options with tradeoffs and a recommendation; the harness pauses for him (permission gates, §5).
2. **Continuous prototype, design for deletion.** No speculative abstraction, no "future-proofing". Build for current requirements only. When a requirement changes, delete the module that owns it and rewrite it from the updated spec. Persisted data and the API/sync contract are exempt; they change through migrations.
3. **One module = one capability**, in every app, so a change touches as little as possible.
4. **Fresh start:** no existing skills (global ones in `~/.agents/skills` or the old repo ones). Only the two vendored Anthropic skills below.
5. Harness: **OpenCode V2 only** (v2.4.5 installed). Interactive use (the user is at the keyboard).

---

## 2. System architecture (decided by the user)

- **Server:** Kotlin (Ktor stack as before unless the user decides otherwise).
- **Android:** native Kotlin (Jetpack Compose), **must work offline** and sync with the server.
- **Web:** React + TypeScript app (desktop browser).
- **Multiple Android devices + web**, all syncing through one self-hosted server.
- **Module boundaries:** enforced by **lint only** (no deletability script). Kotlin: one Gradle module per capability (a compile-time boundary) plus a Konsist test for public-API-only access. Web: eslint-plugin-boundaries or dependency-cruiser.
- **UI component foundation:** decided *after* the design exploration (step 5).
- **Test coverage:** **no coverage gate.** Tests at agreed seams plus e2e acceptance checks.

### Architecture decisions D1–D5 (decided in step 3 → `docs/decisions/0001–0005` & `docs/ARCHITECTURE.md`)

- **D1 Sync:** Self-hosted PowerSync (Open Edition, telemetry disabled) streaming PostgreSQL logical replication to Android SQLite; writes go through Ktor HTTP (`0001-sync-powersync-self-hosted.md`).
- **D2 Contract:** Shared Kotlin `:contract` module (server + Android) + drift-checked `contracts/openapi.yaml` generating TS types/client for web (`0002-contract-kotlin-module-and-openapi.md`).
- **D3 Storage:** PostgreSQL (+ Flyway, `wal_level = logical`, same instance hosts PowerSync bucket DB) on server; PowerSync Kotlin SDK (SQLite) on Android; TanStack Query in-memory cache on web (`0003-storage-postgres-and-powersync-sqlite.md`).
- **D4 Web offline:** Online-only web app; only Android is offline-first (`0004-web-online-only.md`).
- **D5 Network:** Personal Wi-Fi (LAN) only for v1 — no remote access, no exposed home IP, no third-party network services (`0005-network-lan-only.md`).

---

## 3. Research basis (sources read)

- OpenAI, *Harness engineering* (Feb 2026): AGENTS.md as a ~100-line map; `docs/` is the system of record; enforce invariants with custom lints whose error messages explain the fix; regular garbage collection; make the app legible to the agent (UI, logs).
- Anthropic, *Effective harnesses for long-running agents* (Nov 2025): feature list, one feature at a time, progress file + git, a smoke test when each session starts.
- Anthropic, *Harness design for long-running apps* (Mar 2026): planner/generator/evaluator; a skeptical separate evaluator using Playwright; grading criteria for taste; remove harness parts that are no longer needed.
- Anthropic, *Effective context engineering*; Claude Code best-practices docs: only write what the agent can't find in the code; deterministic enforcement for rules without exceptions; give the agent a pass/fail check; a fresh reviewer that skips style nitpicks.
- VS Code context-engineering guide: plan in a read-only step, implement in a fresh session, review with fresh eyes.
- Codex ExecPlans (OpenAI cookbook): self-contained plans a beginner could execute; progress and decision logs.
- HumanLayer: *Advanced context engineering* (research → plan → implement; review plans, not code); *Writing a good CLAUDE.md* (under 60 lines; small models degrade fast as instructions grow; the agent is not a linter); *Context-efficient backpressure* (print ✓ on pass, only the failure on fail, stop at first failure).
- Addy Osmani: *Long-running agents* (write "done" down first; separate evaluator; state on disk); *Audit your agent files* (context files improve efficiency, not correctness; point to real code, not prose summaries; prune regularly).
- logic.inc: *AI is forcing us to write good code* (file names as navigation; small files; fast, isolated, parallel dev environments; types end to end; strict lint with autofix).
- Huntley: Ralph loop, back pressure (one task per loop; watch the loop and fix new failure types in the harness).

---

## 4. Repository layout

```
AGENTS.md                      ≤60 lines, hand-written: purpose, map, commands, decision boundary,
                               definition of done, session-start routine
justfile                       single entry point: up, down, check, test, e2e, smoke, logs, screenshot,
                               new-module <name>
opencode.jsonc                 permissions, formatter, agents/commands config, model routing
.opencode/
  commands/   spec.md  ui-explore.md  slice.md  build.md  rebuild.md  retro.md
  agents/     reviewer.md (read-only, strong model)  qa.md (runs app/checks, no edits, cheap model)
  skills/     frontend-design/  skill-creator/   (vendored from anthropics/skills @8a1541c4)
docs/
  PRODUCT.md                   re-scoped product, capability list, non-goals
  ARCHITECTURE.md              ≤1 page: apps, modules, sync, data flow, boundaries
  DESIGN.md                    chosen visual language + tokens (web and Compose)
  TASTE.md                     mostly pointers ("copy server/modules/tasks"); before/after pairs
                               only for what lint can't catch, taken from the user's real corrections
  models.md                    model routing table + measurement results
  decisions/NNNN-*.md          short ADRs, only ones the user approved
  capabilities/<name>.md       living spec per capability = source of truth for rebuilds
  work/<date>-<slug>.md        active feature: slice briefs, status, decisions, blockers, next step
server/  android/  web/        each: short AGENTS.md (commands + local gotchas; loaded only when the
                               agent reads that folder) and modules/<capability>/ with one public entry point
```

- **Specs** (`capabilities/`) describe what is true now and are what a rebuild starts from.
- **Work files** (`work/`) record how the current change is going.
- **Docs point to real code** instead of describing it in prose (research: prose summaries lose the details that matter).

---

## 5. OpenCode V2 configuration (syntax checked against opencode.ai/docs)

Facts:
- Skills: `.opencode/skills/<id>/SKILL.md`. Global `~/.agents/skills` and `~/.claude/skills` are **discovered automatically**, so they must be denied in this project.
- Permissions are an ordered array where the **last matching rule wins**. Actions: `read`, `edit`, `shell`, `skill`, `subagent`, `webfetch`, … `*` matches across `/`. A configured `deny` is final.
- Agents: `.opencode/agents/<id>.md`; the frontmatter holds `description`, `mode`, `model`, `permissions` (array form), `steps`.
- Commands: `.opencode/commands/<name>.md`; frontmatter `description`, `agent`, `model`, `subagent`; `$ARGUMENTS`, `$1`; **`` !`cmd` `` shell blocks are run and their output inserted before the prompt is sent.**
- A nested `AGENTS.md` loads when the agent first reads files in that folder.
- `"formatter": true` enables the built-ins (ktlint, prettier, biome, oxfmt) after every write/edit.
- `references` can expose a cached Git checkout of a library (e.g. the sync SDK) for the agent to read.
- Plugins: `tool.hook("execute.after")`, `permission.hook("evaluate")`, an event stream, `session.synthetic`. There is **no Stop hook**. An "idle → run `just check` → send failures back" plugin is possible but the event name hasn't been checked; phase 2 only.

Draft `opencode.jsonc` (paths are adjusted once the layout exists):

```jsonc
{
  "$schema": "https://opencode.ai/config.json",
  "formatter": true,
  "permissions": [
    // fresh start: only the vendored skills
    { "action": "skill", "resource": "*", "effect": "deny" },
    { "action": "skill", "resource": "frontend-design", "effect": "allow" },
    { "action": "skill", "resource": "skill-creator", "effect": "allow" },

    // decision boundary: the user decides these
    { "action": "edit", "resource": "gradle/libs.versions.toml", "effect": "ask" },
    { "action": "edit", "resource": "*settings.gradle.kts", "effect": "ask" },
    { "action": "edit", "resource": "*package.json", "effect": "ask" },
    { "action": "edit", "resource": "*migrations/*", "effect": "ask" },
    { "action": "edit", "resource": "docs/decisions/*", "effect": "ask" },
    { "action": "edit", "resource": "docker-compose.yaml", "effect": "ask" },
    { "action": "shell", "resource": "pnpm add *", "effect": "ask" },
    { "action": "shell", "resource": "git push *", "effect": "ask" },

    // generated code is machine-owned
    { "action": "edit", "resource": "*generated/*", "effect": "deny" }
  ]
}
```

Check the exact glob behaviour (e.g. `*package.json` vs `**`) on the first real run; matching is against the whole normalized path.

---

## 6. Workflow for one full-stack feature

| # | Step | Model | Output | User gate |
|---|---|---|---|---|
| 1 | `/spec <capability>`: interview, one question at a time, each with a recommendation. Product questions are answered in place; architecture questions become ADR proposals | strong | `docs/capabilities/<name>.md` with numbered acceptance checks | ✋ approve spec |
| 2 | `/ui-explore <capability>`: mock-data prototype following DESIGN.md; screenshot, critique against frontend-design, iterate (web via Playwright, Compose via Paparazzi/Roborazzi) | strong | approved screens | ✋ approve look |
| 3 | `/slice <capability>`: split the spec into vertical slices, one module in one app each. Each brief is self-contained (ExecPlan style): goal, files, **reference file to copy**, test to write first, verify command, how "done" is observed, and "strong model required" for sync/migrations/contract slices | strong | briefs in `docs/work/<date>-<slug>.md` | glance |
| 4 | `/build`: fresh session. Shell blocks load the next brief, `git log -15` and `just smoke`. Fix red before new work; one slice → test → code → `just check` → commit (real message) → update work file. **After the same check fails twice: stop, record the blocker, escalate.** | the user's choice (cheap by default) | commits | — |
| 5 | `reviewer` subagent on **every** slice: diff vs spec, TASTE.md, principles; correctness and spec gaps only, no style nitpicks | strong (fixed) | findings fixed | — |
| 6 | `qa` subagent: runs acceptance checks on the live stack (Playwright, Maestro, sync scenario) and reports with evidence | cheap | pass/fail evidence | — |
| 7 | Hand-off: a demo script (what to click), screenshots, test output | — | — | ✋ final check |
| 8 | `/retro`: turn each correction into lint rule > reference code > TASTE.md example > AGENTS.md line > skill edit. Also archive and remove harness lines that haven't been needed lately | strong | harness diff | ✋ choose |

**When a requirement changes:** `/spec` (edit the spec) → `/rebuild <capability>` deletes the capability module in each app and rebuilds it through `/slice` and `/build`. Data and contract changes go through migrations, which are an ask-gate.

---

## 7. Model routing (cheap models: claude-haiku-5.5, gpt-6-luna, gpt-5.6-luna)

- Strong (claude-opus-5.5 / gpt-6.2-sol): `/spec`, ADR options, `/ui-explore`, `/slice`, `/retro`, `reviewer`, any slice marked "strong model required".
- Cheap: `/build` for routine slices, `qa`, code search.
- Never cheap: sync/conflict logic, migrations, cross-app contract changes, UI design.
- Configured with `model:` in command/agent frontmatter, not in AGENTS.md. A `steps` limit on build sessions.

Why: small models' instruction-following degrades quickly as instructions grow, and a separate evaluator pays off most when the task is beyond what the model does reliably alone. So plans get *more* detailed when the executor is cheaper, and the reviewer stays strong.

Making it work for small models: AGENTS.md ≤60 lines; each command loads only that step's context; `just new-module` generates the skeleton; copy the reference module; quiet, fail-fast checks; lint messages say how to fix; format on write; state loaded through shell blocks.

**Measure:** after the reference module exists, run 2–3 identical briefs on Haiku 5.5, GPT-6 Luna and a strong model in separate worktrees. Compare whether checks pass, reviewer findings, and how many corrections the user would make. Record the results in `docs/models.md`; re-run when new models ship.

---

## 8. Checks and verification

- `just check` (per app and at the root): format check, lint, compile/typecheck, unit tests. Output goes through a quiet wrapper (✓ on pass, only the failure on fail), stopping at the first failure. Gradle runs quietly.
- Ports and DB names come from environment variables so worktrees can run side by side.
- Web: Playwright e2e + Playwright MCP for live checks/screenshots.
- Android: Paparazzi or Roborazzi (JVM screenshots), Maestro flows on an emulator.
- Server: Ktor test host plus integration tests against a real DB (Testcontainers).
- **Sync scenario test:** write offline on client A → reconnect → the change appears on B and on web; plus a conflict case. This test proves the architecture works.
- Runtime: `just up` (Docker Compose), `just logs` (structured JSON, easy to grep).
- lefthook pre-commit (fast checks); GitHub Actions (`just check` + e2e).
- Definition of done (AGENTS.md): `just check` and the relevant e2e/sync checks green, with the command output pasted.

---

## 9. Bootstrap order (one session each)

1. **Harness skeleton** ✓ DONE (`213ccd5`). `AGENTS.md` draft (≤60 lines; leave stack-specific commands as TODO until step 4), `opencode.jsonc` (§5), the 6 commands, the 2 agents, vendored `frontend-design` + `skill-creator` from `github.com/anthropics/skills` @ `8a1541c4a3ffa5a20a5a91de0dcf3f0bab1d1ef4` (keep LICENSE.txt), doc stubs, `.gitignore` update. Commit the deletion of the old code separately first (with a real message). Verify: global skills are no longer listed, `/spec` appears, the reviewer can't edit.
2. **Product re-scope** ✓ DONE. Interview completed → `docs/PRODUCT.md` (single-page, `tasks` only for v1, full parity on offline-first Android and desktop web).
3. **Architecture decisions D1–D5** ✓ DONE. ADRs `docs/decisions/0001–0005` + `docs/ARCHITECTURE.md` written (PowerSync self-hosted + PostgreSQL, shared Kotlin `:contract` + OpenAPI for web, online-only web, LAN-only for v1).
4. **Walking skeleton** ✓ DONE (`docs/work/2026-12-15-walking-skeleton.md`): all three apps, one trivial synced entity end to end, `just up/check/e2e/smoke`, the sync scenario test, `just new-module`, boundary lint, CI, Lefthook, and `AGENTS.md` commands.
5. **Design exploration** ← NEXT: 3 distinct directions → the user picks → `DESIGN.md`, web tokens, Compose theme, decide the component foundation.
6. **First capability (Tasks)** under close review → reference module; TASTE.md filled from real corrections; `/retro`; model routing measurement (§7).
7. From then on: §6 for every feature. Every few features, prune the harness in `/retro`.

Note on skill-creator: its eval and description-optimizer scripts call `claude -p`; in OpenCode only the draft → test with subagents → iterate loop works until those scripts are adapted.
