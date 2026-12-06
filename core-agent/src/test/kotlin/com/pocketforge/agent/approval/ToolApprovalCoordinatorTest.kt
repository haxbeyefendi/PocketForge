package com.pocketforge.agent.approval

import com.pocketforge.core.model.safety.SafetyAction
import com.pocketforge.core.model.tools.ToolApprovalDecision
import com.pocketforge.core.model.tools.ToolApprovalOutcome
import com.pocketforge.core.model.tools.ToolApprovalRequest
import com.pocketforge.core.model.tools.ToolApprovalRisk
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

class ToolApprovalCoordinatorTest {

    @Test
    fun approveCompletesPendingDecision() = runTest {
        val coordinator = ToolApprovalCoordinator(now = { Instant.ofEpochMilli(42) })
        var decision: ToolApprovalDecision? = null
        val job = launch { decision = coordinator.awaitDecision(request()) }
        advanceUntilIdle()

        assertEquals("call-1", coordinator.pending.value?.id)
        coordinator.approve()
        advanceUntilIdle()

        assertEquals(ToolApprovalOutcome.APPROVED, decision?.outcome)
        assertEquals(42L, decision?.decidedAt?.toEpochMilli())
        assertNull(coordinator.pending.value)
        job.join()
    }

    @Test
    fun rejectCompletesPendingDecision() = runTest {
        val coordinator = ToolApprovalCoordinator(now = { Instant.ofEpochMilli(7) })
        var decision: ToolApprovalDecision? = null
        val job = launch { decision = coordinator.awaitDecision(request()) }
        advanceUntilIdle()

        coordinator.reject()
        advanceUntilIdle()

        assertEquals(ToolApprovalOutcome.REJECTED, decision?.outcome)
        assertEquals(7L, decision?.decidedAt?.toEpochMilli())
        assertNull(coordinator.pending.value)
        job.join()
    }

    @Test
    fun cancellationClearsPending() = runTest {
        val coordinator = ToolApprovalCoordinator()
        val job = launch { coordinator.awaitDecision(request()) }
        advanceUntilIdle()
        assertEquals("call-1", coordinator.pending.value?.id)

        job.cancel()
        advanceUntilIdle()

        assertNull(coordinator.pending.value)
    }

    private fun request() = ToolApprovalRequest(
        id = "call-1",
        toolName = "write_file",
        action = SafetyAction.WRITE_FILE,
        risk = ToolApprovalRisk.MEDIUM,
        createdAt = Instant.EPOCH,
    )
}
