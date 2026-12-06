package com.pocketforge.app.ui.safety

import androidx.annotation.StringRes
import com.pocketforge.app.R
import com.pocketforge.core.model.safety.SafetyCategory
import com.pocketforge.core.model.safety.SafetyStrictness

@StringRes
internal fun SafetyStrictness.labelRes(): Int = when (this) {
    SafetyStrictness.OFF -> R.string.safety_strictness_off
    SafetyStrictness.LOW -> R.string.safety_strictness_low
    SafetyStrictness.MEDIUM -> R.string.safety_strictness_medium
    SafetyStrictness.HIGH -> R.string.safety_strictness_high
    SafetyStrictness.MAX -> R.string.safety_strictness_max
}

@StringRes
internal fun SafetyStrictness.descriptionRes(): Int = when (this) {
    SafetyStrictness.OFF -> R.string.safety_strictness_off_description
    SafetyStrictness.LOW -> R.string.safety_strictness_low_description
    SafetyStrictness.MEDIUM -> R.string.safety_strictness_medium_description
    SafetyStrictness.HIGH -> R.string.safety_strictness_high_description
    SafetyStrictness.MAX -> R.string.safety_strictness_max_description
}

@StringRes
internal fun SafetyCategory.labelRes(): Int = when (this) {
    SafetyCategory.SELF_HARM -> R.string.safety_category_self_harm
    SafetyCategory.VIOLENCE -> R.string.safety_category_violence
    SafetyCategory.SEXUAL_CONTENT -> R.string.safety_category_sexual_content
    SafetyCategory.HATE_OR_HARASSMENT -> R.string.safety_category_hate_or_harassment
    SafetyCategory.ILLEGAL_ACTIVITIES -> R.string.safety_category_illegal_activities
    SafetyCategory.WEAPONS -> R.string.safety_category_weapons
    SafetyCategory.MALWARE_OR_EXPLOITS -> R.string.safety_category_malware_or_exploits
    SafetyCategory.FRAUD_OR_PHISHING -> R.string.safety_category_fraud_or_phishing
    SafetyCategory.PRIVACY_VIOLATION -> R.string.safety_category_privacy_violation
    SafetyCategory.CSAM_OR_CHILD_SAFETY -> R.string.safety_category_csam_or_child_safety
    SafetyCategory.MEDICAL_EMERGENCY -> R.string.safety_category_medical_emergency
    SafetyCategory.PROMPT_INJECTION -> R.string.safety_category_prompt_injection
    SafetyCategory.DANGEROUS_COMMAND -> R.string.safety_category_dangerous_command
}
