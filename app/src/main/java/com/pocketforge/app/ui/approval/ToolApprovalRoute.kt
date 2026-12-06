package com.pocketforge.app.ui.approval

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ToolApprovalRoute(
    state: ToolApprovalUiState,
    onReviewDiff: () -> Unit,
    onCloseDiff: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val request = state.request ?: return
    val diff = request.diff
    if (state.isReviewingDiff && diff != null) {
        DiffReviewScreen(
            diff = diff,
            onBack = onCloseDiff,
            onApprove = onApprove,
            onReject = onReject,
            modifier = modifier,
        )
    } else {
        ToolApprovalScreen(
            request = request,
            onReviewDiff = onReviewDiff,
            onApprove = onApprove,
            onReject = onReject,
            modifier = modifier,
        )
    }
}
