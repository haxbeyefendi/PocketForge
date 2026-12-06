package com.pocketforge.app.ui.chat

/** Rendered markdown blocks. Kept free of Compose types so it unit-tests on the JVM. */
sealed interface MarkdownBlock {
    data class Paragraph(val spans: List<InlineSpan>) : MarkdownBlock

    data class Heading(val level: Int, val spans: List<InlineSpan>) : MarkdownBlock

    data class BulletList(val items: List<List<InlineSpan>>) : MarkdownBlock

    data class OrderedList(val start: Int, val items: List<List<InlineSpan>>) : MarkdownBlock

    data class Quote(val spans: List<InlineSpan>) : MarkdownBlock

    data class Code(val language: String?, val code: String) : MarkdownBlock

    data object Divider : MarkdownBlock
}

data class InlineSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val code: Boolean = false,
)

/**
 * Small, dependency-free markdown subset: headings, paragraphs, bullet and
 * ordered lists, quotes, fenced code, dividers, and inline bold/italic/code.
 * Links render their label only — the app never opens a URL on its own.
 *
 * The parser is streaming-friendly: unterminated code fences and unclosed
 * emphasis markers render with what is available instead of failing.
 */
object MarkdownParser {

    private val headingPattern = Regex("""^(#{1,6})\s+(.+)$""")
    private val bulletPattern = Regex("""^\s*[-*+]\s+(.*)$""")
    private val orderedPattern = Regex("""^\s*(\d{1,3})[.)]\s+(.*)$""")

    fun parse(markdown: String): List<MarkdownBlock> {
        val normalized = markdown.replace("\r\n", "\n").replace('\r', '\n')
        val lines = normalized.split('\n')
        val blocks = mutableListOf<MarkdownBlock>()
        var index = 0

        while (index < lines.size) {
            val line = lines[index]
            val trimmed = line.trim()

            if (trimmed.isEmpty()) {
                index++
                continue
            }

            if (trimmed.startsWith("```")) {
                val info = trimmed.removePrefix("```").trim()
                val language = info.substringBefore(' ').takeIf { it.isNotEmpty() }
                val code = StringBuilder()
                index++
                while (index < lines.size && !lines[index].trim().startsWith("```")) {
                    if (code.isNotEmpty()) code.append('\n')
                    code.append(lines[index])
                    index++
                }
                if (index < lines.size) index++ // closing fence
                blocks += MarkdownBlock.Code(language = language, code = code.toString())
                continue
            }

            if (isDivider(trimmed)) {
                blocks += MarkdownBlock.Divider
                index++
                continue
            }

            val heading = headingPattern.matchEntire(trimmed)
            if (heading != null) {
                blocks += MarkdownBlock.Heading(
                    level = heading.groupValues[1].length,
                    spans = parseInline(heading.groupValues[2].trim()),
                )
                index++
                continue
            }

            if (trimmed.startsWith(">")) {
                val quote = StringBuilder()
                while (index < lines.size && lines[index].trim().startsWith(">")) {
                    val content = lines[index].trim().removePrefix(">").removePrefix(" ").trim()
                    if (quote.isNotEmpty()) quote.append('\n')
                    quote.append(content)
                    index++
                }
                blocks += MarkdownBlock.Quote(parseInline(quote.toString()))
                continue
            }

            val bullet = bulletPattern.matchEntire(line)
            if (bullet != null) {
                val items = mutableListOf<List<InlineSpan>>()
                while (index < lines.size) {
                    val match = bulletPattern.matchEntire(lines[index]) ?: break
                    items += parseInline(match.groupValues[1].trim())
                    index++
                }
                blocks += MarkdownBlock.BulletList(items)
                continue
            }

            val ordered = orderedPattern.matchEntire(line)
            if (ordered != null) {
                val start = ordered.groupValues[1].toIntOrNull() ?: 1
                val items = mutableListOf<List<InlineSpan>>()
                while (index < lines.size) {
                    val match = orderedPattern.matchEntire(lines[index]) ?: break
                    items += parseInline(match.groupValues[2].trim())
                    index++
                }
                blocks += MarkdownBlock.OrderedList(start = start, items = items)
                continue
            }

            val paragraph = StringBuilder()
            while (index < lines.size) {
                val candidate = lines[index]
                val candidateTrimmed = candidate.trim()
                if (candidateTrimmed.isEmpty()) break
                if (candidateTrimmed.startsWith("```") || candidateTrimmed.startsWith(">")) break
                if (isDivider(candidateTrimmed)) break
                if (headingPattern.matches(candidateTrimmed)) break
                if (bulletPattern.matches(candidate) || orderedPattern.matches(candidate)) break
                if (paragraph.isNotEmpty()) paragraph.append('\n')
                paragraph.append(candidateTrimmed)
                index++
            }
            blocks += MarkdownBlock.Paragraph(parseInline(paragraph.toString()))
        }

        return blocks
    }

    fun parseInline(text: String): List<InlineSpan> {
        val spans = mutableListOf<InlineSpan>()
        val buffer = StringBuilder()
        var bold = false
        var italic = false
        var code = false

        fun flush() {
            if (buffer.isEmpty()) return
            val value = buffer.toString()
            buffer.setLength(0)
            val last = spans.lastOrNull()
            if (last != null && last.bold == bold && last.italic == italic && last.code == code) {
                spans[spans.lastIndex] = last.copy(text = last.text + value)
            } else {
                spans += InlineSpan(text = value, bold = bold, italic = italic, code = code)
            }
        }

        var index = 0
        while (index < text.length) {
            val character = text[index]
            when {
                character == '`' -> {
                    flush()
                    code = !code
                    index++
                }
                code -> {
                    buffer.append(character)
                    index++
                }
                character == '\\' && index + 1 < text.length -> {
                    buffer.append(text[index + 1])
                    index += 2
                }
                character == '*' && index + 1 < text.length && text[index + 1] == '*' -> {
                    flush()
                    bold = !bold
                    index += 2
                }
                character == '*' -> {
                    flush()
                    italic = !italic
                    index++
                }
                character == '_' && underscoreIsMarker(text, index) -> {
                    flush()
                    italic = !italic
                    index++
                }
                character == '[' -> {
                    val link = readLink(text, index)
                    if (link != null) {
                        flush()
                        buffer.append(link.first)
                        index = link.second
                    } else {
                        buffer.append(character)
                        index++
                    }
                }
                else -> {
                    buffer.append(character)
                    index++
                }
            }
        }
        flush()
        return spans
    }

    private fun isDivider(trimmed: String): Boolean {
        if (trimmed.length < 3) return false
        val marker = trimmed[0]
        if (marker != '-' && marker != '*' && marker != '_') return false
        return trimmed.all { it == marker }
    }

    /** `_` only toggles emphasis at word boundaries, so snake_case survives. */
    private fun underscoreIsMarker(text: String, index: Int): Boolean {
        val previous = text.getOrNull(index - 1)
        val next = text.getOrNull(index + 1)
        if (next != null && next.isWhitespace()) return false
        if (previous != null && previous.isLetterOrDigit() &&
            next != null && next.isLetterOrDigit()
        ) {
            return false
        }
        return true
    }

    private fun readLink(text: String, start: Int): Pair<String, Int>? {
        val closeBracket = text.indexOf(']', start + 1)
        if (closeBracket < 0) return null
        if (closeBracket + 1 >= text.length || text[closeBracket + 1] != '(') return null
        val closeParen = text.indexOf(')', closeBracket + 2)
        if (closeParen < 0) return null
        val label = text.substring(start + 1, closeBracket)
        return label to (closeParen + 1)
    }
}
