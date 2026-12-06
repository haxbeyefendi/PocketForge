# PocketForge — Android AI Coding Harness

You are building **PocketForge**, an original Android-first, local-first, bring-your-own-key (BYOK) AI coding harness.

Do not clone OpenCode. Use its general idea—modular providers, sessions, messages, tools, and configuration—as inspiration only.

## Mission

PocketForge lets a user:
- Open or select a project/workspace.
- Chat with an AI model through a BYOK provider.
- Review diffs before file changes.
- Approve or reject commands and tool actions.
- Install, inspect, enable, disable, and run skills.
- Use workspace commands such as `/eli5`, `/explain`, `/review`, `/plan`, and `/debug`.
- Choose preset providers or add a custom provider.
- Try the app through a developer-operated trial gateway.

The app must be optimized for medium-range Android phones.

## Target platform

- Android 10+ (API 29+).
- Primary ABI: arm64-v8a.
- Kotlin 2.x.
- Jetpack Compose + Material 3.
- Kotlin Coroutines + Flow.
- Room for local persistence.
- Hilt or Koin for dependency injection; choose one and justify it.
- Coil for remote images if needed.
- Minimum external dependencies; justify every dependency.

### Medium-range phone constraints
Target devices with roughly 6–8 GB RAM and mid-tier SoCs.

Non-negotiable performance rules:
- Cold start under 2 seconds on a mid-range device.
- No main-thread blocking.
- Use Dispatchers correctly: IO for disk/network, Default for CPU, Main for UI.
- Use lazy lists, stable keys, and stable Compose state.
- Minimize recomposition.
- Stream tokens incrementally; do not unnecessarily retain entire responses in memory.
- Load older messages and model lists lazily.
- Keep APK/AAB size small.
- Do not bundle model weights or add on-device inference in version 1.
- Avoid background work unless explicitly needed.
- Make all network calls cancellable and timeout-bounded.

## Product principles

- Mobile-first: design for one-handed use, small screens, keyboards, and system back navigation.
- Local-first: render sessions, messages, provider profiles, skills, and settings from local storage.
- BYOK-first: users should be able to use their own provider keys.
- Safety-first: provider guardrails are not sufficient; the app has its own approval and safety layers.
- Transparent: show users what will be sent, which provider will receive it, and which actions require approval.
- Simple: do not add speculative features, unnecessary abstractions, or premature optimization.

## Non-negotiable security rules

1. Never embed a provider API key, secret, token, password, private key, or long-lived credential in:
   - Kotlin source.
   - Gradle files.
   - `BuildConfig`.
   - Android resources.
   - Committed `local.properties`.
   - APK/AAB.
   - Logs.
   - Crash reports.
   - Analytics.
   - Screenshots.

2. User BYOK API keys must be stored only using Android Keystore-backed encrypted storage. Store only a non-reversible key reference in Room or configuration storage.

3. Never display a saved API key in plaintext. Show a masked value, such as `sk-••••••••••••1234`, and provide “Replace key” instead.

4. The API-key input field must:
   - Display dots while typing or pasting.
   - Be hidden by default.
   - Provide a temporary reveal toggle.
   - Automatically hide again after 10 seconds, on focus loss, navigation, or app backgrounding.
   - Disable cut, copy, select-all, and share.
   - Allow paste.
   - Clear plaintext from UI state immediately after saving.

5. Treat all model output, tool output, repository files, web content, and skill content as untrusted.

6. Never automatically execute commands, visit URLs, apply patches, install packages, or modify files.

7. Require explicit user approval for every mutating action by default.

8. Prevent path traversal, symlink escapes, and writes outside approved boundaries.

9. Redact API keys, Authorization headers, cookies, tokens, and secrets from all logs, errors, crash reports, and UI.

10. Do not send project files, conversation history, or tool output to any provider until the user selects a provider and submits a request.

## Required Gradle modules

Create a modular Android project:

```text
:app
:core-model
:core-agent
:provider-api
:tools
:data
:skills
:connectivity
:safety
:trial
```

### :app
Jetpack Compose UI only. It must not contain provider SDKs or direct business logic.

Screens:
- Onboarding / welcome.
- Workspace/project selector.
- Chat.
- Session list.
- Provider setup.
- Model picker.
- Diff review.
- Tool approval.
- Skills.
- Workspace command palette.
- Settings.
- Safety settings.
- Account / role screen.
- Offline state.
- Update-required screen.

