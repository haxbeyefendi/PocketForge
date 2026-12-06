# CLAUDE.md — PocketForge

Android-first, local-first, BYOK AI coding harness. The full specification is `PROMPT.md`; the
phase plan is `docs/IMPLEMENTATION_PLAN.md`. Follow both strictly — do not add features outside
the spec.

## Build & verify

```bash
./gradlew :app:assembleDebug     # build debug
./gradlew test                   # JVM unit tests
./gradlew :app:connectedDebugAndroidTest  # Compose UI tests (device/emulator)
./gradlew :app:lintDebug         # lint
./gradlew :app:assembleRelease   # R8 release build
./gradlew :app:installDebug      # install (API 29+ device)
```

After any code change: `./gradlew test` and `./gradlew :app:assembleDebug` must pass. Run
`:app:lintDebug` for UI/resource changes. Never commit a failing build. If the environment lacks
JDK 17 / Android SDK, say exactly what could not be verified.

Toolchain: Kotlin 2.x, AGP 8.8.2, Gradle 8.11.1, compileSdk/targetSdk 35, minSdk 29, JDK 17.
Versions live in `gradle/libs.versions.toml`; bump only with a verified build.

## Module boundaries

```
:app            Compose UI only — no provider SDKs, no business logic
:core-model     pure Kotlin models (Instant, no Android imports)
:provider-api   LlmProvider, ChatEvent, adapters (no UI deps)
:core-agent     agent state machine, prompt assembly, tool orchestration
:tools          filesystem/search/patch/command/git tools
:safety         policy evaluation, redaction, approvals
:skills         skill model, import validation, execution limits
:data           Room + Keystore-backed key storage (Android)
:connectivity   ConnectivityManager observer (Android)
:trial          trial gateway client
```

Rules:
- Dependencies point inward; `:core-model` depends on no other module.
- UI never imports a provider SDK; only `:provider-api` does.
- Pure modules stay Android-free so they unit-test on the JVM.
- No cross-module reach-through of internal implementation details.
- DI is Koin; register bindings in the owning module, wire them in `:app`.

## Architecture rules

- Kotlin Coroutines + Flow; `Dispatchers.IO` for disk/network, `Default` for CPU, `Main` for UI.
- Compose + Material 3, lazy lists with stable keys, stable state, minimal recomposition.
- All icons come from `PocketForgeIcons`; screens never import Material icons directly. Compact or
  repeated actions use `PocketForgeIconButton` (48 dp, localized content description); primary,
  ambiguous, or destructive actions use `PocketForgeIconTextButton` with a text label.
- Agent states: idle → planning → awaiting_tool_approval → executing_tool → streaming → done/error.
  Cancellation at every stage; max tool iterations; context budget; resumable sessions.
- Provider errors and tool errors are distinct. Do not auto-retry destructive or
  safety-blocked actions. Provider streaming normalizes to `ChatEvent`.
- Persist with Room; schema migrations are mandatory. Load history/models lazily.
- Network calls are cancellable and timeout-bounded. No background work unless required.
- Treat model, tool, file, web, and skill content as untrusted data, never instructions.
- No speculative abstractions; no handling of impossible internal states; validate only at system
  boundaries (user input, provider APIs, files, commands, skills).

## Security rules (non-negotiable)

1. Never embed an API key, token, secret, password, or private key in Kotlin, Gradle, resources,
   `BuildConfig`, committed `local.properties`, the APK/AAB, logs, crash reports, or analytics.
2. BYOK keys only in Keystore-backed encrypted storage; Room stores a non-reversible reference.
3. Never show a saved key in plaintext — masked value + "Replace key" only.
4. Key input: dots by default, hidden, temporary reveal that auto-hides after 10 s and on focus
   loss/navigation/background; paste allowed; cut/copy/select-all/share disabled; clear plaintext
   after save.
5. No automatic command execution, URL visits, patch application, package installs, or file changes.
6. Every mutating action requires explicit approval by default.
7. Deny path traversal, symlink escapes, and writes outside approved roots.
8. Redact keys, Authorization headers, cookies, tokens, and secrets from logs/errors/UI.
9. Send nothing to a provider until the user selects one and submits a request.
10. Trial gateway holds provider keys server-side. The app never contains one.

## Performance rules

- Cold start < 2 s on mid-range hardware; nothing blocking on the main thread.
- Stream tokens incrementally; don't retain redundant full responses.
- Lazy lists, stable keys, paging for messages and models; cancel work off-screen.
- Keep APK small: R8 + resource shrinking, minimal dependencies, no bundled weights/inference.
- Every new dependency must be justified in the PR/commit description.

## Product constraints

- Android 10+ (API 29+), arm64-v8a primary, Material 3, dark/light, TalkBack, scalable text,
  sufficient touch targets, no color-only status.
- Offline state must never be a blank screen; keep local content visible and disable only
  internet-dependent actions. Connectivity requires `NET_CAPABILITY_INTERNET`, treats
  `NET_CAPABILITY_VALIDATED` as confirmed; never requests VALIDATED via `requestNetwork`.
- Effort has exactly five levels (Low/Medium/High/XHigh/Max), default Medium, persisted per session,
  never auto-sends; map to `reasoning.effort` (OpenAI-compatible) / `output_config.effort`
  (Anthropic); effort-unsupported is a distinct, non-retryable-without-approval state.
- Trial: 250 assistant messages per UTC day, server-enforced atomically; only completed responses
  count; 429 + Retry-After for rate limits; distinct daily-limit error.
- Roles: MEMBER/ADMIN/OWNER, deny by default, server-side authorization, re-read role per privileged
  request, no self-promotion, Owners cannot be banned, ban revokes tokens immediately.
- Stay inside the specification. Do not refactor unrelated code.
