package com.pocketforge.app.ui.chat

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pocketforge.app.R
import com.pocketforge.app.ui.components.ChatInputBar
import com.pocketforge.app.ui.components.PocketForgeIconTextButton
import com.pocketforge.app.ui.icons.PocketForgeIcons
import com.pocketforge.core.model.chat.ReasoningEffort

private const val FAILURE_ITEM_KEY = "chat-failure"

/**
 * Chat surface: offline banner, message list with streaming markdown, failure
 * card, effort selector, and composer. Internet-dependent actions are disabled
 * offline; local history stays visible.
 */
@Composable
fun ChatScreen(
    state: ChatUiState,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onRetryConnectivity: () -> Unit,
    onOpenEffortSheet: () -> Unit,
    onDismissEffortSheet: () -> Unit,
    onSelectEffort: (ReasoningEffort) -> Unit,
    onOpenProviderSetup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val failure = state.failure
    val totalItems = state.messages.size + if (failure != null) 1 else 0
    val nearBottom by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index
                ?: return@derivedStateOf true
            lastVisible >= info.totalItemsCount - 2
        }
    }

    LaunchedEffect(totalItems) {
        if (totalItems > 0 && nearBottom) listState.animateScrollToItem(totalItems - 1)
    }
    LaunchedEffect(state.messages.lastOrNull()?.content?.length) {
        if (totalItems > 0 && nearBottom) listState.scrollToItem(totalItems - 1)
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (state.isOffline) {
            OfflineBanner(
                onRetry = onRetryConnectivity,
                onOpenNetworkSettings = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                    }
                },
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when {
                state.isLoadingProviders -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                )

                state.messages.isEmpty() && failure == null -> ChatEmptyState(
                    hasProvider = state.hasProvider,
                    onOpenProviderSetup = onOpenProviderSetup,
                    modifier = Modifier.align(Alignment.Center),
                )

                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items = state.messages, key = { message -> message.id }) { message ->
                        MessageBubble(message = message)
                    }
                    if (failure != null) {
                        item(key = FAILURE_ITEM_KEY) {
                            ChatFailureCard(failure = failure, onRetry = onRetry)
                        }
                    }
                }
            }
        }

        if (state.isEffortSheetVisible) {
            EffortSheet(
                selected = state.effort,
                onSelect = onSelectEffort,
                onDismiss = onDismissEffortSheet,
            )
        }

        EffortBar(effort = state.effort, onClick = onOpenEffortSheet)
        ChatInputBar(
            value = state.draft,
            onValueChange = onDraftChange,
            isStreaming = state.isStreaming,
            isOffline = state.isOffline,
            isQuotaExhausted = false,
            onSend = onSend,
            onStop = onStop,
            onAttachFile = {},
            onOpenCommandPalette = {},
            onOpenModelPicker = {},
            selectedModelName = state.activeModelId,
            isSendAvailable = state.hasProvider,
        )
    }
}

@Composable
private fun ChatEmptyState(
    hasProvider: Boolean,
    onOpenProviderSetup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = if (hasProvider) {
                PocketForgeIcons.Send
            } else {
                PocketForgeIcons.ProviderSetup
            },
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(
                if (hasProvider) R.string.chat_empty_title else R.string.chat_no_provider_title,
            ),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (hasProvider) R.string.chat_empty_body else R.string.chat_no_provider_body,
            ),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!hasProvider) {
            Spacer(modifier = Modifier.height(16.dp))
            PocketForgeIconTextButton(
                label = stringResource(R.string.action_provider_setup),
                icon = PocketForgeIcons.ProviderSetup,
                onClick = onOpenProviderSetup,
            )
        }
    }
}
