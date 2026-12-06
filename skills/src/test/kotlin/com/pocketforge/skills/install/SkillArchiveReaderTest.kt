package com.pocketforge.skills.install

import com.pocketforge.skills.model.SkillSource
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SkillArchiveReaderTest {

    private val reader = SkillArchiveReader()

    @Test
    fun readsValidArchive() {
        val result = reader.read(
            ByteArrayInputStream(zip("skill.json" to manifest(), "main.js" to "run()".toByteArray())),
            SkillSource.LOCAL_ARCHIVE,
        )
        val draft = assertIs<SkillImportResult.Ready>(result).draft

        assertEquals("Test Skill", draft.name)
        assertEquals(listOf("main.js", "skill.json"), draft.files.map { it.path })
        assertEquals(SkillSource.LOCAL_ARCHIVE, draft.source)
    }

    @Test
    fun rejectsZipSlipEntry() {
        val result = reader.read(
            ByteArrayInputStream(
                zip("skill.json" to manifest(), "../escape.txt" to "owned".toByteArray()),
            ),
            SkillSource.LOCAL_ARCHIVE,
        )
        assertEquals(
            listOf(SkillImportProblem.UNSAFE_PATH),
            assertIs<SkillImportResult.Invalid>(result).problems,
        )
    }

    @Test
    fun rejectsAbsoluteEntryPath() {
        val result = reader.read(
            ByteArrayInputStream(
                zip("skill.json" to manifest(), "/data/local/tmp/escape" to "owned".toByteArray()),
            ),
            SkillSource.LOCAL_ARCHIVE,
        )
        assertEquals(
            listOf(SkillImportProblem.UNSAFE_PATH),
            assertIs<SkillImportResult.Invalid>(result).problems,
        )
    }

    @Test
    fun rejectsOversizedEntry() {
        val limited = SkillArchiveReader(SkillImportLimits(maxFileBytes = 16))
        val result = limited.read(
            ByteArrayInputStream(zip("skill.json" to manifest())),
            SkillSource.LOCAL_ARCHIVE,
        )
        assertEquals(
            listOf(SkillImportProblem.TOO_LARGE),
            assertIs<SkillImportResult.Invalid>(result).problems,
        )
    }

    @Test
    fun rejectsGarbageInput() {
        val result = reader.read(
            ByteArrayInputStream("not a zip".toByteArray()),
            SkillSource.LOCAL_ARCHIVE,
        )
        val problem = assertIs<SkillImportResult.Invalid>(result).problems.single()
        assertTrue(problem == SkillImportProblem.EMPTY || problem == SkillImportProblem.READ_FAILED)
    }

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    private fun manifest(): ByteArray = """
        {
          "name": "Test Skill",
          "version": "1.0.0",
          "entrypoint": "main.js",
          "capabilities": [],
          "permissions": []
        }
    """.trimIndent().toByteArray()
}