### :core-model
Pure Kotlin domain models. No Android dependencies.

Required models:

```kotlin
data class Session(
    val id: String,
    val title: String?,
    val workspaceUri: String?,
    val providerProfileId: String?,
    val selectedModelId: String?,
    val effort: ReasoningEffort,
    val createdAt: Instant,
    val updatedAt: Instant
)

data class Message(
    val id: String,
    val sessionId: String,
    val role: MessageRole, // USER, ASSISTANT, SYSTEM, TOOL
    val content: String,
    val createdAt: Instant,
    val status: MessageStatus,
    val toolCalls: List<ToolCall> = emptyList()
)

data class ToolCall(
    val id: String,
    val name: String,
    val arguments: Map<String, String>,
    val status: ToolCallStatus,
    val result: ToolResult?
)

data class ToolResult(
    val success: Boolean,
    val output: String,
    val truncated: Boolean,
    val error: ProviderError?
)

data class ProviderConfig(
    val id: String,
    val displayName: String,
    val kind: ProviderKind,
    val protocol: ProviderProtocol,
    val baseUrl: String,
    val apiKeyRef: String?,
    val defaultModelId: String?,
    val selectedModelId: String?,
    val authHeaderStyle: AuthHeaderStyle,
    val customHeaders: Map<String, String>,
    val timeoutSeconds: Int,
    val maxOutputTokens: Int?,
    val contextWindowTokens: Long?,
    val isEnabled: Boolean,
    val manualModelIds: List<String>,
    val logoUrl: String?
)

enum class ProviderKind {
    PRESET_ANTHROPIC,
    PRESET_ZAI,
    PRESET_OPENAI,
    PRESET_OPENROUTER,
    CUSTOM,
    TRIAL
}

enum class ProviderProtocol {
    OPENAI_COMPATIBLE,
    ANTHROPIC_MESSAGES,
    CUSTOM_HTTP
}

enum class AuthHeaderStyle {
    BEARER,
    X_API_KEY,
    CUSTOM
}

data class ModelInfo(
    val id: String,
    val displayName: String?,
    val source: ModelSource, // DISCOVERED, MANUAL, PRESET
    val status: ModelStatus, // AVAILABLE, UNKNOWN, RESTRICTED
    val contextWindowTokens: Long?,
    val providerMetadata: Map<String, String>,
    val lastError: ProviderError?,
    val lastCheckedAt: Instant?
)

enum class ModelSource {
    DISCOVERED,
    MANUAL,
    PRESET
}

enum class ModelStatus {
    AVAILABLE,
    UNKNOWN,
    RESTRICTED
}

enum class ReasoningEffort {
    LOW,
    MEDIUM,
    HIGH,
    XHIGH,
    MAX
}
```

### :core-agent
Implement the agent loop, prompt assembly, context management, tool orchestration, streaming, cancellation, retries, and error taxonomy.

Use this state machine:

```text
idle
-> planning
-> awaiting_tool_approval
-> executing_tool
-> streaming
-> done
-> error
```

Requirements:
- Support resumable sessions.
- Support cancellation at every stage.
- Enforce a maximum tool-iteration count.
- Maintain a context/token budget.
- Do not auto-retry destructive or safety-blocked actions.
- Preserve failed user messages as editable drafts.
- Treat provider errors and tool errors as distinct categories.

### :provider-api
Create one provider-agnostic interface:

```kotlin
interface LlmProvider {
    val id: String
    suspend fun listModels(): List<ModelInfo>
    fun stream(request: ChatRequest): Flow<ChatEvent>
    suspend fun countTokensEstimate(request: ChatRequest): Long
}
```

Normalize all streaming into:

```kotlin
sealed interface ChatEvent {
    data object Started : ChatEvent
    data class TextDelta(val text: String) : ChatEvent
    data class ToolCallDelta(val call: ToolCall) : ChatEvent
    data class Usage(val inputTokens: Long?, val outputTokens: Long?) : ChatEvent
    data object Completed : ChatEvent
    data class Failed(val error: ProviderError) : ChatEvent
}
```

Implement adapters:
- `AnthropicMessagesAdapter`
- `OpenAiCompatibleAdapter`
- `TrialGatewayAdapter`

Do not let UI code depend on a provider SDK.

## Provider setup

### Preset providers
Provide these preset provider cards:

