package com.pocketforge.core.model.provider

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ApiKeyMaskerTest {

    @Test
    fun shortKeysGetNoHint() {
        assertNull(ApiKeyMasker.hintOf("abcdefghijk".toCharArray()))
    }

    @Test
    fun longKeysExposeOnlyTheLastFourCharacters() {
        assertEquals("ijkl", ApiKeyMasker.hintOf("abcdefghijkl".toCharArray()))
    }

    @Test
    fun maskedValueUsesAShortHintOrFullMask() {
        assertEquals("••••••••", ApiKeyMasker.masked(null))
        assertEquals("••••••••", ApiKeyMasker.masked(""))
        assertEquals("••••••••ijkl", ApiKeyMasker.masked("ijkl"))
    }
}
