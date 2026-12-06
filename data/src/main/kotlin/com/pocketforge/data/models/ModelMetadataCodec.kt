package com.pocketforge.data.models

/**
 * Encodes the provider metadata map as `key=value` lines. Keys and values are
 * escaped so newlines and separators survive a round trip.
 */
internal object ModelMetadataCodec {
    fun encode(metadata: Map<String, String>): String =
        metadata.entries.joinToString("\n") { "${escape(it.key)}=${escape(it.value)}" }

    fun decode(raw: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        for (line in raw.split('\n')) {
            if (line.isEmpty()) continue
            val separator = line.indexOf('=')
            if (separator <= 0) continue
            result[unescape(line.substring(0, separator))] = unescape(line.substring(separator + 1))
        }
        return result
    }

    private fun escape(value: String): String {
        val out = StringBuilder(value.length)
        for (ch in value) {
            when (ch) {
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '=' -> out.append("\\=")
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    private fun unescape(value: String): String {
        val out = StringBuilder(value.length)
        var index = 0
        while (index < value.length) {
            val ch = value[index]
            if (ch == '\\' && index + 1 < value.length) {
                index++
                when (val next = value[index]) {
                    'n' -> out.append('\n')
                    else -> out.append(next)
                }
            } else {
                out.append(ch)
            }
            index++
        }
        return out.toString()
    }
}
