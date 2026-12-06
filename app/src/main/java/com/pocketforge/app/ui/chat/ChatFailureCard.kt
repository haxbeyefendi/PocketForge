package com.pocketforge.app.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.pocketforge.app.R
import com.pocketforge.app.ui.components.PocketForgeIconTextButton
import com.pocketforge.app.ui.icons.PocketForgeIcons

@Composable
fun ChatFailureCard(
    failure: ChatFailure,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    val message = when (failure.kind) {
        ChatFailureKind.NO_PROVIDER -> stringResource(R.string.chat_failure_needs_provider)
        ChatFailureKind.OFFLINE -> stringResource(R.string.chat_offline_title)
        ChatFailureKind.UNSUPPORTED_PROTOCOL ->
            stringResource(R.string.chat_failure_unsupported_protocol)
        ChatFailureKind.PROVIDER, ChatFailureKind.UNEXPECTED ->
            failure.message ?: stringResource(R.string.chat_failure_unexpected)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = PocketForgeIcons.Error,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
            }

            val detail = failure.technicalDetail
            if (detail != null) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(
                        text = stringResource(
                            if (expanded) {
                                R.string.chat_failure_hide_details
                            } else {
                                R.string.chat_failure_show_details
                            },
                        ),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                if (expanded) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                        )
                    }
                }
            }

            if (failure.kind == ChatFailureKind.PROVIDER ||
                failure.kind == ChatFailureKind.UNEXPECTED
            ) {
                Spacer(modifier = Modifier.height(4.dp))
                PocketForgeIconTextButton(
                    label = stringResource(R.string.button_retry),
                    icon = PocketForgeIcons.Refresh,
                    onClick = onRetry,
                )
            }
        }
    }
}
