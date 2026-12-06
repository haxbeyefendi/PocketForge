package com.pocketforge.app.ui.screens.providers

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pocketforge.app.R
import com.pocketforge.app.ui.icons.PocketForgeIcons
import com.pocketforge.core.model.provider.ConnectionTestState

@Composable
fun ConnectionTestCard(
    state: ConnectionTestState,
    modifier: Modifier = Modifier,
) {
    if (state == ConnectionTestState.Idle) return

    val isSuccess = state is ConnectionTestState.Success
    val isInProgress = state == ConnectionTestState.InProgress
    val containerColor = when {
        isSuccess -> MaterialTheme.colorScheme.primaryContainer
        isInProgress -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when {
        isSuccess -> MaterialTheme.colorScheme.onPrimaryContainer
        isInProgress -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onErrorContainer
    }

    val title = when (state) {
        ConnectionTestState.Idle -> ""
        ConnectionTestState.InProgress -> stringResource(R.string.connection_testing)
        is ConnectionTestState.Success -> stringResource(R.string.connection_success)
        is ConnectionTestState.InvalidUrl -> stringResource(R.string.connection_invalid_url)
        is ConnectionTestState.AuthenticationFailure ->
            stringResource(R.string.connection_authentication_failed)
        is ConnectionTestState.Timeout -> stringResource(R.string.connection_timeout)
        is ConnectionTestState.NetworkUnavailable -> stringResource(R.string.connection_network_unavailable)
        is ConnectionTestState.ProviderError -> stringResource(R.string.connection_provider_error)
    }

    val subtitle = when (state) {
        ConnectionTestState.Idle -> null
        ConnectionTestState.InProgress -> stringResource(R.string.connection_testing_hint)
        is ConnectionTestState.Success ->
            stringResource(R.string.connection_success_latency, state.latencyMillis)
        is ConnectionTestState.InvalidUrl -> stringResource(R.string.connection_invalid_url_hint)
        is ConnectionTestState.AuthenticationFailure ->
            stringResource(R.string.connection_authentication_failed_hint)
        is ConnectionTestState.Timeout -> stringResource(R.string.connection_timeout_hint)
        is ConnectionTestState.NetworkUnavailable ->
            stringResource(R.string.connection_network_unavailable_hint)
        is ConnectionTestState.ProviderError -> stringResource(R.string.connection_provider_error_hint)
    }

    val statusCode = (state as? ConnectionTestState.ProviderError)?.statusCode
    val detail = when (state) {
        is ConnectionTestState.InvalidUrl -> state.detail
        is ConnectionTestState.AuthenticationFailure -> state.detail
        is ConnectionTestState.Timeout -> state.detail
        is ConnectionTestState.NetworkUnavailable -> state.detail
        is ConnectionTestState.ProviderError -> state.detail
        else -> null
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (isInProgress) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = contentColor,
                )
            } else {
                Icon(
                    imageVector = if (isSuccess) PocketForgeIcons.Success else PocketForgeIcons.Error,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (statusCode != null) {
                    Text(
                        text = stringResource(R.string.connection_http_status, statusCode),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (detail != null) {
                    Text(
                        text = stringResource(R.string.connection_redacted_details),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
