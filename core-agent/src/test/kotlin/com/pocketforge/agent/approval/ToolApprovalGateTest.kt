package com.pocketforge.agent.approval

import com.pocketforge.core.model.chat.ToolCall
import com.pocketforge.core.model.chat.ToolCallStatus
import com.pocketforge.core.model.safety.SafetyAction
import com.pocketforge.core.model.tools.ToolApprovalRisk
import com.pocketforge.safety.SecretRedactor
import com.pocketforge.safety.policy.DefaultSafetyPolicies
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ToolApprovalGateTest {

    private val now = Instant.parse("2026-01-01T00:00:00Z")

    private val gate = ToolApprovalGate(
        policy = DefaultSafetyPolicies.medium(),
        redactor = SecretRedactor(),
        now = { now },
    )

    @Test
    fun writeFileRequiresApproval() {
        val evaluation = assertIs<ApprovalEvaluation.Required>(
            gate.evaluate(call("write_file", "path" to "src/Main.kt", "content" to "abc")),
        )
        val request = evaluation.request
        assertEquals("call-1", request.id)
        assertEquals("write_file", request.toolName)
        assertEquals(SafetyAction.WRITE_FILE, request.action)
        assertEquals(ToolApprovalRisk.MEDIUM, request.risk)
        assertEquals("src/Main.kt", request.targetPath)
        assertEquals(3L, request.payloadBytes)
        assertEquals(now, request.createdAt)
        assertNull(request.diff)
    }

    @Test
    fun readOnlyToolDoesNotNeedApproval() {
        assertEquals(ApprovalEvaluation.NotRequired, gate.evaluate(call("read_file", "path" to "a")))
    }

    @Test
    fun destructiveCommandIsDenied() {
        assertIs<ApprovalEvaluation.Denied>(gate.evaluate(call("run_command", "command" to "rm -rf /")))
    }

    @Test
    fun commandIsRedactedInRequest() {
        val evaluation = assertIs<ApprovalEvaluation.Required>(
            gate.evaluate(
                call(
                    "run_command",
                    "command" to "curl -H 'Authorization: Bearer sk-abcdef123456' https://example.com",
                ),
            ),
        )
        val command = assertNotNull(evaluation.request.command)
        assertTrue(command.contains("[REDACTED]"))
        assertTrue(!command.contains("sk-abcdef123456"))
        assertEquals(ToolApprovalRisk.HIGH, evaluation.request.risk)
    }

    @Test
    fun applyPatchParsesDiff() {
        val patch = """
            --- a/src/Main.kt
            +++ b/src/Main.kt
            @@ -1 +1 @@
            -old
            +new
        """.trimIndent()

        val evaluation = assertIs<ApprovalEvaluation.Required>(
            gate.evaluate(call("apply_patch", "path" to "src/Main.kt", "patch" to patch)),
        )
        val diff = assertNotNull(evaluation.request.diff)
        assertEquals(1, diff.files.size)
        assertEquals(1, diff.addedLines)
        assertEquals(1, diff.removedLines)
    }

    @Test
    fun malformedPatchIsDenied() {
        assertIs<ApprovalEvaluation.Denied>(
            gate.evaluate(call("apply_patch", "path" to "src/Main.kt", "patch" to "not a patch")),
        )
    }

    @Test
    fun oversizedWriteIsDenied() {
        val strict = ToolApprovalGate(
            policy = DefaultSafetyPolicies.medium().copy(maxFileWriteBytes = 2),
            redactor = SecretRedactor(),
            now = { now },
        )
        assertIs<ApprovalEvaluation.Denied>(
            strict.evaluate(call("write_file", "path" to "a.txt", "content" to "abc")),
        )
    }

    @Test
    fun policyProviderIsReadOnEveryEvaluation() {
        var policy = DefaultSafetyPolicies.medium()
        val liveGate = ToolApprovalGate(
            policyProvider = { policy },
            redactor = SecretRedactor(),
            now = { now },
        )
        val call = call("write_file", "path" to "a.txt", "content" to "abc")

        assertIs<ApprovalEvaluation.Required>(liveGate.evaluate(call))

        policy = policy.copy(requireApprovalFor = emptySet())
        assertEquals(ApprovalEvaluation.NotRequired, liveGate.evaluate(call))
    }

    @Test
    fun policyCanAllowWritesWithoutApproval() {
        val permissive = ToolApprovalGate(
            policy = DefaultSafetyPolicies.medium().copy(requireApprovalFor = emptySet()),
            redactor = SecretRedactor(),
            now = { now },
        )
        assertEquals(
            ApprovalEvaluation.NotRequired,
            permissive.evaluate(call("write_file", "path" to "a.txt", "content" to "abc")),
        )
    }

    private fun call(name: String, vararg arguments: Pair<String, String>) = ToolCall(
        id = "call-1",
        name = name,
        arguments = mapOf(*arguments),
        status = ToolCallStatus.PENDING,
        result = null,
    )
}