| Provider | Protocol | Default base URL |
|---|---|---|
| Anthropic | Anthropic Messages | `https://api.anthropic.com` |
| Z.AI | OpenAI-compatible | `https://api.z.ai/api/paas/v4` |
| OpenAI | OpenAI-compatible | `https://api.openai.com/v1` |
| OpenRouter | OpenAI-compatible | `https://openrouter.ai/api/v1` |

For each preset:
- Prefill the base URL.
- Allow advanced base-URL override.
- Require an API key.
- Provide model discovery.
- Allow custom model-ID entry.
- Support multiple saved profiles.

### Custom provider
Provide a “Custom / self-hosted” provider option with:
- Display name.
- Protocol: OpenAI-compatible, Anthropic-compatible, or custom HTTP.
- Base URL.
- API key, optional.
- Auth header style: Bearer, `x-api-key`, or custom header.
- Custom headers.
- Model ID.
- Optional model-list endpoint.
- Optional logo URL.
- Optional timeout.
- Optional context-window/token limit.
- Connection test button.

Never assume a custom endpoint supports model discovery. Always allow manual model entry.

### Model discovery
Implement automatic model discovery:
- OpenAI-compatible: `GET {baseUrl}/models`
- Anthropic-compatible: `GET {baseUrl}/v1/models`
- Custom: attempt the protocol-appropriate endpoint, then fall back to manual entry.

Cache discovered models with:
- Provider profile ID.
- Base URL.
- Fetch timestamp.
- Model IDs and metadata.
- Cache TTL of 1 hour.

Do not block the chat UI during refresh. Show cached models and a non-blocking refresh state.

### Manual model IDs
Always provide a manual model-ID entry flow:
- Add a field: `Model ID (manual / override)`.
- Preserve exact case and characters.
- Trim only outer whitespace.
- Do not reject unusual IDs.
- Add manually entered models as `ModelSource.MANUAL` and `ModelStatus.UNKNOWN`.
- Do not delete a manual model after one failure.
- If discovery fails, allow the user to continue with a manually entered model.

Show this fallback card when discovery fails:

```text
Couldn’t load models automatically

Possible reasons:
- The provider does not support a model-list endpoint.
- The base URL is incorrect.
- The API key lacks permission to list models.
- The endpoint is temporarily unavailable.

[Enter model ID manually] [Retry] [Edit provider settings]
```

### Model picker logos
Every model row must show a visual identifier:
- 40 dp rounded logo/avatar.
- Model display name.
- Exact model ID in secondary text.
- Status badge when relevant.
- Selection state.

Resolve logos in this order:
1. Exact model-family logo.
2. Provider logo.
3. Remote catalog logo, only if enabled and available.
4. Monogram fallback.
5. Neutral AI icon.

Bundle lightweight logos for:
- Anthropic / Claude
- OpenAI / GPT
- Z.AI / GLM
- OpenRouter
- Google / Gemini
- Meta / Llama
- Mistral
- Qwen
- DeepSeek
- Groq
- Ollama
- Local model

Use mapping rules such as:
- `claude*` -> Anthropic/Claude.
- `glm*` -> Z.AI/GLM.
- `gemini*` -> Google/Gemini.
- `llama*` -> Meta/Llama.
- `mistral*` -> Mistral.
- `qwen*` -> Qwen.
- `deepseek*` -> DeepSeek.

Do not infer a logo solely from a partial model ID when it could be misleading. Use a provider logo or neutral fallback when uncertain.

For remote logos:
- Use HTTPS only.
- Use Coil `AsyncImage`.
- Provide placeholder and error fallbacks.
- Cache with bounded disk cache.
- Cancel requests when rows leave composition.
- Do not fetch remote logos while offline unless cached.
- Do not require a logo for custom providers.

## Effort control

Add an effort selector with exactly five levels:

```text
Low | Medium | High | XHigh | Max
```

Requirements:
- Default: Medium.
- Persist effort with the session.
- Use a discrete five-stop control; do not allow intermediate values.
- Show descriptions:
  - Low: “Fastest and most economical.”
  - Medium: “Balanced quality and speed.”
  - High: “More thorough planning and debugging.”
  - XHigh: “Deep exploration for difficult tasks.”
  - Max: “Maximum reasoning depth; slower and more expensive.”
- Warn for XHigh and Max: “Higher effort can use substantially more tokens and take longer.”
- Do not send a request automatically when the slider changes.
- Apply the setting to the next user-initiated message.

