package com.pocketforge.app.ui.screens.providers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pocketforge.app.R
import com.pocketforge.app.ui.components.PocketForgeIconButton
import com.pocketforge.app.ui.components.PocketForgeIconTextButton
import com.pocketforge.app.ui.icons.PocketForgeIcons
import com.pocketforge.core.model.provider.ApiKeyMasker
import com.pocketforge.core.model.provider.AuthHeaderStyle
import com.pocketforge.core.model.provider.ProviderField
import com.pocketforge.core.model.provider.ProviderPreset
import com.pocketforge.core.model.provider.ProviderProfile
import com.pocketforge.core.model.provider.ProviderProtocol
import com.pocketforge.core.model.provider.ProviderValidationError

@Composable
fun ProviderSectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = 4.dp),
    )
}

@Composable
fun protocolLabel(protocol: ProviderProtocol): String = when (protocol) {
    ProviderProtocol.OPENAI_COMPATIBLE -> stringResource(R.string.provider_protocol_openai_compatible)
    ProviderProtocol.ANTHROPIC_MESSAGES -> stringResource(R.string.provider_protocol_anthropic_messages)
    ProviderProtocol.CUSTOM_HTTP -> stringResource(R.string.provider_protocol_custom_http)
}

@Composable
fun authHeaderStyleLabel(style: AuthHeaderStyle): String = when (style) {
    AuthHeaderStyle.BEARER -> stringResource(R.string.provider_auth_bearer)
    AuthHeaderStyle.X_API_KEY -> stringResource(R.string.provider_auth_x_api_key)
    AuthHeaderStyle.CUSTOM -> stringResource(R.string.provider_auth_custom)
}

@Composable
fun ProviderAvatar(name: String, modifier: Modifier = Modifier) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun ProviderAddAvatar(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = PocketForgeIcons.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
fun ProviderProfileCard(
    profile: ProviderProfile,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val keyHint = profile.apiKeyHint
    val keyText = when {
        profile.apiKeyRef == null -> stringResource(R.string.provider_key_missing)
        keyHint != null -> stringResource(R.string.provider_key_masked, keyHint)
        else -> stringResource(R.string.provider_key_saved)
    }
    val statusText = stringResource(
        if (profile.isEnabled) R.string.provider_enabled else R.string.provider_disabled,
    )
    val moreDescription = stringResource(R.string.action_provider_more, profile.displayName)
    val toggleDescription = stringResource(R.string.action_provider_toggle, profile.displayName)

    Card(
        onClick = onEdit,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProviderAvatar(name = profile.displayName)
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = profile.baseUrl,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.provider_card_key_status,
                        keyText,
                        statusText,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(
                checked = profile.isEnabled,
                onCheckedChange = onToggleEnabled,
                modifier = Modifier.semantics { contentDescription = toggleDescription },
            )
            Box {
                PocketForgeIconButton(
                    icon = PocketForgeIcons.MoreOptions,
                    contentDescription = moreDescription,
                    onClick = { menuOpen = true },
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.button_edit_provider)) },
                        leadingIcon = {
                            Icon(imageVector = PocketForgeIcons.Edit, contentDescription = null)
                        },
                        onClick = {
                            menuOpen = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.button_duplicate_provider)) },
                        leadingIcon = {
                            Icon(imageVector = PocketForgeIcons.Copy, contentDescription = null)
                        },
                        onClick = {
                            menuOpen = false
                            onDuplicate()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (profile.isEnabled) {
                                        R.string.button_disable_provider
                                    } else {
                                        R.string.button_enable_provider
                                    },
                                ),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onToggleEnabled(!profile.isEnabled)
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.button_delete_provider),
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = PocketForgeIcons.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun ProviderPresetCard(
    preset: ProviderPreset,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val subtitle = stringResource(
        R.string.provider_preset_subtitle,
        protocolLabel(preset.protocol),
        preset.baseUrl,
    )
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProviderAvatar(name = preset.brandName)
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = preset.brandName,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = PocketForgeIcons.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun ProviderCustomCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProviderAddAvatar()
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.provider_custom_name),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.provider_custom_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = PocketForgeIcons.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun SavedApiKeyRow(
    hint: String?,
    onReplace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = PocketForgeIcons.ProviderSetup,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.provider_saved_key_title),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = ApiKeyMasker.masked(hint),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            PocketForgeIconTextButton(
                label = stringResource(R.string.button_replace_api_key),
                icon = PocketForgeIcons.ProviderSetup,
                onClick = onReplace,
                modifier = Modifier.fillMaxWidth(),
                outlined = true,
            )
        }
    }
}

@Composable
fun ProviderDeleteDialog(
    profile: ProviderProfile,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = PocketForgeIcons.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = { Text(stringResource(R.string.provider_delete_title, profile.displayName)) },
        text = { Text(stringResource(R.string.provider_delete_body)) },
        confirmButton = {
            PocketForgeIconTextButton(
                label = stringResource(R.string.button_delete_provider),
                icon = PocketForgeIcons.Delete,
                onClick = onConfirm,
                destructive = true,
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.button_cancel))
            }
        },
    )
}

@Composable
fun providerFieldError(
    field: ProviderField,
    errors: Map<ProviderField, ProviderValidationError>,
): String? {
    val error = errors[field] ?: return null
    return providerErrorText(field, error)
}

@Composable
fun providerErrorText(field: ProviderField, error: ProviderValidationError): String = when (error) {
    ProviderValidationError.REQUIRED -> stringResource(R.string.provider_error_required)
    ProviderValidationError.TOO_LONG -> stringResource(R.string.provider_error_too_long)
    ProviderValidationError.INVALID_URL -> stringResource(R.string.provider_error_invalid_url)
    ProviderValidationError.INSECURE_URL -> stringResource(R.string.provider_error_insecure_url)
    ProviderValidationError.INVALID_NUMBER -> stringResource(R.string.provider_error_number)
    ProviderValidationError.OUT_OF_RANGE -> when (field) {
        ProviderField.TIMEOUT -> stringResource(R.string.provider_error_timeout_range)
        ProviderField.CONTEXT_WINDOW -> stringResource(R.string.provider_error_context_range)
        else -> stringResource(R.string.provider_error_out_of_range)
    }
    ProviderValidationError.INVALID_HEADER -> when (field) {
        ProviderField.AUTH_HEADER_NAME -> stringResource(R.string.provider_error_auth_header)
        else -> stringResource(R.string.provider_error_custom_headers)
    }
    ProviderValidationError.INVALID_LOGO_URL -> stringResource(R.string.provider_error_logo_url)
    ProviderValidationError.API_KEY_REQUIRED -> stringResource(R.string.provider_error_api_key)
    ProviderValidationError.AUTH_HEADER_NAME_REQUIRED ->
        stringResource(R.string.provider_error_auth_header_required)
}
