package com.pocketforge.app.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pocketforge.app.R
import com.pocketforge.app.ui.icons.PocketForgeIcons

@Composable
fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    isStreaming: Boolean,
    isOffline: Boolean,
    isQuotaExhausted: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onAttachFile: () -> Unit,
    onOpenCommandPalette: () -> Unit,
    onOpenModelPicker: () -> Unit,
    modifier: Modifier = Modifier,
    selectedModelName: String? = null,
    isSendAvailable: Boolean = true,
) {
    val canSend = value.isNotBlank() && !isOffline && !isQuotaExhausted && !isStreaming &&
        isSendAvailable
    val chatInputDescription = stringResource(R.string.chat_input_description)
    val modelPickerDescription = selectedModelName?.let { modelName ->
        stringResource(R.string.action_model_picker_selected, modelName)
    } ?: stringResource(R.string.action_model_picker)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            PocketForgeIconButton(
                icon = PocketForgeIcons.AttachFile,
                contentDescription = stringResource(R.string.action_attach_file),
                onClick = onAttachFile,
            )
            PocketForgeIconButton(
                icon = PocketForgeIcons.CommandPalette,
                contentDescription = stringResource(R.string.action_command_palette),
                onClick = onOpenCommandPalette,
            )
            PocketForgeIconButton(
                icon = PocketForgeIcons.ModelPicker,
                contentDescription = modelPickerDescription,
                onClick = onOpenModelPicker,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp)
                    .semantics { contentDescription = chatInputDescription },
                placeholder = { Text(text = stringResource(R.string.chat_input_placeholder)) },
                maxLines = 4,
            )
            PocketForgeIconButton(
                icon = if (isStreaming) PocketForgeIcons.Stop else PocketForgeIcons.Send,
                contentDescription = stringResource(
                    if (isStreaming) R.string.action_stop_generation else R.string.action_send_message,
                ),
                onClick = if (isStreaming) onStop else onSend,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                enabled = isStreaming || canSend,
            )
        }
    }
}
