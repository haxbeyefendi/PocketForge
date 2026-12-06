package com.pocketforge.core.model.provider

object ApiKeyMasker {
    private const val mask = "••••••••"
    private const val minLengthForHint = 12

    /**
     * Returns the last four characters only when the key is long enough that the
     * hint cannot meaningfully narrow the key. Short keys get no hint.
     */
    fun hintOf(key: CharArray): String? {
        if (key.size < minLengthForHint) return null
        return buildString(4) {
            for (index in key.size - 4 until key.size) append(key[index])
        }
    }

    fun masked(hint: String?): String =
        if (hint.isNullOrBlank()) mask else mask + hint
}
