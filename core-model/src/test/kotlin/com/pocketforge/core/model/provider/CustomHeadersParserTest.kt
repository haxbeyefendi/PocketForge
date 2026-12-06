package com.pocketforge.core.model.provider

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CustomHeadersParserTest {

    @Test
    fun parsesMultipleHeaders() {
        val result = CustomHeadersParser.parse("X-Trace: abc\nX-Environment: staging")
        assertTrue(result is CustomHeadersResult.Valid)
        val headers = (result as CustomHeadersResult.Valid).headers
        assertEquals("abc", headers["X-Trace"])
        assertEquals("staging", headers["X-Environment"])
    }

    @Test
    fun blankTextIsValidAndEmpty() {
        val result = CustomHeadersParser.parse("   \n ")
        assertEquals(CustomHeadersResult.Valid(emptyMap()), result)
    }

    @Test
    fun rejectsMalformedLines() {
        val result = CustomHeadersParser.parse("NoColonHere")
        val error = result as CustomHeadersResult.Invalid
        assertEquals(1, error.lineNumber)
        assertEquals(CustomHeaderError.MALFORMED, error.error)
    }

    @Test
    fun rejectsEmptyAndInvalidNames() {
        val empty = CustomHeadersParser.parse(" : value") as CustomHeadersResult.Invalid
        assertEquals(CustomHeaderError.EMPTY_NAME, empty.error)

        val invalid = CustomHeadersParser.parse("Bad Header: value") as CustomHeadersResult.Invalid
        assertEquals(CustomHeaderError.INVALID_NAME, invalid.error)
    }

    @Test
    fun rejectsForbiddenHeaders() {
        val forbidden = CustomHeadersParser.parse("Authorization: Bearer secret")
        val error = forbidden as CustomHeadersResult.Invalid
        assertEquals(CustomHeaderError.FORBIDDEN_HEADER, error.error)
    }

    @Test
    fun rejectsDuplicateHeadersCaseInsensitively() {
        val result = CustomHeadersParser.parse("X-Test: a\nx-test: b")
        val error = result as CustomHeadersResult.Invalid
        assertEquals(2, error.lineNumber)
        assertEquals(CustomHeaderError.DUPLICATE_HEADER, error.error)
    }

    @Test
    fun rejectsTooManyHeaders() {
        val text = (0 until 33).joinToString("\n") { "X-Header-$it: value" }
        val result = CustomHeadersParser.parse(text)
        assertEquals(CustomHeaderError.TOO_MANY_HEADERS, (result as CustomHeadersResult.Invalid).error)
    }

    @Test
    fun serializesAndRoundTrips() {
        val headers = linkedMapOf("X-Trace" to "abc", "X-Environment" to "staging")
        val text = CustomHeadersParser.serialize(headers)
        assertEquals("X-Trace: abc\nX-Environment: staging", text)
        assertEquals(headers, (CustomHeadersParser.parse(text) as CustomHeadersResult.Valid).headers)
    }
}
