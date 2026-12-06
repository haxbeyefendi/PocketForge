package com.pocketforge.app.ui.screens.providers

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketforge.app.R
import com.pocketforge.app.ui.components.PocketForgeIconButton
import com.pocketforge.app.ui.components.PocketForgeIconTextButton
import com.pocketforge.app.ui.icons.PocketForgeIcons
import com.pocketforge.core.model.provider.ConnectionTestState
import com.pocketforge.core.model.provider.ProviderDraft
import com.pocketforge.core.model.provider.ProviderPreset
import com.pocketforge.core.model.provider.ProviderProfile
import org.koin.androidx.compose.koinViewModel

@Composable
fun ProviderSetupRoute(
    onBack: () -> Unit,
    viewModel: ProviderSetupViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var apiKeyInput by remember { mutableStateOf("") }
    var isApiKeyRevealed by remember { mutableStateOf(false) }

    val sessionId = state.editor?.sessionId
    val replacingApiKey = state.editor?.replacingApiKey == true
    LaunchedEffect(sessionId, replacingApiKey) {
        apiKeyInput = ""
        isApiKeyRevealed = false
    }

    val leave = {
        if (state.editor != null) {
            viewModel.closeEditor()
        } else {
            onBack()
        }
    }

    BackHandler { leave() }

    ProviderSetupScreen(
        state = state,
        apiKeyInput = apiKeyInput,
        isApiKeyRevealed = isApiKeyRevealed,
        onBack = leave,
        onApiKeyChange = { apiKeyInput = it },
        onApiKeyRevealedChange = { isApiKeyRevealed = it },
        onOpenPreset = viewModel::openPreset,
        onOpenCustom = viewModel::openCustomProvider,
        onOpenProfile = viewModel::openProfile,
        onDraftChange = viewModel::updateDraft,
        onBeginReplaceApiKey = viewModel::beginReplaceApiKey,
        onCancelReplaceApiKey = viewModel::cancelReplaceApiKey,
        onTest = { viewModel.testConnection(apiKeyInput.toCharArray()) },
        onSave = { viewModel.save(apiKeyInput.toCharArray()) },
        onDuplicate = viewModel::duplicate,
        onToggleEnabled = viewModel::setEnabled,
        onDelete = viewModel::delete,
        onDismissMessage = viewModel::dismissMessage,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderSetupScreen(
    state: ProviderSetupUiState,
    apiKeyInput: String,
    isApiKeyRevealed: Boolean,
    onBack: () -> Unit,
    onApiKeyChange: (String) -> Unit,
    onApiKeyRevealedChange: (Boolean) -> Unit,
    onOpenPreset: (ProviderPreset) -> Unit,
    onOpenCustom: () -> Unit,
    onOpenProfile: (ProviderProfile) -> Unit,
    onDraftChange: (ProviderDraft) -> Unit,
    onBeginReplaceApiKey: () -> Unit,
    onCancelReplaceApiKey: () -> Unit,
    onTest: () -> Unit,
    onSave: () -> Unit,
    onDuplicate: (ProviderProfile, String) -> Unit,
    onToggleEnabled: (ProviderProfile, Boolean) -> Unit,
    onDelete: (ProviderProfile) -> Unit,
    onDismissMessage: () -> Unit,
) {
    var showTypePicker by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ProviderProfile?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val message = state.message
    val messageText = if (message != null) stringResource(messageResource(message)) else null

    LaunchedEffect(message) {
        if (messageText != null) {
            snackbarHostState.showSnackbar(messageText)
            onDismissMessage()
        }
    }

    val editor = state.editor
    val title = when {
        editor == null -> stringResource(R.string.provider_setup_title)
        editor.isNew -> stringResource(R.string.provider_add_title)
        else -> stringResource(R.string.provider_edit_title)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    PocketForgeIconButton(
                        icon = PocketForgeIcons.Back,
                        contentDescription = stringResource(R.string.action_back),
                        onClick = onBack,
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (editor != null) {
                ProviderFormActions(
                    connectionTest = state.connectionTest,
                    isSaving = editor.isSaving,
                    onTest = onTest,
                    onSave = onSave,
                )
            }
        },
    ) { innerPadding ->
        when {
            state.isLoading && editor == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
            editor != null -> {
                ProviderEditor(
                    editor = editor,
                    validationErrors = state.validationErrors,
                    apiKeyInput = apiKeyInput,
                    isApiKeyRevealed = isApiKeyRevealed,
                    onDraftChange = onDraftChange,
                    onApiKeyChange = onApiKeyChange,
                    onApiKeyRevealedChange = onApiKeyRevealedChange,
                    onBeginReplaceApiKey = onBeginReplaceApiKey,
                    onCancelReplaceApiKey = onCancelReplaceApiKey,
                    onDelete = { pendingDelete = state.profiles.firstOrNull { it.id == editor.draft.profileId } },
                    modifier = Modifier.padding(innerPadding),
                )
            }
            else -> {
                ProviderList(
                    profiles = state.profiles,
                    onAdd = { showTypePicker = true },
                    onEdit = onOpenProfile,
                    onDuplicate = onDuplicate,
                    onToggleEnabled = onToggleEnabled,
                    onDelete = { pendingDelete = it },
                    modifier = Modifier.padding(innerPadding),
                )
            }
        }
    }

    if (showTypePicker) {
        ProviderTypePickerSheet(
            onDismiss = { showTypePicker = false },
            onPreset = { preset ->
                showTypePicker = false
                onOpenPreset(preset)
            },
            onCustom = {
                showTypePicker = false
                onOpenCustom()
            },
        )
    }

    pendingDelete?.let { profile ->
        ProviderDeleteDialog(
            profile = profile,
            onConfirm = {
                pendingDelete = null
                onDelete(profile)
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun ProviderList(
    profiles: List<ProviderProfile>,
    onAdd: () -> Unit,
    onEdit: (ProviderProfile) -> Unit,
    onDuplicate: (ProviderProfile, String) -> Unit,
    onToggleEnabled: (ProviderProfile, Boolean) -> Unit,
    onDelete: (ProviderProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PocketForgeIconTextButton(
                label = stringResource(R.string.button_add_provider),
                icon = PocketForgeIcons.Add,
                onClick = onAdd,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            ProviderSectionHeader(title = stringResource(R.string.provider_saved_title))
        }
        if (profiles.isEmpty()) {
            item {
                EmptyProvidersCard()
            }
        } else {
            items(items = profiles, key = { it.id }) { profile ->
                val duplicateName = stringResource(
                    R.string.provider_duplicate_name,
                    profile.displayName,
                ).take(80)
                ProviderProfileCard(
                    profile = profile,
                    onEdit = { onEdit(profile) },
                    onDuplicate = { onDuplicate(profile, duplicateName) },
                    onToggleEnabled = { enabled -> onToggleEnabled(profile, enabled) },
                    onDelete = { onDelete(profile) },
                )
            }
        }
        item {
            Text(
                text = stringResource(R.string.provider_storage_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun EmptyProvidersCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = PocketForgeIcons.ProviderSetup,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.provider_empty_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.provider_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProviderTypePickerSheet(
    onDismiss: () -> Unit,
    onPreset: (ProviderPreset) -> Unit,
    onCustom: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.provider_add_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(R.string.provider_add_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            ProviderPreset.entries.forEach { preset ->
                ProviderPresetCard(
                    preset = preset,
                    onClick = { onPreset(preset) },
                )
            }
            ProviderCustomCard(onClick = onCustom)
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ProviderFormActions(
    connectionTest: ConnectionTestState,
    isSaving: Boolean,
    onTest: () -> Unit,
    onSave: () -> Unit,
) {
    val testing = connectionTest == ConnectionTestState.InProgress
    Surface(shadowElevation = 8.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (connectionTest != ConnectionTestState.Idle) {
                ConnectionTestCard(state = connectionTest)
            }
            PocketForgeIconTextButton(
                label = stringResource(
                    if (testing) R.string.button_testing_connection else R.string.button_test_connection,
                ),
                icon = PocketForgeIcons.TestConnection,
                onClick = onTest,
                modifier = Modifier.fillMaxWidth(),
                enabled = !testing && !isSaving,
                outlined = true,
            )
            PocketForgeIconTextButton(
                label = stringResource(
                    if (isSaving) R.string.button_saving_provider else R.string.button_save_provider,
                ),
                icon = PocketForgeIcons.Approve,
                onClick = onSave,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSaving,
            )
        }
    }
}

@StringRes
private fun messageResource(message: ProviderSetupMessage): Int = when (message) {
    ProviderSetupMessage.PROFILE_SAVED -> R.string.provider_message_saved
    ProviderSetupMessage.PROFILE_DELETED -> R.string.provider_message_deleted
    ProviderSetupMessage.PROFILE_DUPLICATED -> R.string.provider_message_duplicated
    ProviderSetupMessage.SAVE_FAILED -> R.string.provider_message_save_failed
    ProviderSetupMessage.DELETE_FAILED -> R.string.provider_message_delete_failed
    ProviderSetupMessage.DUPLICATE_FAILED -> R.string.provider_message_duplicate_failed
    ProviderSetupMessage.TOGGLE_FAILED -> R.string.provider_message_toggle_failed
}
