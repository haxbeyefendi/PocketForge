package com.pocketforge.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketforge.app.ui.approval.ToolApprovalRoute
import com.pocketforge.app.ui.approval.ToolApprovalViewModel
import com.pocketforge.app.ui.chat.ChatScreen
import com.pocketforge.app.ui.chat.ChatViewModel
import com.pocketforge.app.ui.components.PocketForgeTopAppBar
import com.pocketforge.app.ui.safety.SafetySettingsRoute
import com.pocketforge.app.ui.screens.providers.ProviderSetupRoute
import com.pocketforge.app.ui.skills.SkillsRoute
import com.pocketforge.app.ui.theme.PocketForgeTheme
import org.koin.androidx.compose.koinViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PocketForgeTheme {
                PocketForgeShell()
            }
        }
    }
}

@Composable
private fun PocketForgeShell(
    chatViewModel: ChatViewModel = koinViewModel(),
    approvalViewModel: ToolApprovalViewModel = koinViewModel(),
) {
    var showProviderSetup by rememberSaveable { mutableStateOf(false) }
    var showSkills by rememberSaveable { mutableStateOf(false) }
    var showSafety by rememberSaveable { mutableStateOf(false) }
    val state by chatViewModel.uiState.collectAsStateWithLifecycle()
    val approvalState by approvalViewModel.uiState.collectAsStateWithLifecycle()

    if (approvalState.request != null) {
        ToolApprovalRoute(
            state = approvalState,
            onReviewDiff = approvalViewModel::reviewDiff,
            onCloseDiff = approvalViewModel::closeDiff,
            onApprove = approvalViewModel::approve,
            onReject = approvalViewModel::reject,
        )
        return
    }

    if (showProviderSetup) {
        ProviderSetupRoute(onBack = { showProviderSetup = false })
        return
    }

    if (showSkills) {
        SkillsRoute(onBack = { showSkills = false })
        return
    }

    if (showSafety) {
        SafetySettingsRoute(onBack = { showSafety = false })
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            PocketForgeTopAppBar(
                title = stringResource(R.string.app_name),
                onNewChat = chatViewModel::startNewChat,
                onOpenSettings = {},
                onOpenProviderSetup = { showProviderSetup = true },
                onOpenSkills = { showSkills = true },
                onOpenSafety = { showSafety = true },
                onOpenAccount = {},
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        ChatScreen(
            state = state,
            onDraftChange = chatViewModel::onDraftChange,
            onSend = chatViewModel::send,
            onStop = chatViewModel::stop,
            onRetry = chatViewModel::retry,
            onRetryConnectivity = chatViewModel::retryConnectivity,
            onOpenEffortSheet = chatViewModel::openEffortSheet,
            onDismissEffortSheet = chatViewModel::dismissEffortSheet,
            onSelectEffort = chatViewModel::setEffort,
            onOpenProviderSetup = { showProviderSetup = true },
            modifier = Modifier.padding(innerPadding),
        )
    }
}
