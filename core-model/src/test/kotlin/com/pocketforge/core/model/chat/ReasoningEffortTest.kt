package com.pocketforge.core.model.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReasoningEffortTest {

    @Test
    fun defaultIsMedium() {
        assertEquals(ReasoningEffort.MEDIUM, ReasoningEffort.DEFAULT)
    }

    @Test
    fun exposesExactlyFiveLevels() {
        assertEquals(5, ReasoningEffort.entries.size)
    }

    @Test
    fun wireValuesMatchProviderContract() {
        assertEquals("low", ReasoningEffort.LOW.wireValue)
        assertEquals("medium", ReasoningEffort.MEDIUM.wireValue)
        assertEquals("high", ReasoningEffort.HIGH.wireValue)
        assertEquals("xhigh", ReasoningEffort.XHIGH.wireValue)
        assertEquals("max", ReasoningEffort.MAX.wireValue)
    }

    @Test
    fun fromWireIsCaseInsensitive() {
        assertEquals(ReasoningEffort.XHIGH, ReasoningEffort.fromWire("XHigh"))
        assertEquals(ReasoningEffort.MAX, ReasoningEffort.fromWire("MAX"))
        assertNull(ReasoningEffort.fromWire("turbo"))
    }
}
