package com.pocketforge.app.ui.safety

import com.pocketforge.core.model.safety.SafetyPolicy
import com.pocketforge.safety.policy.DefaultSafetyPolicies

data class SafetySettingsUiState(
    val policy: SafetyPolicy = DefaultSafetyPolicies.medium(),
    val allowlistText: String = "",
    val iterationsText: String = policy.maxToolIterations.toString(),
) {
    val allowlistDirty: Boolean
        get() = parsedAllowlist() != policy.allowedCommandPrefixes

    fun parsedAllowlist(): Set<String> = allowlistText
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()
}
