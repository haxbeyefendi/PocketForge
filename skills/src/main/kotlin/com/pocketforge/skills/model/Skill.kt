package com.pocketforge.skills.model

import java.time.Instant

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
    val checksum: String?,
)

data class SkillFile(
    val path: String,
    val sizeBytes: Long,
)

enum class SkillSource {
    BUILT_IN,
    LOCAL_ARCHIVE,
    LOCAL_FOLDER,
}

enum class SkillTrustLevel {
    UNTRUSTED,
    BUILT_IN,
}

enum class SkillCapability {
    READ_PROJECT_FILES,
    WRITE_PROJECT_FILES,
    RUN_COMMANDS,
    NETWORK_ACCESS,
    INSTALL_PACKAGES,
    ACCESS_EXTERNAL_STORAGE,
    USE_PROVIDER_API,
}

enum class SkillPermission {
    READ_SELECTED_PROJECT,
    WRITE_SELECTED_PROJECT,
    RUN_APPROVED_COMMANDS,
    NETWORK,
    ALL_FILES_ACCESS,
    INSTALL_APK,
}
