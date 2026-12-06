package com.pocketforge.safety

import com.pocketforge.safety.policy.DefaultSafetyPolicies
import com.pocketforge.safety.policy.SafetyPolicyStorage
import com.pocketforge.safety.policy.SafetyPolicyStore
import org.koin.dsl.module

val safetyModule = module {
    single { SecretRedactor() }
    single {
        SafetyPolicyStore(
            storage = get<SafetyPolicyStorage>(),
            defaults = DefaultSafetyPolicies.medium(),
        )
    }
}
