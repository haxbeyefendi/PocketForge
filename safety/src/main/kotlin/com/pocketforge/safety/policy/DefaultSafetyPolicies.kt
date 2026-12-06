package com.pocketforge.safety.policy

import com.pocketforge.core.model.safety.SafetyAction
import com.pocketforge.core.model.safety.SafetyPolicy
import com.pocketforge.core.model.safety.SafetyStrictness

object DefaultSafetyPolicies {

    fun medium(): SafetyPolicy = SafetyPolicy(
        id = "default-medium",
        name = "Default (Medium)",
        strictness = SafetyStrictness.MEDIUM,
        blockedCategories = emptySet(),
        requireApprovalFor = SafetyAction.entries.toSet(),
        redactSecrets = true,
        blockPromptInjectionPatterns = true,
        allowExternalUrls = false,
        maxToolIterations = 8,
        maxFileWriteBytes = 1_048_576L,
        allowedCommandPrefixes = emptySet(),
    )
}
