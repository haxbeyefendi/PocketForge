package com.pocketforge.core.model.tools

import com.pocketforge.core.model.safety.SafetyAction
import java.time.Instant

enum class ToolApprovalRisk {
    LOW,
    MEDIUM,
    HIGH,
}

enum class ToolApprovalOutcome {
    APPROVED,
    REJECTED,
}

data class ToolApprovalRequest(
    val id: String,
    val toolName: String,
    val action: SafetyAction,
    val risk: ToolApprovalRisk,
    val targetPath: String? = null,
    val command: String? = null,
    val payloadBytes: Long? = null,
    val diff: DiffSet? = null,
    val createdAt: Instant,
)

data class ToolApprovalDecision(
    val requestId: String,
    val outcome: ToolApprovalOutcome,
    val decidedAt: Instant,
)
