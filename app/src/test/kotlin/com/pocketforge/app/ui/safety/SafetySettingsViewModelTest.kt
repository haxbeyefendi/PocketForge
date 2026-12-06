package com.pocketforge.app.ui.safety

import com.pocketforge.core.model.safety.SafetyAction
import com.pocketforge.core.model.safety.SafetyCategory
import com.pocketforge.core.model.safety.SafetyPolicy
import com.pocketforge.core.model.safety.SafetyStrictness
import com.pocketforge.safety.policy.DefaultSafetyPolicies
import com.pocketforge.safety.policy.SafetyPolicyStorage
import com.pocketforge.safety.policy.SafetyPolicyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SafetySettingsViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val storage = FakeStorage()
    private val store = SafetyPolicyStore(storage = storage)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = SafetySettingsViewModel(store)

    @Test
    fun startsFromStorePolicy() {
        val viewModel = viewModel()

        assertEquals(DefaultSafetyPolicies.medium(), viewModel.uiState.value.policy)
        assertEquals("", viewModel.uiState.value.allowlistText)
        assertEquals("8", viewModel.uiState.value.iterationsText)
    }

    @Test
    fun restoredPolicySeedsAllowlistAndIterationsText() {
        val persisted = DefaultSafetyPolicies.medium().copy(
            maxToolIterations = 5,
            allowedCommandPrefixes = setOf("git status", "ls"),
        )
        val restored = SafetySettingsViewModel(SafetyPolicyStore(FakeStorage(persisted)))

        assertEquals("git status\nls", restored.uiState.value.allowlistText)
        assertEquals("5", restored.uiState.value.iterationsText)
        assertFalse(restored.uiState.value.allowlistDirty)
    }

    @Test
    fun strictnessChangeUpdatesAndPersists() {
        val viewModel = viewModel()

        viewModel.setStrictness(SafetyStrictness.HIGH)

        assertEquals(SafetyStrictness.HIGH, viewModel.uiState.value.policy.strictness)
        assertEquals(SafetyStrictness.HIGH, store.policy.value.strictness)
        assertEquals(SafetyStrictness.HIGH, storage.stored?.strictness)
    }

    @Test
    fun categoryToggleAddsAndRemoves() {
        val viewModel = viewModel()

        viewModel.setCategoryBlocked(SafetyCategory.PROMPT_INJECTION, blocked = true)
        assertTrue(SafetyCategory.PROMPT_INJECTION in viewModel.uiState.value.policy.blockedCategories)

        viewModel.setCategoryBlocked(SafetyCategory.PROMPT_INJECTION, blocked = false)
        assertFalse(SafetyCategory.PROMPT_INJECTION in viewModel.uiState.value.policy.blockedCategories)
    }

    @Test
    fun fileApprovalTogglesBothWriteActions() {
        val viewModel = viewModel()

        viewModel.setFileChangesRequireApproval(false)
        val policy = viewModel.uiState.value.policy
        assertFalse(SafetyAction.WRITE_FILE in policy.requireApprovalFor)
        assertFalse(SafetyAction.APPLY_PATCH in policy.requireApprovalFor)
        assertTrue(SafetyAction.RUN_COMMAND in policy.requireApprovalFor)

        viewModel.setFileChangesRequireApproval(true)
        val restored = viewModel.uiState.value.policy
        assertTrue(SafetyAction.WRITE_FILE in restored.requireApprovalFor)
        assertTrue(SafetyAction.APPLY_PATCH in restored.requireApprovalFor)
    }

    @Test
    fun externalUrlToggleInvertsPolicyFlag() {
        val viewModel = viewModel()

        viewModel.setBlockExternalUrls(false)
        assertTrue(viewModel.uiState.value.policy.allowExternalUrls)

        viewModel.setBlockExternalUrls(true)
        assertFalse(viewModel.uiState.value.policy.allowExternalUrls)
    }

    @Test
    fun allowlistAppliesTrimmedNonEmptyPrefixes() {
        val viewModel = viewModel()

        viewModel.onAllowlistChange("  git status \n\nls\n")
        assertTrue(viewModel.uiState.value.allowlistDirty)

        viewModel.applyAllowlist()

        assertEquals(setOf("git status", "ls"), viewModel.uiState.value.policy.allowedCommandPrefixes)
        assertEquals("git status\nls", viewModel.uiState.value.allowlistText)
        assertFalse(viewModel.uiState.value.allowlistDirty)
    }

    @Test
    fun iterationsAreClampedToBounds() {
        val viewModel = viewModel()

        viewModel.setMaxToolIterations(0)
        assertEquals(1, viewModel.uiState.value.policy.maxToolIterations)
        assertEquals("1", viewModel.uiState.value.iterationsText)

        viewModel.setMaxToolIterations(99)
        assertEquals(20, viewModel.uiState.value.policy.maxToolIterations)
        assertEquals("20", viewModel.uiState.value.iterationsText)
    }

    @Test
    fun iterationFieldAcceptsPartialInputWithoutCommitting() {
        val viewModel = viewModel()

        viewModel.onIterationsChange("")
        assertEquals("", viewModel.uiState.value.iterationsText)
        assertEquals(8, viewModel.uiState.value.policy.maxToolIterations)

        viewModel.onIterationsChange("1")
        assertEquals(1, viewModel.uiState.value.policy.maxToolIterations)

        viewModel.onIterationsChange("")
        viewModel.onIterationsChange("12")
        assertEquals(12, viewModel.uiState.value.policy.maxToolIterations)
    }

    @Test
    fun iterationFieldIgnoresNonDigits() {
        val viewModel = viewModel()

        viewModel.onIterationsChange("7a")
        assertEquals("8", viewModel.uiState.value.iterationsText)

        viewModel.onIterationsChange("1234")
        assertEquals("8", viewModel.uiState.value.iterationsText)
    }

    @Test
    fun commitIterationsClampsTypedValue() {
        val viewModel = viewModel()

        viewModel.onIterationsChange("99")
        assertEquals(8, viewModel.uiState.value.policy.maxToolIterations)

        viewModel.commitIterations()
        assertEquals(20, viewModel.uiState.value.policy.maxToolIterations)
        assertEquals("20", viewModel.uiState.value.iterationsText)
    }

    @Test
    fun commitIterationsRestoresValueWhenFieldIsEmpty() {
        val viewModel = viewModel()

        viewModel.onIterationsChange("")
        viewModel.commitIterations()

        assertEquals(8, viewModel.uiState.value.policy.maxToolIterations)
        assertEquals("8", viewModel.uiState.value.iterationsText)
    }

    private class FakeStorage(var stored: SafetyPolicy? = null) : SafetyPolicyStorage {
        override fun load(): SafetyPolicy? = stored

        override fun save(policy: SafetyPolicy) {
            stored = policy
        }
    }
}
