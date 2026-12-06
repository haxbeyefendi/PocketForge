package com.pocketforge.core.model

import com.pocketforge.core.model.provider.BaseUrlNormalizer
import com.pocketforge.core.model.provider.ProviderKind
import com.pocketforge.core.model.provider.ProviderPreset
import com.pocketforge.core.model.provider.ProviderProfile
import java.net.URI
import java.util.Locale

enum class ModelFamily {
    ANTHROPIC,
    OPENAI,
    ZAI,
    OPENROUTER,
    GOOGLE,
    META,
    MISTRAL,
    QWEN,
    DEEPSEEK,
    GROQ,
    OLLAMA,
    LOCAL,
}

sealed interface ModelLogo {
    data class Bundled(val family: ModelFamily) : ModelLogo
    data class Monogram(val letter: Char) : ModelLogo
    data object Neutral : ModelLogo
}

/**
 * Resolution order: exact model family, provider logo, monogram, neutral icon.
 * Family matching is prefix-based on the model id so a partial id never
 * claims a family it does not name.
 */
object ModelLogoResolver {
    private const val OLLAMA_DEFAULT_PORT = 11434

    private val modelFamilies: List<Pair<List<String>, ModelFamily>> = listOf(
        listOf("claude") to ModelFamily.ANTHROPIC,
        listOf("glm") to ModelFamily.ZAI,
        listOf("gpt", "chatgpt", "dall-e", "whisper", "text-embedding") to ModelFamily.OPENAI,
        listOf("gemini") to ModelFamily.GOOGLE,
        listOf("llama") to ModelFamily.META,
        listOf("mistral", "mixtral", "codestral", "magistral", "pixtral", "devstral", "ministral") to
            ModelFamily.MISTRAL,
        listOf("qwen") to ModelFamily.QWEN,
        listOf("deepseek") to ModelFamily.DEEPSEEK,
    )

    private val vendorFamilies = mapOf(
        "anthropic" to ModelFamily.ANTHROPIC,
        "openai" to ModelFamily.OPENAI,
        "google" to ModelFamily.GOOGLE,
        "meta-llama" to ModelFamily.META,
        "meta" to ModelFamily.META,
        "mistralai" to ModelFamily.MISTRAL,
        "qwen" to ModelFamily.QWEN,
        "deepseek" to ModelFamily.DEEPSEEK,
        "z-ai" to ModelFamily.ZAI,
        "zhipuai" to ModelFamily.ZAI,
        "groq" to ModelFamily.GROQ,
    )

    private val openAiSeries = Regex("""^o[134](-.*)?$""")

    fun resolve(modelId: String, displayName: String?, profile: ProviderProfile?): ModelLogo {
        familyFromModelId(modelId)?.let { return ModelLogo.Bundled(it) }
        profile?.let(::providerFamily)?.let { return ModelLogo.Bundled(it) }
        monogramOf(displayName, modelId)?.let { return ModelLogo.Monogram(it) }
        return ModelLogo.Neutral
    }

    fun familyFromModelId(modelId: String): ModelFamily? {
        val segments = modelId.trim().lowercase(Locale.ROOT).split('/')
        val model = segments.last()
        if (model.isEmpty()) return null

        modelFamilies.firstOrNull { (prefixes, _) -> prefixes.any { model.startsWith(it) } }
            ?.let { return it.second }
        if (openAiSeries.matches(model)) return ModelFamily.OPENAI
        if (segments.size > 1) vendorFamilies[segments.first()]?.let { return it }
        return null
    }

    fun providerFamily(profile: ProviderProfile): ModelFamily? {
        ProviderPreset.fromKind(profile.kind)?.let { preset ->
            return when (preset) {
                ProviderPreset.ANTHROPIC -> ModelFamily.ANTHROPIC
                ProviderPreset.ZAI -> ModelFamily.ZAI
                ProviderPreset.OPENAI -> ModelFamily.OPENAI
                ProviderPreset.OPENROUTER -> ModelFamily.OPENROUTER
            }
        }
        if (profile.kind != ProviderKind.CUSTOM) return null

        val uri = runCatching { URI(profile.baseUrl) }.getOrNull() ?: return null
        val host = uri.host?.removePrefix("[")?.removeSuffix("]").orEmpty()
        val hints = "${profile.displayName} ${profile.baseUrl}".lowercase(Locale.ROOT)
        val isOllama = hints.contains("ollama") || uri.port == OLLAMA_DEFAULT_PORT
        return when {
            isOllama -> ModelFamily.OLLAMA
            BaseUrlNormalizer.isLoopbackHost(host) -> ModelFamily.LOCAL
            host.endsWith("groq.com") -> ModelFamily.GROQ
            else -> null
        }
    }

    private fun monogramOf(displayName: String?, modelId: String): Char? =
        sequenceOf(displayName.orEmpty(), modelId.substringAfterLast('/'))
            .flatMap { it.asSequence() }
            .firstOrNull { it.isLetterOrDigit() }
            ?.uppercaseChar()
}
