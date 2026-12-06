package com.pocketforge.app.ui.safety

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pocketforge.app.R
import com.pocketforge.app.ui.components.PocketForgeIconButton
import com.pocketforge.app.ui.components.PocketForgeIconTextButton
import com.pocketforge.app.ui.icons.PocketForgeIcons
import com.pocketforge.core.model.safety.SafetyAction
import com.pocketforge.core.model.safety.SafetyCategory
import com.pocketforge.core.model.safety.SafetyStrictness
import com.pocketforge.safety.policy.SafetyPolicyLimits

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetySettingsScreen(
    state: SafetySettingsUiState,
    onBack: () -> Unit,
    onSelectStrictness: (SafetyStrictness) -> Unit,
    onToggleCategory: (SafetyCategory, Boolean) -> Unit,
    onToggleFileApproval: (Boolean) -> Unit,
    onToggleCommandApproval: (Boolean) -> Unit,
    onToggleBlockExternalUrls: (Boolean) -> Unit,
    onToggleRedactSecrets: (Boolean) -> Unit,
    onAllowlistChange: (String) -> Unit,
    onApplyAllowlist: () -> Unit,
    onIterationsChange: (String) -> Unit,
    onCommitIterations: () -> Unit,
    onSetMaxIterations: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val policy = state.policy
    val focusManager = LocalFocusManager.current

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.safety_settings_title)) },
                navigationIcon = {
                    PocketForgeIconButton(
                        icon = PocketForgeIcons.Back,
                        contentDescription = stringResource(R.string.action_back),
                        onClick = onBack,
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            SafetySection(title = stringResource(R.string.safety_strictness_title)) {
                StrictnessSelector(
                    selected = policy.strictness,
                    onSelect = onSelectStrictness,
                )
            }

            SafetySection(title = stringResource(R.string.safety_categories_title)) {
                Text(
                    text = stringResource(R.string.safety_categories_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SafetyCategory.entries.forEach { category ->
                    ToggleRow(
                        label = stringResource(category.labelRes()),
                        checked = category in policy.blockedCategories,
                        onCheckedChange = { blocked -> onToggleCategory(category, blocked) },
                    )
                }
            }

            SafetySection(title = stringResource(R.string.safety_approvals_title)) {
                ToggleRow(
                    label = stringResource(R.string.safety_file_approval),
                    checked = SafetyAction.WRITE_FILE in policy.requireApprovalFor &&
                        SafetyAction.APPLY_PATCH in policy.requireApprovalFor,
                    onCheckedChange = onToggleFileApproval,
                )
                ToggleRow(
                    label = stringResource(R.string.safety_command_approval),
                    checked = SafetyAction.RUN_COMMAND in policy.requireApprovalFor,
                    onCheckedChange = onToggleCommandApproval,
                )
            }

            SafetySection(title = stringResource(R.string.safety_protections_title)) {
                ToggleRow(
                    label = stringResource(R.string.safety_block_external_urls),
                    checked = !policy.allowExternalUrls,
                    onCheckedChange = onToggleBlockExternalUrls,
                )
                ToggleRow(
                    label = stringResource(R.string.safety_redact_secrets),
                    checked = policy.redactSecrets,
                    onCheckedChange = onToggleRedactSecrets,
                )
            }

            SafetySection(title = stringResource(R.string.safety_allowlist_title)) {
                Text(
                    text = stringResource(R.string.safety_allowlist_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = state.allowlistText,
                    onValueChange = onAllowlistChange,
                    label = { Text(stringResource(R.string.safety_allowlist_label)) },
                    placeholder = { Text(stringResource(R.string.safety_allowlist_placeholder)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
                PocketForgeIconTextButton(
                    label = stringResource(R.string.safety_allowlist_apply),
                    icon = PocketForgeIcons.Approve,
                    onClick = onApplyAllowlist,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.allowlistDirty,
                    outlined = true,
                )
            }

            SafetySection(title = stringResource(R.string.safety_iterations_title)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PocketForgeIconButton(
                        icon = PocketForgeIcons.Remove,
                        contentDescription = stringResource(R.string.safety_iterations_decrease),
                        onClick = { onSetMaxIterations(policy.maxToolIterations - 1) },
                        enabled = policy.maxToolIterations > SafetyPolicyLimits.MIN_TOOL_ITERATIONS,
                    )
                    var iterationsFocused by remember { mutableStateOf(false) }
                    OutlinedTextField(
                        value = state.iterationsText,
                        onValueChange = onIterationsChange,
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { focusState ->
                                // onFocusChanged fires once on attach; only a real
                                // focus loss should commit the typed value.
                                if (iterationsFocused && !focusState.isFocused) {
                                    onCommitIterations()
                                }
                                iterationsFocused = focusState.isFocused
                            },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() },
                        ),
                        label = { Text(stringResource(R.string.safety_iterations_label)) },
                    )
                    PocketForgeIconButton(
                        icon = PocketForgeIcons.Add,
                        contentDescription = stringResource(R.string.safety_iterations_increase),
                        onClick = { onSetMaxIterations(policy.maxToolIterations + 1) },
                        enabled = policy.maxToolIterations < SafetyPolicyLimits.MAX_TOOL_ITERATIONS,
                    )
                }
                Text(
                    text = stringResource(
                        R.string.safety_iterations_range,
                        SafetyPolicyLimits.MIN_TOOL_ITERATIONS,
                        SafetyPolicyLimits.MAX_TOOL_ITERATIONS,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Text(
                    text = stringResource(R.string.safety_notice),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

@Composable
private fun StrictnessSelector(
    selected: SafetyStrictness,
    onSelect: (SafetyStrictness) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SafetyStrictness.entries.forEach { strictness ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(
                        selected = strictness == selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(strictness) },
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = strictness == selected,
                    onClick = null,
                )
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Text(
                        text = stringResource(strictness.labelRes()),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(strictness.descriptionRes()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun SafetySection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
        )
        content()
    }
}
