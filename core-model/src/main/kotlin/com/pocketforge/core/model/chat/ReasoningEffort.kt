package com.pocketforge.core.model.chat

import java.util.Locale

/** Five discrete effort levels, applied to the next user-initiated message. */
enum class ReasoningEffort(val wireValue: String) {
    LOW("low"),
    MEDIUM("medium"),
    HIGH("high"),
    XHIGH("xhigh"),
    MAX("max"),
    ;

    companion object {
        val DEFAULT: ReasoningEffort = MEDIUM

        fun fromWire(value: String): ReasoningEffort? =
            entries.firstOrNull { it.wireValue == value.lowercase(Locale.ROOT) }
    }
}
