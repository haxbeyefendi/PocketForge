package com.pocketforge.app.ui.safety

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketforge.core.model.safety.SafetyAction
import com.pocketforge.core.model.safety.SafetyCategory
import com.pocketforge.core.model.safety.SafetyPolicy
import com.pocketforge.core.model.safety.SafetyStrictness
import com.pocketforge.safety.policy.SafetyPolicyLimits
import com.pocketforge.safety.policy.SafetyPolicyStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SafetySettingsViewModel(
    private val store: SafetyPolicyStore,
) : ViewModel() {

    private val initialPolicy = store.policy.value

    private val _uiState = MutableStateFlow(
        SafetySettingsUiState(
            policy = initialPolicy,
            allowlistText = initialPolicy.allowedCommandPrefixes.joinToString("\n"),
            iterationsText = initialPolicy.maxToolIterations.toString(),
        ),
    )
    val uiState: StateFlow<SafetySettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            store.policy.collect { policy ->
                _uiState.update { current -> current.copy(policy = policy) }
            }
        }
    }

    fun setStrictness(strictness: SafetyStrictness) {
        updatePolicy { it.copy(strictness = strictness) }
    }

    fun setCategoryBlocked(category: SafetyCategory, blocked: Boolean) {
        updatePolicy { policy ->
            policy.copy(
                blockedCategories = if (blocked) {
                    policy.blockedCategories + category
                } else {
                    policy.blockedCategories - category
                },
            )
        }
    }

    fun setFileChangesRequireApproval(required: Boolean) {
        updatePolicy { policy ->
            policy.copy(
                requireApprovalFor = policy.requireApprovalFor
                    .withApproval(SafetyAction.WRITE_FILE, required)
                    .withApproval(SafetyAction.APPLY_PATCH, required),
            )
        }
    }

    fun setTerminalCommandsRequireApproval(required: Boolean) {
        updatePolicy { policy ->
            policy.copy(
                requireApprovalFor = policy.requireApprovalFor
                    .withApproval(SafetyAction.RUN_COMMAND, required),
            )
        }
    }

    /** The model stores permission, the UI presents blocking, so the value is inverted. */
    fun setBlockExternalUrls(blocked: Boolean) {
        updatePolicy { it.copy(allowExternalUrls = !blocked) }
    }

    fun setRedactSecrets(enabled: Boolean) {
        updatePolicy { it.copy(redactSecrets = enabled) }
    }

    fun onAllowlistChange(text: String) {
        _uiState.update { it.copy(allowlistText = text) }
    }

    fun applyAllowlist() {
        val prefixes = _uiState.value.parsedAllowlist()
        updatePolicy { it.copy(allowedCommandPrefixes = prefixes) }
        _uiState.update { it.copy(allowlistText = prefixes.joinToString("\n")) }
    }

    /**
     * Keeps the field editable while a number is being typed. Values inside the
     * allowed range are committed immediately; out-of-range or partial input
     * waits for [commitIterations].
     */
    fun onIterationsChange(text: String) {
        if (text.length > ITERATIONS_INPUT_DIGITS || text.any { !it.isDigit() }) return
        _uiState.update { it.copy(iterationsText = text) }
        val value = text.toIntOrNull() ?: return
        if (value in SafetyPolicyLimits.MIN_TOOL_ITERATIONS..SafetyPolicyLimits.MAX_TOOL_ITERATIONS) {
            applyIterations(value)
        }
    }

    /** Clamps whatever is in the field and writes it back to the policy. */
    fun commitIterations() {
        val typed = _uiState.value.iterationsText.toIntOrNull()
            ?: _uiState.value.policy.maxToolIterations
        setMaxToolIterations(typed)
    }

    fun setMaxToolIterations(value: Int) {
        applyIterations(
            value.coerceIn(
                SafetyPolicyLimits.MIN_TOOL_ITERATIONS,
                SafetyPolicyLimits.MAX_TOOL_ITERATIONS,
            ),
        )
    }

    private fun applyIterations(clamped: Int) {
        updatePolicy { it.copy(maxToolIterations = clamped) }
        _uiState.update { it.copy(iterationsText = clamped.toString()) }
    }

    private fun updatePolicy(transform: (SafetyPolicy) -> SafetyPolicy) {
        val updated = transform(_uiState.value.policy)
        _uiState.update { it.copy(policy = updated) }
        store.update(updated)
    }

    private fun Set<SafetyAction>.withApproval(action: SafetyAction, required: Boolean): Set<SafetyAction> =
        if (required) this + action else this - action

    private companion object {
        /** Leaves room for two digits plus a transient leading zero. */
        const val ITERATIONS_INPUT_DIGITS = 3
    }
}