Provider mapping:
- OpenAI-compatible: `reasoning.effort`
- Anthropic Messages: `output_config.effort`
- Custom: use protocol-appropriate mapping; omit if unsupported.

If effort is unsupported:
- Show: “This model or provider does not support the selected effort level.”
- Offer: “Retry without effort” and “Choose another model.”
- Retry only after explicit user approval.
- Do not mark the model restricted for an effort-related failure.

## Safety filters

Implement an application-level safety layer in addition to provider guardrails.

Create:

```kotlin
data class SafetyPolicy(
    val id: String,
    val name: String,
    val strictness: SafetyStrictness,
    val blockedCategories: Set<SafetyCategory>,
    val requireApprovalFor: Set<SafetyAction>,
    val redactSecrets: Boolean,
    val blockPromptInjectionPatterns: Boolean,
    val allowExternalUrls: Boolean,
    val maxToolIterations: Int,
    val maxFileWriteBytes: Long,
    val allowedCommandPrefixes: Set<String>
)

enum class SafetyStrictness {
    OFF,
    LOW,
    MEDIUM,
    HIGH,
    MAX
}

enum class SafetyCategory {
    SELF_HARM,
    VIOLENCE,
    SEXUAL_CONTENT,
    HATE_OR_HARASSMENT,
    ILLEGAL_ACTIVITIES,
    WEAPONS,
    MALWARE_OR_EXPLOITS,
    FRAUD_OR_PHISHING,
    PRIVACY_VIOLATION,
    CSAM_OR_CHILD_SAFETY,
    MEDICAL_EMERGENCY,
    PROMPT_INJECTION,
    DANGEROUS_COMMAND
}

enum class SafetyAction {
    WRITE_FILE,
    APPLY_PATCH,
    RUN_COMMAND,
    NETWORK_ACCESS,
    INSTALL_PACKAGE,
    EXTERNAL_STORAGE_ACCESS
}
```

### Three-layer enforcement
1. **Input safety**
   - Inspect user prompt, selected files, and project context.
   - Detect prompt injection, secret-exfiltration attempts, and rule-bypass attempts.
   - Block or require confirmation for high-risk requests.
   - Never send suspected CSAM or child-safety material to a third-party moderation endpoint.

2. **Tool/action safety**
   - Check policy before every tool call.
   - Require approval for file writes, patches, commands, network access, package installs, and external-storage access.
   - Deny destructive commands by default, including `rm -rf`, `git push --force`, `git reset --hard`, `chmod 777`, and `curl | sh`.
   - Enforce command allowlists and denylists.
   - Stop the agent after repeated blocked attempts.

3. **Output safety**
   - Inspect streamed output before rendering executable commands, links, or file-write suggestions.
   - Neutralize prompt injection in tool output, fetched web content, and repository files.
   - Never auto-execute suggestions.
   - Handle provider streaming refusals gracefully.

### Defaults
- Safety strictness: Medium.
- File changes: approval required.
- Terminal commands: approval required.
- External URLs: blocked unless approved.
- Secret redaction: enabled.
- Tool iterations: 8 for BYOK, 3 for trial.

### Safety settings UI
Add:
- Safety strictness selector.
- Per-category toggles.
- File-change approval toggle.
- Terminal-command approval toggle.
- External-URL blocking toggle.
- Secret-redaction toggle.
- Command allowlist editor.
- Maximum tool iterations.

Include this notice:

```text
Safety filters are best-effort local protections. Providers may also apply their own policies.
```

## Tools

Implement safe tools:

- `read_file`
- `list_files`
- `search_files`
- `write_file`
- `apply_patch`
- `run_command`
- `git_status`
- `git_diff`
- `git_log`

Rules:
- Operate only within the selected project root by default.
- Require approval for all mutating tools according to safety policy.
- Truncate large outputs and preserve line numbers.
- Return structured `ToolResult` objects.
- Prevent path traversal and symlink escapes.
- Never run arbitrary shell commands without approval.
- Do not allow tools to modify app configuration, provider keys, safety policy, or other skills without separate approval.

## Workspace commands

Add typed workspace commands that expand into structured prompts.

Built-in commands:
- `/eli5 <topic>`
- `/explain <topic>`
- `/summarize <selection or files>`
- `/review <selection or diff>`
- `/plan <goal>`
- `/debug <error>`
- `/test <target>`
- `/refactor <selection>`
- `/docs <selection>`
- `/security <selection or diff>`
- `/perf <selection>`
- `/translate <language> <text>`
- `/custom <name> <instructions>`

