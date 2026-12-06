# PocketForge

Android-first, local-first, bring-your-own-key (BYOK) AI coding harness. PocketForge runs the
agent loop on the phone, talks directly to the provider the user chooses, and gates every mutating
action behind explicit approval.

**Status: Phase 1 — Gradle scaffold + UI shell.** The app launches a Compose shell with the top app
bar and chat input foundation, centralized icon mappings, accessibility labels, and instrumented UI
tests for the compact-action behavior. Domain models, providers, persistence, tools, and full screens
land in later phases.
See [docs/IMPLEMENTATION_PLAN.md](docs/IMPLEMENTATION_PLAN.md). The full specification is
[PROMPT.md](PROMPT.md).

## Architecture overview

```
:app            Compose UI only — no provider SDKs, no business logic
:core-model     Pure Kotlin domain models (JVM, no Android deps)
:provider-api   LlmProvider interface, ChatEvent, adapters (JVM)
:core-agent     Agent state machine, prompt assembly, streaming, tool loop (JVM)
:tools          read/list/search/write/patch/command/git tools (JVM)
:safety         Policy evaluation, redaction, command allowlists (JVM)
:skills         Skill model, import validation, zip-slip defense (JVM)
:data           Room persistence + Keystore-backed key storage (Android)
:connectivity   ConnectivityManager observer + state (Android)
:trial          Trial gateway client + quota presentation (JVM)
```

Dependency direction points inward: `:app` → feature modules → `:core-model`. `:core-model` has no
project dependencies. Provider SDKs never appear in `:app`; adapters live in `:provider-api` behind
`LlmProvider`. Pure modules are Kotlin/JVM so they unit-test on the JVM without an emulator.

**Dependency injection: Koin** (not Hilt). The provider profiles are user-defined at runtime, which
fits Koin's runtime modules better than a compile-time graph; Koin also avoids annotation processing
across ten modules, keeping builds and cold start lighter. Registered in
`PocketForgeApplication`.

**Icon set:** Compose Material Icons Extended (official Compose artifact). The core icon artifact does
not contain required symbols such as Key, AttachFile, Visibility, or NetworkCheck. Icon vectors are
code, and R8 removes unused definitions from release builds. All icon choices are centralized in
`PocketForgeIcons`; screens must not import Material icons directly.

## BYOK provider setup

Presets: Anthropic (Messages), Z.AI (OpenAI-compatible), OpenAI, OpenRouter. Each profile stores a
base URL, protocol, auth header style, selected model, and timeouts. A custom/self-hosted option
supports arbitrary base URLs, optional keys, custom headers, manual model IDs, and a connection test.

- Model discovery: `GET {baseUrl}/models` for OpenAI-compatible, `GET {baseUrl}/v1/models` for
  Anthropic-compatible, cached for 1 hour per profile + base URL. Cached models render immediately;
  refresh never blocks chat.
- Manual model IDs are always available, preserve exact case, and survive discovery failures.
- API keys are never written to Room. Only a non-reversible key reference is stored; the secret
  lives in Android Keystore-backed encrypted storage. The UI shows masked values only.
- Requests go from the device directly to the provider when using BYOK.

## Trial gateway overview

The trial path is `Android app -> PocketForge Trial Gateway -> Provider API`. The gateway holds
provider keys server-side, issues short-lived signed trial tokens, enforces the 250-assistant-message
per-UTC-day cap plus token/per-minute/ concurrency limits, and streams responses. It must never
return provider keys or persist prompts, code, tool output, or conversations by default.

Planned endpoints: `POST /v1/trial/session`, `POST /v1/trial/chat`, `GET /v1/trial/usage`.
The gateway and admin console are server deliverables not yet scaffolded; stack selection is an open
decision recorded in the plan. No provider key is embedded in the app, and none will be.

## Build / run

Requirements: JDK 17, Android SDK Platform 35 + Build Tools, Android Studio Ladybug (or newer) or
the command line.

```bash
./gradlew :app:assembleDebug        # build debug APK
./gradlew :app:installDebug         # install on a connected device (API 29+)
./gradlew test                      # JVM unit tests
./gradlew :app:connectedDebugAndroidTest  # Compose UI tests (device/emulator)
./gradlew :app:lintDebug            # lint
./gradlew :app:bundleRelease        # release AAB (minify + resource shrinking)
```

`local.properties` (SDK path) and signing material are gitignored. No secrets belong in Gradle
files, resources, or `BuildConfig` — `buildConfig` is disabled in the app module.

## Security model

- No API keys, tokens, or credentials in source, resources, Gradle files, `BuildConfig`, logs, or
  committed properties. `allowBackup=false`.
- BYOK keys: Keystore-backed encryption; Room stores only an opaque key reference. Saved keys are
  masked; "Replace key" is the only edit path. The input field is masked, paste is allowed, cut /
  copy / select-all / share are disabled, reveal auto-hides after 10 s and on focus loss, navigation,
  or backgrounding; plaintext is cleared from UI state on save.
- All model, tool, repository, web, and skill content is untrusted. Nothing is auto-executed.
- Every mutating action (write, patch, command, package install, network, external storage) requires
  approval by default, on top of provider guardrails.
- Tools are confined to the selected project root; path traversal and symlink escapes are rejected;
  destructive commands are denied by default.
- Secrets are redacted from logs, errors, crash reports, and UI. `ProviderError` carries redacted
  technical detail only.
- No project data leaves the device until the user selects a provider and sends a request.

## Performance budget

- Cold start under 2 s on a mid-range device; no main-thread I/O or JSON work.
- Coroutines: `Dispatchers.IO` for disk/network, `Default` for CPU, `Main` for UI.
- Streaming tokens render incrementally; completed messages are the only full copies retained.
- Lazy lists with stable keys; message history and model lists load lazily.
- All network calls cancellable and timeout-bounded; streaming cancels when the screen leaves.
- R8 + resource shrinking on release; no model weights, no on-device inference in v1.
- No background work unless a feature explicitly needs it.

## Skill model

Skills are declarative capability bundles stored in app-private storage and imported via SAF
(`.zip`, `.skill`, or folder). Installation shows name, version, author, source, requested
capabilities/permissions, files, commands, network endpoints, and SHA-256 checksum. Third-party
skills are untrusted and disabled until the user enables them. Enabled skills run with only their
granted capabilities, confined to the selected project root, under timeout/output/iteration limits;
they cannot modify app config, provider keys, safety policy, or other skills without separate
approval. All Files Access is an explicit advanced opt-in, never part of onboarding. APK installs
require separate consent through Android's unknown-apps flow.

## Roadmap

| Phase | Scope |
|---|---|
| 1 | Gradle scaffold, module skeleton, README/CLAUDE/plan (current) |
| 2 | Domain models, provider API, Anthropic + OpenAI-compatible adapters, streaming, cancellation, unit tests |
| 3 | Room, Keystore key storage, provider setup UI, presets/custom, discovery, manual IDs, model picker logos |
| 4 | Agent loop, safe tools, approval gates, diff review, safety filters, workspace commands, sessions |
| 5 | Effort selector, connectivity/offline, trial client + 250/day UI, skills, roles, admin API contracts |
| 6 | Full test pass, release hardening, trial gateway service, web admin console, final verification |

## Non-goals (v1)

On-device inference, bundled model weights, autonomous command execution, background agents, and
features outside [PROMPT.md](PROMPT.md).
