package com.pocketforge.data.safety

import android.content.SharedPreferences
import com.pocketforge.core.model.safety.SafetyAction
import com.pocketforge.core.model.safety.SafetyCategory
import com.pocketforge.core.model.safety.SafetyPolicy
import com.pocketforge.core.model.safety.SafetyStrictness
import com.pocketforge.safety.policy.DefaultSafetyPolicies
import com.pocketforge.safety.policy.SafetyPolicyLimits
import com.pocketforge.safety.policy.SafetyPolicyStorage

/**
 * Stores the safety policy as a small set of typed preferences. Contains no
 * secrets: strictness, category/action names, booleans, limits, and command
 * prefixes.
 */
class SharedPreferencesSafetyPolicyStorage(
    private val preferences: SharedPreferences,
    private val defaults: SafetyPolicy = DefaultSafetyPolicies.medium(),
) : SafetyPolicyStorage {

    override fun load(): SafetyPolicy? {
        if (!preferences.contains(KEY_STRICTNESS)) return null
        return defaults.copy(
            strictness = decode(
                raw = preferences.getString(KEY_STRICTNESS, null),
                values = SafetyStrictness.entries,
                fallback = defaults.strictness,
            ),
            blockedCategories = decodeSet(
                raw = preferences.getString(KEY_BLOCKED_CATEGORIES, null),
                values = SafetyCategory.entries,
            ),
            requireApprovalFor = decodeSet(
                raw = preferences.getString(KEY_REQUIRE_APPROVAL, null),
                values = SafetyAction.entries,
            ),
            redactSecrets = preferences.getBoolean(KEY_REDACT_SECRETS, defaults.redactSecrets),
            blockPromptInjectionPatterns = preferences.getBoolean(
                KEY_BLOCK_PROMPT_INJECTION,
                defaults.blockPromptInjectionPatterns,
            ),
            allowExternalUrls = preferences.getBoolean(
                KEY_ALLOW_EXTERNAL_URLS,
                defaults.allowExternalUrls,
            ),
            maxToolIterations = preferences.getInt(
                KEY_MAX_TOOL_ITERATIONS,
                defaults.maxToolIterations,
            ).coerceIn(
                SafetyPolicyLimits.MIN_TOOL_ITERATIONS,
                SafetyPolicyLimits.MAX_TOOL_ITERATIONS,
            ),
            maxFileWriteBytes = preferences.getLong(
                KEY_MAX_FILE_WRITE_BYTES,
                defaults.maxFileWriteBytes,
            ).coerceAtLeast(1L),
            allowedCommandPrefixes = decodePrefixes(
                preferences.getString(KEY_ALLOWED_PREFIXES, null),
            ),
        )
    }

    override fun save(policy: SafetyPolicy) {
        preferences.edit()
            .putString(KEY_STRICTNESS, policy.strictness.name)
            .putString(KEY_BLOCKED_CATEGORIES, policy.blockedCategories.joinToString(",") { it.name })
            .putString(KEY_REQUIRE_APPROVAL, policy.requireApprovalFor.joinToString(",") { it.name })
            .putBoolean(KEY_REDACT_SECRETS, policy.redactSecrets)
            .putBoolean(KEY_BLOCK_PROMPT_INJECTION, policy.blockPromptInjectionPatterns)
            .putBoolean(KEY_ALLOW_EXTERNAL_URLS, policy.allowExternalUrls)
            .putInt(KEY_MAX_TOOL_ITERATIONS, policy.maxToolIterations)
            .putLong(KEY_MAX_FILE_WRITE_BYTES, policy.maxFileWriteBytes)
            .putString(KEY_ALLOWED_PREFIXES, policy.allowedCommandPrefixes.joinToString("\n"))
            .apply()
    }

    private fun <T : Enum<T>> decode(raw: String?, values: List<T>, fallback: T): T =
        values.firstOrNull { it.name == raw } ?: fallback

    private fun <T : Enum<T>> decodeSet(raw: String?, values: List<T>): Set<T> {
        if (raw.isNullOrEmpty()) return emptySet()
        return raw.split(',')
            .mapNotNull { name -> values.firstOrNull { it.name == name } }
            .toSet()
    }

    private fun decodePrefixes(raw: String?): Set<String> =
        raw.orEmpty()
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    companion object {
        const val PREFERENCES_NAME = "safety_policy"

        private const val KEY_STRICTNESS = "strictness"
        private const val KEY_BLOCKED_CATEGORIES = "blocked_categories"
        private const val KEY_REQUIRE_APPROVAL = "require_approval_for"
        private const val KEY_REDACT_SECRETS = "redact_secrets"
        private const val KEY_BLOCK_PROMPT_INJECTION = "block_prompt_injection"
        private const val KEY_ALLOW_EXTERNAL_URLS = "allow_external_urls"
        private const val KEY_MAX_TOOL_ITERATIONS = "max_tool_iterations"
        private const val KEY_MAX_FILE_WRITE_BYTES = "max_file_write_bytes"
        private const val KEY_ALLOWED_PREFIXES = "allowed_command_prefixes"
    }
}
