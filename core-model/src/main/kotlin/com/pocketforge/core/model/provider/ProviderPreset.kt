package com.pocketforge.core.model.provider

enum class ProviderPreset(
    val kind: ProviderKind,
    val brandName: String,
    val protocol: ProviderProtocol,
    val baseUrl: String,
    val authHeaderStyle: AuthHeaderStyle,
) {
    ANTHROPIC(
        kind = ProviderKind.PRESET_ANTHROPIC,
        brandName = "Anthropic",
        protocol = ProviderProtocol.ANTHROPIC_MESSAGES,
        baseUrl = "https://api.anthropic.com",
        authHeaderStyle = AuthHeaderStyle.X_API_KEY,
    ),
    ZAI(
        kind = ProviderKind.PRESET_ZAI,
        brandName = "Z.AI",
        protocol = ProviderProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://api.z.ai/api/paas/v4",
        authHeaderStyle = AuthHeaderStyle.BEARER,
    ),
    OPENAI(
        kind = ProviderKind.PRESET_OPENAI,
        brandName = "OpenAI",
        protocol = ProviderProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://api.openai.com/v1",
        authHeaderStyle = AuthHeaderStyle.BEARER,
    ),
    OPENROUTER(
        kind = ProviderKind.PRESET_OPENROUTER,
        brandName = "OpenRouter",
        protocol = ProviderProtocol.OPENAI_COMPATIBLE,
        baseUrl = "https://openrouter.ai/api/v1",
        authHeaderStyle = AuthHeaderStyle.BEARER,
    ),
    ;

    companion object {
        fun fromKind(kind: ProviderKind): ProviderPreset? = entries.firstOrNull { it.kind == kind }
    }
}
