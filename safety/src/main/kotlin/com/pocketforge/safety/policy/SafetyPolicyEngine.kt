package com.pocketforge.safety.policy

import com.pocketforge.core.model.safety.SafetyAction
import com.pocketforge.core.model.safety.SafetyPolicy

enum class PolicyOutcome {
    ALLOW,
    REQUIRE_APPROVAL,
    DENY,
}

data class SafetyVerdict(val outcome: PolicyOutcome, val reason: String? = null)

class SafetyPolicyEngine {

    fun evaluate(policy: SafetyPolicy, action: SafetyAction, command: String? = null): SafetyVerdict {
        if (action == SafetyAction.RUN_COMMAND && command != null) {
            if (isDestructive(command)) {
                return SafetyVerdict(PolicyOutcome.DENY, "Destructive commands are blocked.")
            }
            if (policy.allowedCommandPrefixes.isNotEmpty() && !matchesAllowlist(policy.allowedCommandPrefixes, command)) {
                return SafetyVerdict(PolicyOutcome.DENY, "Command is not on the allowlist.")
            }
        }
        if (action in policy.requireApprovalFor) {
            return SafetyVerdict(PolicyOutcome.REQUIRE_APPROVAL, "This action requires approval.")
        }
        if (action == SafetyAction.NETWORK_ACCESS && !policy.allowExternalUrls) {
            return SafetyVerdict(PolicyOutcome.REQUIRE_APPROVAL, "External network access requires approval.")
        }
        return SafetyVerdict(PolicyOutcome.ALLOW)
    }

    fun isDestructive(command: String): Boolean =
        removesRecursivelyAndForcefully(command) || DESTRUCTIVE_PATTERNS.any { it.containsMatchIn(command) }

    private fun removesRecursivelyAndForcefully(command: String): Boolean {
        val tokens = command.trim().split(WHITESPACE)
        val rmIndex = tokens.indexOfFirst { it.substringAfterLast('/') == "rm" }
        if (rmIndex < 0) return false
        var recursive = false
        var force = false
        for (index in rmIndex + 1 until tokens.size) {
            val token = tokens[index]
            if (!token.startsWith("-")) break
            when (token) {
                "--recursive" -> recursive = true
                "--force" -> force = true
            }
            if (!token.startsWith("--")) {
                if (token.contains('r') || token.contains('R')) recursive = true
                if (token.contains('f')) force = true
            }
        }
        return recursive && force
    }

    private fun matchesAllowlist(prefixes: Set<String>, command: String): Boolean {
        val normalized = command.trim()
        return prefixes.any { prefix ->
            val value = prefix.trim()
            value.isNotEmpty() && (normalized == value || normalized.startsWith("$value "))
        }
    }

    private companion object {
        val WHITESPACE = Regex("""\s+""")
        val DESTRUCTIVE_PATTERNS = listOf(
            Regex("""(?i)\bgit\s+push\b[^\n]*\s(?:--force|--force-with-lease|-f)\b"""),
            Regex("""(?i)\bgit\s+reset\s+--hard\b"""),
            Regex("""(?i)\bchmod\s+(?:-[^\s]+\s+)*777\b"""),
            Regex("""(?i)\b(?:curl|wget)\b[^\n|]*\|\s*(?:sudo\s+)?(?:ba|da|z|k)?sh\b"""),
        )
    }
}
