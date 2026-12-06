package com.pocketforge.app.ui.approval

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.pocketforge.app.R
import com.pocketforge.app.ui.components.PocketForgeIconTextButton
import com.pocketforge.app.ui.icons.PocketForgeIcons
import com.pocketforge.core.model.safety.SafetyAction
import com.pocketforge.core.model.tools.ToolApprovalRequest
import com.pocketforge.core.model.tools.ToolApprovalRisk
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolApprovalScreen(
    request: ToolApprovalRequest,
    onReviewDiff: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.approval_title)) })
        },
        bottomBar = { ApprovalActions(onApprove = onApprove, onReject = onReject) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(request.action.labelRes()),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = request.toolName,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RiskBadge(risk = request.risk)
            }

            request.targetPath?.let { path ->
                DetailRow(label = stringResource(R.string.approval_path_label), value = path, monospace = true)
            }

            request.payloadBytes?.let { bytes ->
                DetailRow(label = stringResource(R.string.approval_size_label), value = formatBytes(bytes))
            }

            request.command?.let { command ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.approval_command_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        SelectionContainer {
                            Text(
                                text = command,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }

            if (request.diff != null) {
                PocketForgeIconTextButton(
                    label = stringResource(R.string.approval_review_diff),
                    icon = PocketForgeIcons.Diff,
                    onClick = onReviewDiff,
                    modifier = Modifier.fillMaxWidth(),
                    outlined = true,
                )
            }

            Text(
                text = stringResource(R.string.approval_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun ApprovalActions(
    onApprove: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxWidth(), tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PocketForgeIconTextButton(
                label = stringResource(R.string.button_reject),
                icon = PocketForgeIcons.Reject,
                onClick = onReject,
                modifier = Modifier.weight(1f),
                outlined = true,
            )
            PocketForgeIconTextButton(
                label = stringResource(R.string.button_approve),
                icon = PocketForgeIcons.Approve,
                onClick = onApprove,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, monospace: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SelectionContainer {
            Text(
                text = value,
                style = if (monospace) {
                    MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                } else {
                    MaterialTheme.typography.bodyMedium
                },
            )
        }
    }
}

@Composable
private fun RiskBadge(risk: ToolApprovalRisk, modifier: Modifier = Modifier) {
    val container = when (risk) {
        ToolApprovalRisk.LOW -> MaterialTheme.colorScheme.surfaceContainerHighest
        ToolApprovalRisk.MEDIUM -> MaterialTheme.colorScheme.secondaryContainer
        ToolApprovalRisk.HIGH -> MaterialTheme.colorScheme.errorContainer
    }
    val content = when (risk) {
        ToolApprovalRisk.LOW -> MaterialTheme.colorScheme.onSurface
        ToolApprovalRisk.MEDIUM -> MaterialTheme.colorScheme.onSecondaryContainer
        ToolApprovalRisk.HIGH -> MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(color = container, contentColor = content, shape = RoundedCornerShape(8.dp), modifier = modifier) {
        Text(
            text = stringResource(R.string.approval_risk_label, stringResource(risk.labelRes())),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@StringRes
private fun SafetyAction.labelRes(): Int = when (this) {
    SafetyAction.WRITE_FILE -> R.string.approval_write_file
    SafetyAction.APPLY_PATCH -> R.string.approval_apply_patch
    SafetyAction.RUN_COMMAND -> R.string.approval_run_command
    SafetyAction.NETWORK_ACCESS -> R.string.approval_network_access
    SafetyAction.INSTALL_PACKAGE -> R.string.approval_install_package
    SafetyAction.EXTERNAL_STORAGE_ACCESS -> R.string.approval_external_storage
}

@StringRes
private fun ToolApprovalRisk.labelRes(): Int = when (this) {
    ToolApprovalRisk.LOW -> R.string.approval_risk_low
    ToolApprovalRisk.MEDIUM -> R.string.approval_risk_medium
    ToolApprovalRisk.HIGH -> R.string.approval_risk_high
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1_024 -> "$bytes B"
    bytes < 1_048_576 -> String.format(Locale.getDefault(), "%.0f KB", bytes / 1_024.0)
    else -> String.format(Locale.getDefault(), "%.1f MB", bytes / 1_048_576.0)
}
