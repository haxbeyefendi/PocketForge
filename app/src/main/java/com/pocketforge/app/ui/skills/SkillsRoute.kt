package com.pocketforge.app.ui.skills

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

private val ARCHIVE_MIME_TYPES = arrayOf(
    "application/zip",
    "application/octet-stream",
    "application/x-zip-compressed",
)

@Composable
fun SkillsRoute(
    onBack: () -> Unit,
    viewModel: SkillsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val archivePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importArchive(uri)
    }
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) viewModel.importFolder(uri)
    }

    val pendingDraft = state.pendingDraft
    val selectedSkill = state.selectedSkill
    when {
        pendingDraft != null -> SkillReviewScreen(
            draft = pendingDraft,
            isInstalling = state.isInstalling,
            onCancel = viewModel::cancelPendingImport,
            onInstall = viewModel::installPending,
        )

        selectedSkill != null -> SkillDetailScreen(
            skill = selectedSkill,
            onBack = viewModel::clearSelection,
            onToggleEnabled = { enabled ->
                viewModel.requestSetEnabled(selectedSkill.id, enabled)
            },
            onUninstall = { viewModel.requestUninstall(selectedSkill.id) },
        )

        else -> SkillsScreen(
            state = state,
            onBack = onBack,
            onImportArchive = { archivePicker.launch(ARCHIVE_MIME_TYPES) },
            onImportFolder = { folderPicker.launch(null) },
            onSelectSkill = viewModel::selectSkill,
            onToggleSkill = viewModel::requestSetEnabled,
        )
    }

    state.pendingEnableSkill?.let { skill ->
        EnableSkillDialog(
            skill = skill,
            onConfirm = viewModel::confirmEnable,
            onDismiss = viewModel::cancelEnable,
        )
    }

    state.uninstallSkill?.let { skill ->
        UninstallSkillDialog(
            skill = skill,
            onConfirm = viewModel::confirmUninstall,
            onDismiss = viewModel::cancelUninstall,
        )
    }

    if (state.importProblems.isNotEmpty()) {
        ImportProblemsDialog(
            problems = state.importProblems,
            onDismiss = viewModel::dismissImportProblems,
        )
    }

    if (state.installFailed) {
        InstallFailedDialog(onDismiss = viewModel::dismissInstallFailure)
    }

    if (state.actionFailed) {
        SkillActionFailedDialog(onDismiss = viewModel::dismissActionFailure)
    }
}
