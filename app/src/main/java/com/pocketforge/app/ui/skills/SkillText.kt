package com.pocketforge.app.ui.skills

import androidx.annotation.StringRes
import com.pocketforge.app.R
import com.pocketforge.skills.install.SkillImportProblem
import com.pocketforge.skills.model.SkillCapability
import com.pocketforge.skills.model.SkillPermission
import com.pocketforge.skills.model.SkillSource
import com.pocketforge.skills.model.SkillTrustLevel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@StringRes
fun SkillCapability.labelRes(): Int = when (this) {
    SkillCapability.READ_PROJECT_FILES -> R.string.skill_capability_read_project
    SkillCapability.WRITE_PROJECT_FILES -> R.string.skill_capability_write_project
    SkillCapability.RUN_COMMANDS -> R.string.skill_capability_run_commands
    SkillCapability.NETWORK_ACCESS -> R.string.skill_capability_network
    SkillCapability.INSTALL_PACKAGES -> R.string.skill_capability_install_packages
    SkillCapability.ACCESS_EXTERNAL_STORAGE -> R.string.skill_capability_external_storage
    SkillCapability.USE_PROVIDER_API -> R.string.skill_capability_provider_api
}

@StringRes
fun SkillPermission.labelRes(): Int = when (this) {
    SkillPermission.READ_SELECTED_PROJECT -> R.string.skill_permission_read_project
    SkillPermission.WRITE_SELECTED_PROJECT -> R.string.skill_permission_write_project
    SkillPermission.RUN_APPROVED_COMMANDS -> R.string.skill_permission_run_commands
    SkillPermission.NETWORK -> R.string.skill_permission_network
    SkillPermission.ALL_FILES_ACCESS -> R.string.skill_permission_all_files
    SkillPermission.INSTALL_APK -> R.string.skill_permission_install_apk
}

@StringRes
fun SkillSource.labelRes(): Int = when (this) {
    SkillSource.BUILT_IN -> R.string.skills_source_builtin
    SkillSource.LOCAL_ARCHIVE -> R.string.skills_source_archive
    SkillSource.LOCAL_FOLDER -> R.string.skills_source_folder
}

@StringRes
fun SkillTrustLevel.labelRes(): Int = when (this) {
    SkillTrustLevel.UNTRUSTED -> R.string.skills_trust_untrusted
    SkillTrustLevel.BUILT_IN -> R.string.skills_trust_builtin
}

@StringRes
fun SkillImportProblem.messageRes(): Int = when (this) {
    SkillImportProblem.EMPTY -> R.string.skills_import_problem_empty
    SkillImportProblem.NO_MANIFEST -> R.string.skills_import_problem_no_manifest
    SkillImportProblem.INVALID_MANIFEST -> R.string.skills_import_problem_invalid_manifest
    SkillImportProblem.UNSAFE_PATH -> R.string.skills_import_problem_unsafe_path
    SkillImportProblem.DUPLICATE_PATH -> R.string.skills_import_problem_duplicate_path
    SkillImportProblem.TOO_MANY_FILES -> R.string.skills_import_problem_too_many_files
    SkillImportProblem.TOO_LARGE -> R.string.skills_import_problem_too_large
    SkillImportProblem.UNKNOWN_CAPABILITY -> R.string.skills_import_problem_unknown_capability
    SkillImportProblem.UNKNOWN_PERMISSION -> R.string.skills_import_problem_unknown_permission
    SkillImportProblem.INVALID_ENTRYPOINT -> R.string.skills_import_problem_invalid_entrypoint
    SkillImportProblem.READ_FAILED -> R.string.skills_import_problem_read_failed
    SkillImportProblem.ALREADY_INSTALLED -> R.string.skills_import_problem_already_installed
}

fun formatSkillBytes(bytes: Long): String = when {
    bytes < 1_024 -> "$bytes B"
    bytes < 1_048_576 -> String.format(Locale.getDefault(), "%.0f KB", bytes / 1_024.0)
    else -> String.format(Locale.getDefault(), "%.1f MB", bytes / 1_048_576.0)
}

fun formatSkillInstalledAt(instant: Instant): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        .withZone(ZoneId.systemDefault())
        .format(instant)