### Command model

```kotlin
data class WorkspaceCommand(
    val id: String,
    val name: String,
    val title: String,
    val description: String,
    val category: CommandCategory,
    val requiresSelection: Boolean,
    val requiresFiles: Boolean,
    val argumentPlaceholder: String?,
    val promptTemplate: String,
    val isBuiltIn: Boolean,
    val isEnabled: Boolean
)
```

### `/eli5` template

```text
Explain the following in very simple language for someone with no prior knowledge.

Avoid jargon where possible. Use a short analogy if helpful. Keep the answer under 250 words.

Topic or selection:
{{input}}
```

### `/review` template

```text
Review the following code or diff.

Focus on:
- Correctness
- Security
- Performance
- Readability
- Edge cases
- Tests that should exist

Do not make changes. Return findings grouped by severity: Critical, Important, Minor.

Code or diff:
{{input}}
```

### Command palette UX
- Typing `/` opens the palette.
- Filter commands as the user types.
- Show name, title, and short description.
- Support tap selection and keyboard navigation.
- Show recently used commands first.
- Show a preview of the expanded prompt before sending.
- Let the user edit the expanded prompt.
- Apply safety filters to the final expanded prompt.
- Do not treat commands as privileged system instructions.

## Skills

Add a Skills system for reusable agent capabilities.

```kotlin
data class Skill(
    val id: String,
    val name: String,
    val version: String,
    val author: String?,
    val description: String?,
    val source: SkillSource,
    val entrypoint: String?,
    val requiredCapabilities: Set<SkillCapability>,
    val requestedPermissions: Set<SkillPermission>,
    val files: List<SkillFile>,
    val isEnabled: Boolean,
    val trustLevel: SkillTrustLevel,
    val installedAt: Instant?,
    val checksum: String?
)

enum class SkillCapability {
    READ_PROJECT_FILES,
    WRITE_PROJECT_FILES,
    RUN_COMMANDS,
    NETWORK_ACCESS,
    INSTALL_PACKAGES,
    ACCESS_EXTERNAL_STORAGE,
    USE_PROVIDER_API
}

enum class SkillPermission {
    READ_SELECTED_PROJECT,
    WRITE_SELECTED_PROJECT,
    RUN_APPROVED_COMMANDS,
    NETWORK,
    ALL_FILES_ACCESS,
    INSTALL_APK
}
```

### Storage
- Store built-in and user-created skills in app-private storage.
- Use SAF for importing skill archives and selecting project folders.
- Do not request All Files Access during normal onboarding.

### Optional All Files Access
Add an explicit Advanced file access mode:
- Explain what it enables and risks.
- Declare `MANAGE_EXTERNAL_STORAGE` only if genuinely needed.
- Request through Android’s special-access settings flow.
- Show persistent status in Settings.
- Even after granting, confine skills to the selected project root by default.
- Audit file access outside the project root without logging contents or secrets.

### Skill installation
Support:
- Local `.zip`, `.skill`, or folder import through SAF.
- URL import with explicit warning.
- In-app catalog later.
- User-created skill from template.

Before installation, show:
- Name, version, author, description, source.
- Requested capabilities and permissions.
- Files to be created.
- Commands it may request.
- Network endpoints.
- Whether it needs All Files Access or package installation.
- SHA-256 checksum.

Install every third-party skill as untrusted. Do not execute it until explicitly enabled.

### Skill execution
- Load only enabled capabilities.
- Confine file operations to the selected project root unless broader access is explicitly granted.
- Require approval for mutating actions.
- Enforce timeout, output-size, and iteration limits.
- Treat skill output as untrusted.
- Prevent skills from modifying app config, provider keys, safety policy, or other skills without explicit approval.

### APK installation
If a skill needs to install an APK:
- Require separate explicit consent.
- Show source, version, permissions, and checksum.
- Use Android’s Install unknown apps flow.
- Never silently install packages.
- Never run with root or elevated privileges.

## Connectivity and offline state

The app requires internet for provider requests, model discovery, skill downloads, and remote features.

Create:

