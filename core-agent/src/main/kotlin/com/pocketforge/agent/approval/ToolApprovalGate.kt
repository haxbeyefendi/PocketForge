package com.pocketforge.agent.approval

import com.pocketforge.core.model.chat.ToolCall
import com.pocketforge.core.model.safety.SafetyAction
import com.pocketforge.core.model.safety.SafetyPolicy
import com.pocketforge.core.model.tools.ToolApprovalRequest
import com.pocketforge.core.model.tools.ToolApprovalRisk
import com.pocketforge.safety.SecretRedactor
import com.pocketforge.safety.policy.PolicyOutcome
import com.pocketforge.safety.policy.SafetyPolicyEngine
import com.pocketforge.tools.diff.DiffParseResult
import com.pocketforge.tools.diff.UnifiedDiffParser
import java.time.Instant

sealed interface ApprovalEvaluation {
    data object NotRequired : ApprovalEvaluation
    data class Required(val request: ToolApprovalRequest) : ApprovalEvaluation
    data class Denied(val reason: String) : ApprovalEvaluation
}

class ToolApprovalGate(
    private val policyProvider: () -> SafetyPolicy,
    private val redactor: SecretRedactor,
    private val engine: SafetyPolicyEngine = SafetyPolicyEngine(),
    private val diffParser: UnifiedDiffParser = UnifiedDiffParser(),
    private val now: () -> Instant = { Instant.now() },
) {

    constructor(
        policy: SafetyPolicy,
        redactor: SecretRedactor,
        engine: SafetyPolicyEngine = SafetyPolicyEngine(),
        diffParser: UnifiedDiffParser = UnifiedDiffParser(),
        now: () -> Instant = { Instant.now() },
    ) : this({ policy }, redactor, engine, diffParser, now)

    fun evaluate(call: ToolCall): ApprovalEvaluation {
        val policy = policyProvider()
        val action = actionFor(call.name) ?: return ApprovalEvaluation.NotRequired
        val command = if (action == SafetyAction.RUN_COMMAND) call.arguments[ARG_COMMAND] else null
        val verdict = engine.evaluate(policy, action, command)
        when (verdict.outcome) {
            PolicyOutcome.DENY -> return ApprovalEvaluation.Denied(
                verdict.reason ?: "Blocked by safety policy.",
            )

            PolicyOutcome.ALLOW -> return ApprovalEvaluation.NotRequired
            PolicyOutcome.REQUIRE_APPROVAL -> Unit
        }

        val content = call.arguments[ARG_CONTENT]
        val payloadBytes = content?.toByteArray(Charsets.UTF_8)?.size?.toLong()
        if (action == SafetyAction.WRITE_FILE && payloadBytes != null && payloadBytes > policy.maxFileWriteBytes) {
            return ApprovalEvaluation.Denied("File exceeds the maximum write size.")
        }

        val diff = if (action == SafetyAction.APPLY_PATCH) {
            when (val parsed = diffParser.parse(call.arguments[ARG_PATCH].orEmpty())) {
                is DiffParseResult.Success -> parsed.diff
                is DiffParseResult.Failure -> return ApprovalEvaluation.Denied("Patch could not be parsed.")
            }
        } else {
            null
        }

        val targetPath = call.arguments[ARG_PATH]?.trim()?.takeIf { it.isNotEmpty() }
        val request = ToolApprovalRequest(
            id = call.id,
            toolName = call.name,
            action = action,
            risk = riskFor(action),
            targetPath = targetPath?.let { redactor.redact(it) },
            command = redactor.redact(command),
            payloadBytes = payloadBytes,
            diff = diff,
            createdAt = now(),
        )
        return ApprovalEvaluation.Required(request)
    }

    private fun actionFor(toolName: String): SafetyAction? = when (toolName) {
        TOOL_WRITE_FILE -> SafetyAction.WRITE_FILE
        TOOL_APPLY_PATCH -> SafetyAction.APPLY_PATCH
        TOOL_RUN_COMMAND -> SafetyAction.RUN_COMMAND
        else -> null
    }

    private fun riskFor(action: SafetyAction): ToolApprovalRisk = when (action) {
        SafetyAction.RUN_COMMAND -> ToolApprovalRisk.HIGH
        SafetyAction.WRITE_FILE, SafetyAction.APPLY_PATCH -> ToolApprovalRisk.MEDIUM
        else -> ToolApprovalRisk.LOW
    }

    private companion object {
        const val TOOL_WRITE_FILE = "write_file"
        const val TOOL_APPLY_PATCH = "apply_patch"
        const val TOOL_RUN_COMMAND = "run_command"
        const val ARG_PATH = "path"
        const val ARG_CONTENT = "content"
        const val ARG_COMMAND = "command"
        const val ARG_PATCH = "patch"
    }
}
