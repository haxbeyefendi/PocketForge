package com.pocketforge.app.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pocketforge.app.R
import com.pocketforge.app.ui.components.PocketForgeIconTextButton
import com.pocketforge.app.ui.icons.PocketForgeIcons

/**
 * Inline offline state for chat. Local content stays visible; only the
 * internet-dependent actions are affected.
 */
@Composable
fun OfflineBanner(
    onRetry: () -> Unit,
    onOpenNetworkSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = PocketForgeIcons.Offline,
                    contentDescription = stringResource(R.string.action_offline),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                    },
                ) {
                    Text(
                        text = stringResource(R.string.chat_offline_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.chat_offline_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PocketForgeIconTextButton(
                    label = stringResource(R.string.button_retry),
                    icon = PocketForgeIcons.Refresh,
                    onClick = onRetry,
                    modifier = Modifier.weight(1f),
                    outlined = true,
                )
                PocketForgeIconTextButton(
                    label = stringResource(R.string.button_open_network_settings),
                    icon = PocketForgeIcons.Settings,
                    onClick = onOpenNetworkSettings,
                    modifier = Modifier.weight(1f),
                    outlined = true,
                )
            }
        }
    }
}
