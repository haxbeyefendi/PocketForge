package com.pocketforge.app.ui.approval

import com.pocketforge.core.model.tools.ToolApprovalRequest

data class ToolApprovalUiState(
    val request: ToolApprovalRequest? = null,
    val isReviewingDiff: Boolean = false,
) {
    val hasDiff: Boolean
        get() = request?.diff != null
}
