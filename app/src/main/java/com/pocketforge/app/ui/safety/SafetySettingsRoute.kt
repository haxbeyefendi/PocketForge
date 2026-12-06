package com.pocketforge.app.ui.safety

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

@Composable
fun SafetySettingsRoute(
    onBack: () -> Unit,
    viewModel: SafetySettingsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SafetySettingsScreen(
        state = state,
        onBack = onBack,
        onSelectStrictness = viewModel::setStrictness,
        onToggleCategory = viewModel::setCategoryBlocked,
        onToggleFileApproval = viewModel::setFileChangesRequireApproval,
        onToggleCommandApproval = viewModel::setTerminalCommandsRequireApproval,
        onToggleBlockExternalUrls = viewModel::setBlockExternalUrls,
        onToggleRedactSecrets = viewModel::setRedactSecrets,
        onAllowlistChange = viewModel::onAllowlistChange,
        onApplyAllowlist = viewModel::applyAllowlist,
        onIterationsChange = viewModel::onIterationsChange,
        onCommitIterations = viewModel::commitIterations,
        onSetMaxIterations = viewModel::setMaxToolIterations,
    )
}