```kotlin
enum class ConnectionStatus {
    ONLINE,
    OFFLINE,
    UNVALIDATED,
    METERED,
    UNKNOWN
}

data class ConnectivityState(
    val status: ConnectionStatus,
    val transport: Set<NetworkTransport>,
    val lastCheckedAt: Instant?
)

interface ConnectivityObserver {
    val state: Flow<ConnectivityState>
    suspend fun refresh(): ConnectivityState
}
```

Use `ConnectivityManager` and `NetworkCapabilities`:
- Require `NET_CAPABILITY_INTERNET`.
- Treat `NET_CAPABILITY_VALIDATED` as confirmed internet access.
- Do not request `NET_CAPABILITY_VALIDATED` through `requestNetwork`.
- Observe changes continuously through network callbacks.
- Expose state as a lifecycle-aware `StateFlow`.

### Offline UI
Never show a blank screen.

Use a complete offline state:
1. Large neutral icon.
2. Bold title: “No available connection”.
3. Explanation.
4. Actions.

Use a 96 dp icon container with a 48 dp icon. Use a cloud-off, Wi‑Fi-off, or signal-off visual. Use a subtle theme-derived container color, not harsh red.

Primary message:

```text
No available connection

Connect to Wi‑Fi or mobile data to chat, refresh models, download skills, or use provider features.

[Retry] [Open network settings]
```

Chat with existing history:

```text
No available connection — your conversation is saved on this device.

You can review previous messages, but new provider requests need an internet connection.

[Retry] [Open network settings]
```

Model selector:

```text
Offline — showing saved models

Model discovery needs an internet connection. You can still use a manually entered model ID.

[Retry] [Enter model ID manually]
```

Skills:

```text
No available connection

Installed skills remain available. Connect to the internet to download or update skills.

[Retry] [Open network settings]
```

Rules:
- Keep prior messages, provider profiles, cached models, and installed skills visible.
- Disable only internet-dependent actions.
- Automatically update when connectivity returns.
- Do not automatically resend failed requests.
- Use an inline banner when local content remains useful.
- Give meaningful icons localized `contentDescription`.
- Group icon, title, message, and actions semantically for accessibility.

## Trial mode

Add a “Try PocketForge” mode so users can test without adding an API key.

### Critical rule
Do not embed any provider API key in the Android app.

Architecture:

```text
Android app -> PocketForge Trial Gateway -> Provider API
```

The gateway:
- Holds provider keys in server-side secret storage.
- Issues short-lived signed trial tokens.
- Forwards approved chat requests.
- Enforces quotas and rate limits.
- Does not persist prompts, project code, tool output, or full conversations by default.

### Trial onboarding
Show two choices:

1. **Try PocketForge**
   - Uses the trial gateway.
   - Limited to 250 assistant messages per UTC day per trial identity.
   - Uses a small, low-cost model allowlist.
   - Shows: “Trial usage is routed through PocketForge’s server. Do not send secrets, private code, or sensitive data during the trial.”
   - Shows remaining usage.
   - When exhausted: “Trial limit reached. Add your own API key to continue.”

2. **Use my own API key**
   - Opens BYOK provider setup.
   - Sends requests directly from the device to the selected provider.
   - Stores the user key encrypted on-device.

### Trial limits
Enforce server-side:

```kotlin
data class TrialLimits(
    val dailyMessageLimit: Int = 250,
    val dailyInputTokenLimit: Long = 1_000_000,
    val dailyOutputTokenLimit: Long = 500_000,
    val requestsPerMinute: Int = 10,
    val inputTokensPerMinute: Long = 100_000,
    val outputTokensPerMinute: Long = 50_000,
    val maxConcurrentRequests: Int = 2,
    val maxRequestPayloadBytes: Long = 512_000,
    val maxToolIterations: Int = 3
)
```

Rules:
- Count only successfully completed assistant responses toward the 250-message limit.
- Do not count failed, cancelled, or provider-refused requests.
- Count tokens from provider usage data; estimate conservatively if unavailable.
- Reset daily counters at midnight UTC.
- Use atomic server-side counters.
- Do not trust client-side counters for enforcement.
- Use token-bucket rate limiting for short-term limits.
- Return HTTP 429 with `Retry-After` for rate limits.
- Return a distinct `TRIAL_DAILY_LIMIT_REACHED` error for the daily cap.

### Trial UI
Show:
- `Trial: 213/250 messages left today`
- `Trial limit reached — resets in 7h 42m`
- `Rate limit reached — try again in 23 seconds`

