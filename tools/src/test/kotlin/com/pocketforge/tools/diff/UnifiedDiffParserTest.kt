package com.pocketforge.tools.diff

import com.pocketforge.core.model.tools.DiffLineKind
import com.pocketforge.core.model.tools.FileChangeKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class UnifiedDiffParserTest {

    private val parser = UnifiedDiffParser()

    @Test
    fun parsesModifiedFileWithLineNumbers() {
        val patch = """
            diff --git a/src/Main.kt b/src/Main.kt
            index 1111111..2222222 100644
            --- a/src/Main.kt
            +++ b/src/Main.kt
            @@ -1,3 +1,4 @@
             fun main() {
            -    println("hi")
            +    println("hello")
            +    println("again")
             }
        """.trimIndent()

        val result = assertIs<DiffParseResult.Success>(parser.parse(patch))
        val file = result.diff.files.single()
        assertEquals("src/Main.kt", file.path)
        assertEquals(FileChangeKind.MODIFIED, file.changeKind)
        assertEquals(2, file.addedLines)
        assertEquals(1, file.removedLines)

        val lines = file.hunks.single().lines
        assertEquals(DiffLineKind.CONTEXT, lines[0].kind)
        assertEquals(1, lines[0].oldLineNumber)
        assertEquals(1, lines[0].newLineNumber)
        assertEquals(DiffLineKind.REMOVED, lines[1].kind)
        assertEquals(2, lines[1].oldLineNumber)
        assertEquals(null, lines[1].newLineNumber)
        assertEquals(DiffLineKind.ADDED, lines[2].kind)
        assertEquals(null, lines[2].oldLineNumber)
        assertEquals(2, lines[2].newLineNumber)
        assertEquals("    println(\"hello\")", lines[2].text)
        assertEquals(DiffLineKind.CONTEXT, lines[4].kind)
    }

    @Test
    fun parsesAddedFile() {
        val patch = """
            --- /dev/null
            +++ b/notes/new.txt
            @@ -0,0 +1,2 @@
            +one
            +two
        """.trimIndent()

        val result = assertIs<DiffParseResult.Success>(parser.parse(patch))
        val file = result.diff.files.single()
        assertEquals(FileChangeKind.ADDED, file.changeKind)
        assertEquals("notes/new.txt", file.path)
        assertEquals(2, file.addedLines)
        assertEquals(0, file.removedLines)
    }

    @Test
    fun parsesDeletedFile() {
        val patch = """
            --- a/old.txt
            +++ /dev/null
            @@ -1,2 +0,0 @@
            -one
            -two
        """.trimIndent()

        val result = assertIs<DiffParseResult.Success>(parser.parse(patch))
        val file = result.diff.files.single()
        assertEquals(FileChangeKind.DELETED, file.changeKind)
        assertEquals("old.txt", file.path)
        assertEquals(2, file.removedLines)
    }

    @Test
    fun rejectsPathTraversal() {
        val patch = """
            --- a/../../etc/passwd
            +++ b/../../etc/passwd
            @@ -1 +1 @@
            -a
            +b
        """.trimIndent()

        assertEquals(DiffParseResult.Failure(DiffParseFailure.INVALID_PATH), parser.parse(patch))
    }

    @Test
    fun rejectsAbsolutePath() {
        val patch = """
            --- a//etc/passwd
            +++ b//etc/passwd
        """.trimIndent()

        assertEquals(DiffParseResult.Failure(DiffParseFailure.INVALID_PATH), parser.parse(patch))
    }

    @Test
    fun rejectsHunkCountMismatch() {
        val patch = """
            --- a/x.kt
            +++ b/x.kt
            @@ -1,2 +1,2 @@
             only-context
        """.trimIndent()

        assertEquals(DiffParseResult.Failure(DiffParseFailure.HUNK_COUNT_MISMATCH), parser.parse(patch))
    }

    @Test
    fun rejectsGarbage() {
        assertEquals(DiffParseResult.Failure(DiffParseFailure.NO_FILES), parser.parse("not a diff"))
    }

    @Test
    fun rejectsBlankInput() {
        assertEquals(DiffParseResult.Failure(DiffParseFailure.EMPTY), parser.parse("   "))
    }

    @Test
    fun truncatesLargeDiffs() {
        val builder = StringBuilder()
        builder.appendLine("--- a/big.txt")
        builder.appendLine("+++ b/big.txt")
        builder.appendLine("@@ -1,0 +1,5 @@")
        repeat(5) { builder.appendLine("+line $it") }

        val result = assertIs<DiffParseResult.Success>(
            UnifiedDiffParser(maxLinesPerFile = 3).parse(builder.toString()),
        )
        val file = result.diff.files.single()
        assertTrue(file.truncated)
        assertEquals(3, file.hunks.single().lines.size)
    }
}
