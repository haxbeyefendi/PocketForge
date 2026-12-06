package com.pocketforge.app.ui.screens.providers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pocketforge.app.R
import com.pocketforge.app.ui.components.PocketForgeIconTextButton
import com.pocketforge.app.ui.icons.PocketForgeIcons
import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.BaseUrlNormalizer
import com.pocketforge.core.model.provider.BaseUrlResult
import com.pocketforge.core.model.provider.ProviderDraft
import com.pocketforge.core.model.provider.ProviderEndpoints
import com.pocketforge.core.model.provider.ProviderField
import com.pocketforge.core.model.provider.ProviderProtocol
import com.pocketforge.core.model.provider.ProviderValidationError

@Composable
fun ProviderEditor(
    editor: ProviderEditorState,
    validationErrors: Map<ProviderField, ProviderValidationError>,
    apiKeyInput: String,
    isApiKeyRevealed: Boolean,
    onDraftChange: (ProviderDraft) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onApiKeyRevealedChange: (Boolean) -> Unit,
    onBeginReplaceApiKey: () -> Unit,
    onCancelReplaceApiKey: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val draft = editor.draft
    val enabled = !editor.isSaving
    val showKeyField = editor.replacingApiKey || !draft.hasStoredApiKey

    val normalized = (BaseUrlNormalizer.normalize(draft.baseUrl) as? BaseUrlResult.Valid)?.url
    val endpoint = normalized?.let { ProviderEndpoints.testEndpoint(draft.protocol, it) }
    val baseUrlHelp = if (endpoint != null) {
        stringResource(R.string.provider_test_endpoint, endpoint)
    } else {
        stringResource(R.string.provider_base_url_help)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProviderSectionHeader(title = stringResource(R.string.provider_section_provider))

        ProviderTextField(
            value = draft.displayName,
            onValueChange = { onDraftChange(draft.copy(displayName = it)) },
            label = stringResource(R.string.provider_display_name_label),
            enabled = enabled,
            errorText = providerFieldError(ProviderField.DISPLAY_NAME, validationErrors),
        )

        ProviderDropdownField(
            label = stringResource(R.string.provider_protocol_label),
            selected = draft.protocol,
            options = ProviderProtocol.entries,
            optionLabel = { protocolLabel(it) },
            onSelected = { onDraftChange(draft.copy(protocol = it)) },
            enabled = enabled,
        )

        ProviderTextField(
            value = draft.baseUrl,
            onValueChange = { onDraftChange(draft.copy(baseUrl = it)) },
            label = stringResource(R.string.provider_base_url_label),
            enabled = enabled,
            errorText = providerFieldError(ProviderField.BASE_URL, validationErrors),
            supportingText = baseUrlHelp,
            keyboardType = KeyboardType.Uri,
        )

        ProviderTextField(
            value = draft.modelId,
            onValueChange = { onDraftChange(draft.copy(modelId = it)) },
            label = stringResource(R.string.provider_model_id_label),
            enabled = enabled,
            errorText = providerFieldError(ProviderField.MODEL_ID, validationErrors),
            supportingText = stringResource(R.string.provider_model_id_help),
        )

        ProviderSectionHeader(title = stringResource(R.string.provider_section_authentication))

        if (showKeyField) {
            val keyLabel = when {
                editor.replacingApiKey -> stringResource(R.string.provider_new_api_key_label)
                draft.requiresApiKey -> stringResource(R.string.provider_api_key_label)
                else -> stringResource(R.string.provider_api_key_optional_label)
            }
            ApiKeyInput(
                value = apiKeyInput,
                onValueChange = onApiKeyChange,
                revealed = isApiKeyRevealed,
                onRevealedChange = onApiKeyRevealedChange,
                label = keyLabel,
                errorText = providerFieldError(ProviderField.API_KEY, validationErrors),
                supportingText = stringResource(R.string.provider_api_key_storage_help),
                enabled = enabled,
            )
            if (editor.replacingApiKey && draft.hasStoredApiKey) {
                TextButton(
                    onClick = onCancelReplaceApiKey,
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 48.dp),
                    enabled = enabled,
                ) {
                    Text(stringResource(R.string.button_use_saved_key))
                }
            }
        } else {
            SavedApiKeyRow(
                hint = draft.existingApiKeyHint,
                onReplace = onBeginReplaceApiKey,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        ProviderDropdownField(
            label = stringResource(R.string.provider_auth_style_label),
            selected = draft.authHeaderStyle,
            options = AuthHeaderStyle.entries,
            optionLabel = { authHeaderStyleLabel(it) },
            onSelected = { onDraftChange(draft.copy(authHeaderStyle = it)) },
            enabled = enabled,
        )

        if (draft.authHeaderStyle == AuthHeaderStyle.CUSTOM) {
            ProviderTextField(
                value = draft.authHeaderName,
                onValueChange = { onDraftChange(draft.copy(authHeaderName = it)) },
                label = stringResource(R.string.provider_auth_header_name_label),
                enabled = enabled,
                errorText = providerFieldError(ProviderField.AUTH_HEADER_NAME, validationErrors),
                supportingText = stringResource(R.string.provider_auth_header_name_help),
            )
        }

        ProviderTextField(
            value = draft.customHeadersText,
            onValueChange = { onDraftChange(draft.copy(customHeadersText = it)) },
            label = stringResource(R.string.provider_custom_headers_label),
            enabled = enabled,
            errorText = providerFieldError(ProviderField.CUSTOM_HEADERS, validationErrors),
            supportingText = stringResource(R.string.provider_custom_headers_help),
            singleLine = false,
            minLines = 3,
            maxLines = 6,
        )

        ProviderSectionHeader(title = stringResource(R.string.provider_section_advanced))

        ProviderTextField(
            value = draft.timeoutSeconds,
            onValueChange = { onDraftChange(draft.copy(timeoutSeconds = it)) },
            label = stringResource(R.string.provider_timeout_label),
            enabled = enabled,
            errorText = providerFieldError(ProviderField.TIMEOUT, validationErrors),
            supportingText = stringResource(R.string.provider_timeout_help),
            keyboardType = KeyboardType.Number,
        )

        ProviderTextField(
            value = draft.contextWindowTokens,
            onValueChange = { onDraftChange(draft.copy(contextWindowTokens = it)) },
            label = stringResource(R.string.provider_context_window_label),
            enabled = enabled,
            errorText = providerFieldError(ProviderField.CONTEXT_WINDOW, validationErrors),
            supportingText = stringResource(R.string.provider_context_window_help),
            keyboardType = KeyboardType.Number,
        )

        ProviderTextField(
            value = draft.logoUrl,
            onValueChange = { onDraftChange(draft.copy(logoUrl = it)) },
            label = stringResource(R.string.provider_logo_url_label),
            enabled = enabled,
            errorText = providerFieldError(ProviderField.LOGO_URL, validationErrors),
            supportingText = stringResource(R.string.provider_logo_url_help),
            keyboardType = KeyboardType.Uri,
        )

        if (!editor.isNew) {
            Spacer(modifier = Modifier.height(8.dp))
            PocketForgeIconTextButton(
                label = stringResource(R.string.button_delete_provider),
                icon = PocketForgeIcons.Delete,
                onClick = onDelete,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                destructive = true,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
