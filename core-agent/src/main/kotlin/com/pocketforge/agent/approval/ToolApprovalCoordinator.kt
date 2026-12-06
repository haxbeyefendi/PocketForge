package com.pocketforge.agent.approval

import com.pocketforge.core.model.tools.ToolApprovalDecision
import com.pocketforge.core.model.tools.ToolApprovalOutcome
import com.pocketforge.core.model.tools.ToolApprovalRequest
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ToolApprovalCoordinator(private val now: () -> Instant = { Instant.now() }) {

    private val mutablePending = MutableStateFlow<ToolApprovalRequest?>(null)
    val pending: StateFlow<ToolApprovalRequest?> = mutablePending.asStateFlow()

    private var waiter: CompletableDeferred<ToolApprovalDecision>? = null

    suspend fun awaitDecision(request: ToolApprovalRequest): ToolApprovalDecision {
        require(mutablePending.value == null) { "An approval is already pending." }
        val deferred = CompletableDeferred<ToolApprovalDecision>()
        waiter = deferred
        mutablePending.value = request
        return try {
            deferred.await()
        } finally {
            if (mutablePending.value?.id == request.id) mutablePending.value = null
            if (waiter === deferred) waiter = null
        }
    }

    fun approve() {
        decide(ToolApprovalOutcome.APPROVED)
    }

    fun reject() {
        decide(ToolApprovalOutcome.REJECTED)
    }

    private fun decide(outcome: ToolApprovalOutcome) {
        val request = mutablePending.value ?: return
        val deferred = waiter ?: return
        mutablePending.value = null
        waiter = null
        deferred.complete(ToolApprovalDecision(request.id, outcome, now()))
    }
}
