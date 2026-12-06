package com.pocketforge.core.model.provider

enum class ProviderKind(val wireValue: String) {
    PRESET_ANTHROPIC("preset_anthropic"),
    PRESET_ZAI("preset_zai"),
    PRESET_OPENAI("preset_openai"),
    PRESET_OPENROUTER("preset_openrouter"),
    CUSTOM("custom"),
    TRIAL("trial"),
    ;

    companion object {
        fun fromWire(value: String): ProviderKind? = entries.firstOrNull { it.wireValue == value }
    }
}

enum class ProviderProtocol(val wireValue: String) {
    OPENAI_COMPATIBLE("openai_compatible"),
    ANTHROPIC_MESSAGES("anthropic_messages"),
    CUSTOM_HTTP("custom_http"),
    ;

    companion object {
        fun fromWire(value: String): ProviderProtocol? = entries.firstOrNull { it.wireValue == value }
    }
}

enum class AuthHeaderStyle(val wireValue: String) {
    BEARER("bearer"),
    X_API_KEY("x_api_key"),
    CUSTOM("custom"),
    ;

    companion object {
        fun fromWire(value: String): AuthHeaderStyle? = entries.firstOrNull { it.wireValue == value }
    }
}
