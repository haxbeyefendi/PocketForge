package com.pocketforge.app.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun plainTextBecomesOneParagraph() {
        val blocks = MarkdownParser.parse("hello world")

        assertEquals(1, blocks.size)
        val paragraph = blocks.single() as MarkdownBlock.Paragraph
        assertEquals("hello world", paragraph.spans.single().text)
    }

    @Test
    fun boldAndInlineCodeAreMarked() {
        val spans = MarkdownParser.parseInline("**bold** and `code`")

        assertEquals("bold", spans[0].text)
        assertTrue(spans[0].bold)
        assertEquals(" and ", spans[1].text)
        assertFalse(spans[1].bold)
        assertEquals("code", spans[2].text)
        assertTrue(spans[2].code)
    }

    @Test
    fun snakeCaseIsNotItalicized() {
        val spans = MarkdownParser.parseInline("snake_case_name")

        assertEquals("snake_case_name", spans.single().text)
        assertFalse(spans.single().italic)
    }

    @Test
    fun unterminatedFenceRendersAsCode() {
        val blocks = MarkdownParser.parse("```kotlin\nval x = 1")

        val code = blocks.single() as MarkdownBlock.Code
        assertEquals("kotlin", code.language)
        assertEquals("val x = 1", code.code)
    }

    @Test
    fun fencedCodeStopsAtClosingFence() {
        val blocks = MarkdownParser.parse("```\na\n```")

        assertEquals(MarkdownBlock.Code(language = null, code = "a"), blocks.single())
    }

    @Test
    fun bulletListCollectsItems() {
        val blocks = MarkdownParser.parse("- one\n- two")

        val list = blocks.single() as MarkdownBlock.BulletList
        assertEquals(2, list.items.size)
        assertEquals("one", list.items[0].single().text)
        assertEquals("two", list.items[1].single().text)
    }

    @Test
    fun orderedListKeepsStartingNumber() {
        val blocks = MarkdownParser.parse("3. three\n4. four")

        val list = blocks.single() as MarkdownBlock.OrderedList
        assertEquals(3, list.start)
        assertEquals("three", list.items[0].single().text)
        assertEquals("four", list.items[1].single().text)
    }

    @Test
    fun headingsQuotesAndDividers() {
        val blocks = MarkdownParser.parse("# Title\n\n> quoted\n\n---\n\nbody")

        val heading = blocks[0] as MarkdownBlock.Heading
        assertEquals(1, heading.level)
        assertTrue(blocks[1] is MarkdownBlock.Quote)
        assertEquals(MarkdownBlock.Divider, blocks[2])
        assertTrue(blocks[3] is MarkdownBlock.Paragraph)
    }

    @Test
    fun linkRendersLabelOnly() {
        val spans = MarkdownParser.parseInline("see [docs](https://example.com/a)")

        assertEquals("see docs", spans.joinToString("") { it.text })
    }

    @Test
    fun escapedMarkersStayLiteral() {
        val spans = MarkdownParser.parseInline("\\*not italic\\*")

        assertEquals("*not italic*", spans.single().text)
        assertFalse(spans.single().italic)
    }

    @Test
    fun paragraphLinesKeepLineBreaks() {
        val blocks = MarkdownParser.parse("first\nsecond")

        val paragraph = blocks.single() as MarkdownBlock.Paragraph
        assertEquals("first\nsecond", paragraph.spans.single().text)
    }
}