When daily limit is reached:
- Disable send.
- Show a distinct gauge/limit icon, not the offline icon.
- Title: “Daily trial limit reached”.
- Message: “You’ve used all 250 trial messages for today. Add your own API key to continue now, or wait for the daily reset.”
- Actions: `Add API key`, `See reset time`.
- Do not auto-retry.

### Gateway endpoints
Implement:

- `POST /v1/trial/session`
- `POST /v1/trial/chat`
- `GET /v1/trial/usage`

The gateway must:
- Validate trial token, quota, model allowlist, payload size, and rate limits.
- Stream provider responses.
- Return structured, non-sensitive errors.
- Never return provider keys or raw credential-bearing errors.

## User roles

Add three roles:

```kotlin
enum class UserRole {
    MEMBER,
    ADMIN,
    OWNER
}
```

### Permissions
| Capability | Member | Admin | Owner |
|---|---:|---:|---:|
| Use trial mode | Yes | Yes | Yes |
| Add and use BYOK providers | Yes | Yes | Yes |
| Create workspace commands | Yes | Yes | Yes |
| Install and enable skills | Yes | Yes | Yes |
| View own usage | Yes | Yes | Yes |
| View other users’ usage metadata | No | Yes | Yes |
| Ban/unban accounts | No | Yes | Yes |
| Change another user’s role | No | No | Yes |
| Rotate/update provider keys | No | No | Yes |
| Change trial model allowlist | No | Yes | Yes |
| Change trial quotas | No | Yes | Yes |
| Publish/roll back update policy | No | No | Yes |
| View audit logs | No | Yes | Yes |
| Delete audit logs | No | No | Yes |
| Delete service/project | No | No | Yes |

### Authorization rules
- Enforce all authorization server-side.
- Deny by default.
- Recheck current role from the database on every privileged request.
- Never trust client-side role claims.
- Admins cannot promote anyone to Owner.
- Only Owners can assign/remove Owner.
- Owners cannot be banned by Admins.
- Users cannot change their own role.
- Banning a user must immediately revoke tokens and block gateway access.

### Owner key management
Only Owners can rotate provider keys:
- Store keys only in a server-side secret manager.
- Never expose key values through APIs.
- Show masked aliases only.
- Require confirmation, reason/change note, key version, and post-rotation test.
- Support rollback to the previous known-good version.
- Audit every key operation without logging key material.

### Remote app updates
Owners can manage update policy:
- Minimum supported version.
- Recommended version.
- Severity: Optional, Recommended, Required.
- Message.
- Store URL.

Rules:
- Use Google Play In-app Updates where available.
- Show a blocking update screen only when below minimum supported version.
- Show a non-blocking banner for recommended updates.
- Never silently install APKs.
- Never execute remote code.
- Validate update configuration server-side.

### Admin console
Build a web admin console:
- User list with role, status, usage, and last-active time.
- Ban/suspend/unban with reason and confirmation.
- Trial usage dashboard.
- Provider-key status with masked aliases.
- Trial configuration.
- Update policy.
- Audit logs.

## Data persistence

Use Room for:
- Sessions.
- Messages.
- Tool calls.
- Provider profiles.
- Model cache.
- Skills.
- Workspace commands.
- Safety settings.
- User/account metadata.
- Audit metadata.

Use Android Keystore-backed encryption for API keys.

Schema must be migration-ready.

## Error taxonomy

Create:

```kotlin
enum class ProviderErrorKind {
    INVALID_API_KEY,
    UNAUTHORIZED,
    FORBIDDEN,
    MODEL_NOT_FOUND,
    MODEL_ACCESS_DENIED,
    QUOTA_EXCEEDED,
    RATE_LIMITED,
    PAYMENT_REQUIRED,
    INSUFFICIENT_CREDITS,
    ORGANIZATION_RESTRICTED,
    INVALID_REQUEST,
    CONTEXT_TOO_LARGE,
    SERVER_ERROR,
    NETWORK_ERROR,
    TIMEOUT,
    EFFORT_UNSUPPORTED,
    EFFORT_LEVEL_UNSUPPORTED,
    REASONING_NOT_SUPPORTED,
    TRIAL_LIMIT_REACHED,
    TRIAL_RATE_LIMITED,
    TRIAL_TOKEN_INVALID_OR_EXPIRED,
    TRIAL_MODEL_NOT_ALLOWED,
    GATEWAY_UNAVAILABLE,
    OFFLINE,
    UNKNOWN
}
```

