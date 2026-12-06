package com.pocketforge.core.model.provider

import java.util.Locale

enum class CustomHeaderError {
    MALFORMED,
    EMPTY_NAME,
    INVALID_NAME,
    INVALID_VALUE,
    FORBIDDEN_HEADER,
    DUPLICATE_HEADER,
    TOO_MANY_HEADERS,
}

sealed interface CustomHeadersResult {
    data class Valid(val headers: Map<String, String>) : CustomHeadersResult
    data class Invalid(val lineNumber: Int, val error: CustomHeaderError) : CustomHeadersResult
}

object CustomHeadersParser {
    private val headerNamePattern = Regex("""^[!#$%&'*+\-.^_`|~0-9A-Za-z]+$""")
    private val forbiddenHeaders = setOf(
        "authorization",
        "proxy-authorization",
        "x-api-key",
        "api-key",
        "host",
        "content-length",
        "transfer-encoding",
        "connection",
        "cookie",
        "set-cookie",
    )
    private const val maxHeaders = 32
    private const val maxNameLength = 128
    private const val maxValueLength = 2048

    fun parse(text: String): CustomHeadersResult {
        if (text.isBlank()) return CustomHeadersResult.Valid(emptyMap())

        val headers = linkedMapOf<String, String>()
        val seen = mutableSetOf<String>()

        text.split('\n').forEachIndexed { index, rawLine ->
            val line = rawLine.removeSuffix("\r")
            if (line.isBlank()) return@forEachIndexed

            val separator = line.indexOf(':')
            if (separator <= 0) {
                return CustomHeadersResult.Invalid(index + 1, CustomHeaderError.MALFORMED)
            }

            val name = line.substring(0, separator).trim()
            val value = line.substring(separator + 1).trim()
            val lineNumber = index + 1

            if (name.isEmpty()) {
                return CustomHeadersResult.Invalid(lineNumber, CustomHeaderError.EMPTY_NAME)
            }
            if (name.length > maxNameLength || !headerNamePattern.matches(name)) {
                return CustomHeadersResult.Invalid(lineNumber, CustomHeaderError.INVALID_NAME)
            }
            if (value.length > maxValueLength || value.any { it == '\r' || it == '\n' || it == '\u0000' }) {
                return CustomHeadersResult.Invalid(lineNumber, CustomHeaderError.INVALID_VALUE)
            }

            val lowerName = name.lowercase(Locale.ROOT)
            if (lowerName in forbiddenHeaders) {
                return CustomHeadersResult.Invalid(lineNumber, CustomHeaderError.FORBIDDEN_HEADER)
            }
            if (!seen.add(lowerName)) {
                return CustomHeadersResult.Invalid(lineNumber, CustomHeaderError.DUPLICATE_HEADER)
            }
            if (headers.size >= maxHeaders) {
                return CustomHeadersResult.Invalid(lineNumber, CustomHeaderError.TOO_MANY_HEADERS)
            }

            headers[name] = value
        }

        return CustomHeadersResult.Valid(headers)
    }

    fun serialize(headers: Map<String, String>): String =
        headers.entries.joinToString(separator = "\n") { "${it.key}: ${it.value}" }
}
