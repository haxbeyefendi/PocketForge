package com.pocketforge.app.ui.approval

import com.pocketforge.agent.approval.ToolApprovalCoordinator
import com.pocketforge.core.model.safety.SafetyAction
import com.pocketforge.core.model.tools.DiffHunk
import com.pocketforge.core.model.tools.DiffLine
import com.pocketforge.core.model.tools.DiffLineKind
import com.pocketforge.core.model.tools.DiffSet
import com.pocketforge.core.model.tools.FileChangeKind
import com.pocketforge.core.model.tools.FileDiff
import com.pocketforge.core.model.tools.ToolApprovalDecision
import com.pocketforge.core.model.tools.ToolApprovalOutcome
import com.pocketforge.core.model.tools.ToolApprovalOutcome.APPROVED
import com.pocketforge.core.model.tools.ToolApprovalRequest
import com.pocketforge.core.model.tools.ToolApprovalRisk
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ToolApprovalViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun surfacesPendingApproval() = runTest(dispatcher) {
        val coordinator = ToolApprovalCoordinator()
        val viewModel = ToolApprovalViewModel(coordinator)
        val request = request()
        val job = launch { coordinator.awaitDecision(request) }
        advanceUntilIdle()

        assertEquals(request.id, viewModel.uiState.value.request?.id)
        assertEquals(request, viewModel.uiState.value.request)

        job.cancel()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.request)
    }

    @Test
    fun approveResolvesDecision() = runTest(dispatcher) {
        val coordinator = ToolApprovalCoordinator(now = { Instant.ofEpochMilli(7) })
        val request = request()
        var decision: ToolApprovalDecision? = null
        val job = launch { decision = coordinator.awaitDecision(request) }
        val viewModel = ToolApprovalViewModel(coordinator)
        advanceUntilIdle()

        viewModel.approve()
        advanceUntilIdle()

        assertEquals(APPROVED, decision?.outcome)
        assertNull(viewModel.uiState.value.request)
        job.cancel()
    }

    @Test
    fun rejectResolvesDecision() = runTest(dispatcher) {
        val coordinator = ToolApprovalCoordinator()
        val request = request()
        var decision: ToolApprovalDecision? = null
        val job = launch { decision = coordinator.awaitDecision(request) }
        val viewModel = ToolApprovalViewModel(coordinator)
        advanceUntilIdle()

        viewModel.reject()
        advanceUntilIdle()

        assertEquals(ToolApprovalOutcome.REJECTED, decision?.outcome)
        assertNull(viewModel.uiState.value.request)
        job.cancel()
    }

    @Test
    fun diffReviewOpensOnlyWhenDiffExists() = runTest(dispatcher) {
        val coordinator = ToolApprovalCoordinator()
        val request = request(diff = diff())
        val job = launch { coordinator.awaitDecision(request) }
        val viewModel = ToolApprovalViewModel(coordinator)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hasDiff)
        assertFalse(viewModel.uiState.value.isReviewingDiff)

        viewModel.reviewDiff()
        assertTrue(viewModel.uiState.value.isReviewingDiff)

        viewModel.closeDiff()
        assertFalse(viewModel.uiState.value.isReviewingDiff)

        job.cancel()
        advanceUntilIdle()
    }

    @Test
    fun diffReviewIgnoredWithoutDiff() = runTest(dispatcher) {
        val coordinator = ToolApprovalCoordinator()
        val job = launch { coordinator.awaitDecision(request()) }
        val viewModel = ToolApprovalViewModel(coordinator)
        advanceUntilIdle()

        viewModel.reviewDiff()
        assertFalse(viewModel.uiState.value.isReviewingDiff)

        job.cancel()
        advanceUntilIdle()
    }

    private fun request(diff: DiffSet? = null) = ToolApprovalRequest(
        id = "call-1",
        toolName = "write_file",
        action = SafetyAction.WRITE_FILE,
        risk = ToolApprovalRisk.MEDIUM,
        targetPath = "a.txt",
        diff = diff,
        createdAt = Instant.EPOCH,
    )

    private fun diff() = DiffSet(
        listOf(
            FileDiff(
                path = "a.txt",
                changeKind = FileChangeKind.MODIFIED,
                hunks = listOf(
                    DiffHunk(
                        oldStart = 1,
                        oldCount = 1,
                        newStart = 1,
                        newCount = 1,
                        lines = listOf(DiffLine(DiffLineKind.ADDED, "hello", null, 1)),
                    ),
                ),
            ),
        ),
    )
}