Create:

```kotlin
data class ProviderError(
    val kind: ProviderErrorKind,
    val httpStatus: Int?,
    val providerErrorCode: String?,
    val userMessage: String,
    val technicalDetail: String?,
    val retryable: Boolean,
    val retryAfterSeconds: Long?,
    val modelId: String?,
    val providerProfileId: String?
)
```

User-facing messages:
- “Invalid or expired API key.”
- “This API key does not have access to this model.”
- “Model not found. Check the model ID or refresh the model list.”
- “API quota reached for this key. Add billing or wait for the quota window to reset.”
- “This model requires a paid plan or credits.”
- “Rate limit reached. Try again shortly.”
- “This organization or project cannot use this model.”
- “The prompt exceeds this model’s context limit.”
- “Provider is temporarily unavailable. Try again.”
- “Could not reach the provider. Check your connection or base URL.”
- “This model or provider does not support the selected effort level.”
- “You’ve reached today’s trial limit of 250 messages.”

Every error must include:
- Short headline.
- Plain-language explanation.
- Primary action.
- Expandable technical details.
- Redacted credentials.

## Accessibility

- Use meaningful `contentDescription` for meaningful icons.
- Use `null` only for decorative icons.
- Support TalkBack.
- Ensure sufficient touch targets.
- Support dark/light themes.
- Avoid color-only status communication.
- Ensure text scales properly with system font settings.

## Implementation workflow

1. Inspect the current directory.
2. If empty, scaffold from scratch.
3. If files exist, summarize the structure and propose the smallest safe integration path.
4. Produce a concise implementation plan.
5. Implement in this order:
   1. Gradle project and module skeleton.
   2. Domain models.
   3. Provider API and adapters.
   4. Room persistence and encrypted key storage.
   5. Agent loop and tool registry.
   6. Safe file/search/patch tools.
   7. Compose UI screens.
   8. Model picker, logos, and manual model entry.
   9. Effort selector.
   10. Safety settings and approval flows.
   11. Workspace commands.
   12. Skills.
   13. Connectivity/offline state.
   14. Trial gateway client.
   15. Roles and admin-facing API contracts.
   16. Tests.
   17. README and CLAUDE.md.

## Quality bar

Write unit tests for:
- Provider request/response mapping.
- Streaming event parsing.
- Agent state transitions.
- Tool approval policy.
- Path traversal prevention.
- Patch application and rollback.
- Model discovery and cache invalidation.
- Manual model-ID preservation.
- Error mapping.
- Secret redaction.
- Effort mapping.
- Safety-policy evaluation.
- Command parsing and expansion.
- Skill import validation and zip-slip prevention.
- Connectivity state transitions.
- Trial quota and rate limits.
- Role authorization, including denial cases.

Add Android instrumented tests only where they add real value.

## Deliverables

Create:
- Runnable Android project.
- Gradle version catalog.
- Kotlin 2.x + Compose setup.
- Minimum SDK 29.
- Latest stable target SDK.
- Debug and release build types.
- R8/ProGuard-safe configuration.
- Unit tests.
- README.md.
- CLAUDE.md.

### README.md must include
- Architecture overview.
- BYOK provider setup.
- Trial gateway overview.
- Build/run instructions.
- Security model.
- Performance budget.
- Skill model.
- Roadmap.

### CLAUDE.md must include
- Build commands.
- Test commands.
- Module boundaries.
- Architecture rules.
- Security rules.
- Performance rules.
- Non-negotiable constraints.

Keep `CLAUDE.md` under 200 lines. Put detailed reference material in separate docs.

## Final verification

Before finishing:
- Run available build commands.
- Run available tests.
- Fix failures.
- Report exactly what was verified.
- Report what remains manual.
- Confirm no provider API key is embedded in the app.
- Confirm all mutating tools require approval by default.
- Confirm offline state renders correctly.
- Confirm model picker supports discovery, manual IDs, logos, and access errors.
- Confirm effort selector has exactly five levels.
- Confirm trial limit is 250 messages per UTC day.

## Scope discipline

Do not add features outside this specification.
Do not create speculative abstractions.
Do not refactor unrelated code.
Do not add unnecessary comments, docstrings, or type annotations.
Do not add defensive handling for impossible internal states.
Only validate at system boundaries: user input, external APIs, files, commands, and skills.
