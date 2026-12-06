package com.pocketforge.safety.policy

import com.pocketforge.core.model.safety.SafetyPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistence boundary for the active safety policy. Implementations must be
 * safe to call synchronously during dependency construction (small payload,
 * no disk-heavy work).
 */
interface SafetyPolicyStorage {
    fun load(): SafetyPolicy?
    fun save(policy: SafetyPolicy)
}

/**
 * Holds the active [SafetyPolicy] for the process. Tool approval reads
 * [policy] so policy edits take effect immediately; when [storage] is present
 * updates are persisted and the initial value is restored on startup.
 */
class SafetyPolicyStore(
    private val storage: SafetyPolicyStorage? = null,
    defaults: SafetyPolicy = DefaultSafetyPolicies.medium(),
) {
    private val _policy = MutableStateFlow(storage?.load() ?: defaults)
    val policy: StateFlow<SafetyPolicy> = _policy.asStateFlow()

    fun update(policy: SafetyPolicy) {
        _policy.value = policy
        storage?.save(policy)
    }
}
