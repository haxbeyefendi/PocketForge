package com.pocketforge.safety

/**
 * Removes credentials from text that may be shown in UI, logs, or error reports.
 * This is a last line of defense; callers must still avoid handling plaintext
 * secrets outside the vault.
 */
class SecretRedactor {
    private val jsonFieldPattern = Regex(
        """(?i)("(?:api[_-]?key|authorization|access[_-]?token|refresh[_-]?token|token|cookie)"\s*:\s*")[^"]*(")""",
    )
    private val headerLinePattern = Regex(
        """(?im)^(\s*(?:authorization|proxy-authorization|x-api-key|api-key|cookie|set-cookie|access-token|refresh-token)\s*:\s*).*$""",
    )
    private val inlineSecretPattern = Regex(
        """(?i)\b(authorization|proxy-authorization|x-api-key|api-key|cookie|set-cookie|api[_-]?key|access[_-]?token|refresh[_-]?token)\b\s*[:=]\s*(?:bearer\s+)?[^\s,;"']+""",
    )
    private val bearerPattern = Regex("""(?i)\bbearer\s+[A-Za-z0-9._~+/=-]{8,}""")
    private val providerKeyPattern = Regex("""\b(?:sk|pk|rk)-[A-Za-z0-9][A-Za-z0-9._-]{8,}\b""")
    private val googleKeyPattern = Regex("""\bAIza[0-9A-Za-z_-]{20,}\b""")
    private val urlCredentialsPattern = Regex("""(?i)(https?://)[^/\s:@]+:[^/\s@]+@""")
    private val querySecretPattern = Regex(
        """(?i)([?&](?:api[_-]?key|key|token|access[_-]?token)=)[^&\s#]+""",
    )

    fun redact(input: String?): String? {
        if (input == null) return null
        var output = input
        output = jsonFieldPattern.replace(output) { match ->
            "${match.groupValues[1]}[REDACTED]${match.groupValues[2]}"
        }
        output = headerLinePattern.replace(output) { match ->
            "${match.groupValues[1]}[REDACTED]"
        }
        output = inlineSecretPattern.replace(output) { match ->
            "${match.groupValues[1]}: [REDACTED]"
        }
        output = bearerPattern.replace(output, "Bearer [REDACTED]")
        output = providerKeyPattern.replace(output, "[REDACTED]")
        output = googleKeyPattern.replace(output, "[REDACTED]")
        output = urlCredentialsPattern.replace(output) { match ->
            "${match.groupValues[1]}[REDACTED]@"
        }
        output = querySecretPattern.replace(output) { match ->
            "${match.groupValues[1]}[REDACTED]"
        }
        return output
    }
}
