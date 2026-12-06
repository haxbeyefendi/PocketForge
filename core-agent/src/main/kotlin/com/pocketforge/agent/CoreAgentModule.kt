package com.pocketforge.agent

import com.pocketforge.agent.approval.ToolApprovalCoordinator
import com.pocketforge.agent.approval.ToolApprovalGate
import com.pocketforge.safety.policy.SafetyPolicyStore
import org.koin.dsl.module

val coreAgentModule = module {
    single { ToolApprovalCoordinator() }
    single {
        val store = get<SafetyPolicyStore>()
        ToolApprovalGate(policyProvider = { store.policy.value }, redactor = get())
    }
}
