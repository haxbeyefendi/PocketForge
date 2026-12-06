package com.pocketforge.core.model.safety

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
    val allowedCommandPrefixes: Set<String>,
)

enum class SafetyStrictness {
    OFF,
    LOW,
    MEDIUM,
    HIGH,
    MAX,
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
    DANGEROUS_COMMAND,
}

enum class SafetyAction {
    WRITE_FILE,
    APPLY_PATCH,
    RUN_COMMAND,
    NETWORK_ACCESS,
    INSTALL_PACKAGE,
    EXTERNAL_STORAGE_ACCESS,
}
