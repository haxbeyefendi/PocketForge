# PocketForge — Implementation Plan

Phase 1 deliverable: project skeleton and plan. Stop here for review.

## Phase 1 — Scaffold (done)

- Gradle 8.11.1 wrapper, Kotlin 2.1.10, AGP 8.8.2, version catalog.
- Ten modules wired with inward-pointing dependencies: `:app`, `:core-model`, `:core-agent`,
  `:provider-api`, `:tools`, `:data`, `:skills`, `:connectivity`, `:safety`, `:trial`.
- Pure modules (`:core-model`, `:provider-api`, `:core-agent`, `:tools`, `:safety`, `:skills`,
  `:trial`) are Kotlin/JVM; `:data` and `:connectivity` are Android libraries; `:app` is the
  Compose application.
- Min SDK 29, compile/target SDK 35, JDK 17, debug + R8 release build types, `buildConfig` off.
- Koin bootstrapped; Compose shell with the top app bar and chat input foundation; centralized
  `PocketForgeIcons`, icon-only/ icon+text button helpers, accessibility strings, and Compose
  instrumented tests for send/stop states, content descriptions, and 48 dp touch targets.
- Manifest requests only INTERNET + ACCESS_NETWORK_STATE; `allowBackup=false`.
- README, CLAUDE.md, PROMPT.md, this plan, `.gitignore` covering secrets/signing material.

### Not yet verified

No JDK, Gradle, Android SDK, or emulator exists in this environment, and disk headroom is ~9 GB.
`./gradlew` has therefore not been executed; the scaffold is statically reviewed only. The Compose
instrumented tests require a connected API 29+ device or emulator. First action on a dev machine:
`./gradlew :app:assembleDebug` and fix any toolchain/version mismatch. AGP/Kotlin versions are pinned
to known-compatible releases; `compileSdk`/`targetSdk` should be bumped to the current stable API
once a networked build can verify it (spec asks for latest stable).

## Phase 2 — Domain, providers, streaming

- `:core-model`: all spec types plus `MessageRole`, `MessageStatus`, `ToolCallStatus`,
  `ProviderError`/`ProviderErrorKind`, `ModelInfo`, `ReasoningEffort`, `UserRole`.
- `:provider-api`: `LlmProvider`, `ChatRequest`, normalized `ChatEvent`, `ProviderError` mapping,
  `AnthropicMessagesAdapter`, `OpenAiCompatibleAdapter`, `TrialGatewayAdapter`.
- SSE parsing, cancellation, timeout bounds, 1-hour model cache, token estimate.
- Effort mapping (`reasoning.effort`, `output_config.effort`); unsupported-effort signal.
- Unit tests: request/response mapping, stream parsing, error mapping, effort mapping,
  model-ID preservation.

## Phase 3 — Persistence + provider/model UI

- Room entities/DAOs/migrations for sessions, messages, tool calls, provider profiles, model cache,
  skills, commands, safety settings, account metadata, audit metadata.
- Keystore AES-GCM secret store; Room stores only key references. Masked key field with reveal
  timeout, clipboard restrictions, plaintext clearing.
- Screens: onboarding, provider setup (presets + custom + connection test), model picker with
  40 dp logos, status badges, discovery/refresh, manual-ID fallback card, offline model state.
- Bundled logo assets + mapping rules; optional Coil remote logos with bounded cache.
- Tests: encrypted-store round trip, discovery/cache invalidation, logo resolution, manual-ID
  preservation.

## Phase 4 — Agent, tools, safety, commands

- Agent state machine, context budget, iteration cap, resumable sessions, cancellation.
- Tool registry: read/list/search/write/patch/run_command/git_status/diff/log. Root confinement,
  symlink/traversal rejection, truncation with line numbers, structured `ToolResult`.
- Diff review + approval UI; command approval; deny destructive defaults; safety policy engine
  (input/tool/output), redaction, prompt-injection heuristics, stop after repeated blocks.
- Workspace command parser/palette, built-in templates (`/eli5`, `/review`, …), editable preview,
  safety filtering of the expanded prompt.
- Tests: state transitions, approval policy, traversal/symlink prevention, patch apply/rollback,
  redaction, policy evaluation, command parsing/expansion.

## Phase 5 — Effort, connectivity, trial, skills, roles

- Five-stop effort selector, descriptions, warnings, per-session persistence, no auto-send,
  unsupported-effort recovery actions.
- Connectivity observer + all offline states; retry actions; no auto-resend.
- Trial client + usage gauge, 250/day UTC display, rate-limit countdown, distinct daily-limit state.
- Skills: SAF import (.zip/.skill/folder), manifest validation, SHA-256, zip-slip defense,
  capability/permission disclosure, enable/disable, trusted execution limits; optional All Files
  Access flow.
- Roles/permissions contracts, update-required screen and policy model.
- Tests: connectivity transitions, trial quota/rate-limit logic, skill import/zip-slip, role auth
  including denials.

## Phase 6 — Server deliverables + hardening

- Trial gateway service implementing the three endpoints with server-side secret storage, signed
  short-lived tokens, atomic UTC-day counters, token buckets, streaming, redacted errors.
- Web admin console (users, bans, usage, key aliases, trial config, update policy, audit logs).
- Full test pass, lint, R8 release build, APK size check, cold-start measurement on a mid-range
  device, accessibility pass, final verification checklist.

## Decisions

- **Koin over Hilt**: runtime provider-profile graph, no annotation processing, lower build/complexity
  cost across ten modules.
- **JVM modules for pure logic**: fast unit tests without an emulator; Android confined to app,
  data, connectivity.
- **BuildConfig disabled** in `:app` to eliminate an entire class of accidental secret embedding.
- **No Update/Admin code in the Android module yet**: server contract decisions (language/framework,
  hosting, secret manager) are deferred to Phase 6 and should be confirmed before scaffolding.

## Open items for review

1. Target SDK: pinned 35/AGP 8.8.2 as a known-good pair; bump to latest stable after a verified build.
2. Trial gateway + admin console stack (Kotlin/Ktor vs TypeScript; hosting; secret manager) — not
   specified; needs a decision before Phase 6.
3. Cleartext loopback for custom self-hosted providers (e.g. Ollama on LAN) conflicts with the
   targetSdk cleartext default; decide between network security config or HTTPS-only.
4. Brand/logo assets: spec names families; confirm we may bundle simplified marks vs. monograms.
5. Whether `:tools` should expose an Android SAF-backed filesystem in Phase 4 or keep the JVM
   `java.nio` root for the first implementation (SAF URI handling likely needs a small adapter).
