package com.pocketforge.safety.policy

import com.pocketforge.core.model.safety.SafetyPolicy
import com.pocketforge.core.model.safety.SafetyStrictness
import kotlin.test.Test
import kotlin.test.assertEquals

class SafetyPolicyStoreTest {

    @Test
    fun startsWithDefaultsWhenStorageIsEmpty() {
        val store = SafetyPolicyStore(storage = FakeStorage())

        assertEquals(DefaultSafetyPolicies.medium(), store.policy.value)
    }

    @Test
    fun restoresPersistedPolicy() {
        val stored = DefaultSafetyPolicies.medium().copy(
            strictness = SafetyStrictness.HIGH,
            maxToolIterations = 4,
        )
        val store = SafetyPolicyStore(storage = FakeStorage(stored))

        assertEquals(stored, store.policy.value)
    }

    @Test
    fun updateEmitsAndPersists() {
        val storage = FakeStorage()
        val store = SafetyPolicyStore(storage = storage)
        val updated = store.policy.value.copy(allowExternalUrls = true)

        store.update(updated)

        assertEquals(updated, store.policy.value)
        assertEquals(updated, storage.stored)
    }

    private class FakeStorage(var stored: SafetyPolicy? = null) : SafetyPolicyStorage {
        override fun load(): SafetyPolicy? = stored

        override fun save(policy: SafetyPolicy) {
            stored = policy
        }
    }
}
