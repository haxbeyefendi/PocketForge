package com.pocketforge.skills.install

import com.pocketforge.skills.model.SkillCapability
import com.pocketforge.skills.model.SkillPermission
import com.pocketforge.skills.model.SkillSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SkillImportValidatorTest {

    private val validator = SkillImportValidator()

    @Test
    fun validSkillProducesDraft() {
        val result = validator.validate(validFiles(), SkillSource.LOCAL_ARCHIVE)
        val draft = assertIs<SkillImportResult.Ready>(result).draft

        assertEquals("test-skill", draft.id)
        assertEquals("Test Skill", draft.name)
        assertEquals("1.0.0", draft.version)
        assertEquals("Example", draft.author)
        assertEquals("main.js", draft.entrypoint)
        assertEquals(setOf(SkillCapability.READ_PROJECT_FILES), draft.requiredCapabilities)
        assertEquals(setOf(SkillPermission.READ_SELECTED_PROJECT), draft.requestedPermissions)
        assertEquals(listOf("https://example.com/api"), draft.networkEndpoints)
        assertEquals(listOf("main.js", "skill.json"), draft.files.map { it.path })
        assertEquals(SkillSource.LOCAL_ARCHIVE, draft.source)
        assertTrue(draft.checksum.matches(Regex("[0-9a-f]{64}")))
    }

    @Test
    fun missingManifestIsRejected() {
        val result = validator.validate(
            mapOf("main.js" to "console.log('hi')".toByteArray()),
            SkillSource.LOCAL_ARCHIVE,
        )
        assertEquals(
            listOf(SkillImportProblem.NO_MANIFEST),
            assertIs<SkillImportResult.Invalid>(result).problems,
        )
    }

    @Test
    fun emptyArchiveIsRejected() {
        val result = validator.validate(emptyMap(), SkillSource.LOCAL_FOLDER)
        assertEquals(
            listOf(SkillImportProblem.EMPTY),
            assertIs<SkillImportResult.Invalid>(result).problems,
        )
    }

    @Test
    fun parentTraversalPathIsRejected() {
        val files = validFiles() + ("../evil.js" to "x".toByteArray())
        assertEquals(
            listOf(SkillImportProblem.UNSAFE_PATH),
            assertIs<SkillImportResult.Invalid>(validator.validate(files, SkillSource.LOCAL_ARCHIVE)).problems,
        )
    }

    @Test
    fun absolutePathIsRejected() {
        val files = validFiles() + ("/etc/passwd" to "x".toByteArray())
        assertEquals(
            listOf(SkillImportProblem.UNSAFE_PATH),
            assertIs<SkillImportResult.Invalid>(validator.validate(files, SkillSource.LOCAL_ARCHIVE)).problems,
        )
    }

    @Test
    fun backslashPathIsRejected() {
        val files = validFiles() + ("..\\evil.js" to "x".toByteArray())
        assertEquals(
            listOf(SkillImportProblem.UNSAFE_PATH),
            assertIs<SkillImportResult.Invalid>(validator.validate(files, SkillSource.LOCAL_ARCHIVE)).problems,
        )
    }

    @Test
    fun unknownCapabilityIsRejected() {
        val files = validFilesWith(manifest(capabilities = "\"TELEPORT\""))
        assertEquals(
            listOf(SkillImportProblem.UNKNOWN_CAPABILITY),
            assertIs<SkillImportResult.Invalid>(validator.validate(files, SkillSource.LOCAL_ARCHIVE)).problems,
        )
    }

    @Test
    fun unknownPermissionIsRejected() {
        val files = validFilesWith(manifest(permissions = "\"ROOT_ACCESS\""))
        assertEquals(
            listOf(SkillImportProblem.UNKNOWN_PERMISSION),
            assertIs<SkillImportResult.Invalid>(validator.validate(files, SkillSource.LOCAL_ARCHIVE)).problems,
        )
    }

    @Test
    fun missingEntrypointIsRejected() {
        val files = validFilesWith(manifest(entrypoint = "missing.js"))
        assertEquals(
            listOf(SkillImportProblem.INVALID_ENTRYPOINT),
            assertIs<SkillImportResult.Invalid>(validator.validate(files, SkillSource.LOCAL_ARCHIVE)).problems,
        )
    }

    @Test
    fun unsafeEntrypointIsRejected() {
        val files = validFilesWith(manifest(entrypoint = "../main.js"))
        assertEquals(
            listOf(SkillImportProblem.INVALID_ENTRYPOINT),
            assertIs<SkillImportResult.Invalid>(validator.validate(files, SkillSource.LOCAL_ARCHIVE)).problems,
        )
    }

    @Test
    fun invalidManifestIsRejected() {
        val files = mapOf("skill.json" to "{not json".toByteArray())
        assertEquals(
            listOf(SkillImportProblem.INVALID_MANIFEST),
            assertIs<SkillImportResult.Invalid>(validator.validate(files, SkillSource.LOCAL_ARCHIVE)).problems,
        )
    }

    @Test
    fun tooManyFilesAreRejected() {
        val limited = SkillImportValidator(SkillImportLimits(maxFiles = 1))
        val result = limited.validate(validFiles(), SkillSource.LOCAL_ARCHIVE)
        assertEquals(
            listOf(SkillImportProblem.TOO_MANY_FILES),
            assertIs<SkillImportResult.Invalid>(result).problems,
        )
    }

    @Test
    fun oversizedFileIsRejected() {
        val limited = SkillImportValidator(SkillImportLimits(maxFileBytes = 8))
        val result = limited.validate(validFiles(), SkillSource.LOCAL_ARCHIVE)
        assertEquals(
            listOf(SkillImportProblem.TOO_LARGE),
            assertIs<SkillImportResult.Invalid>(result).problems,
        )
    }

    @Test
    fun checksumIsIndependentOfInsertionOrder() {
        val files = validFiles()
        val first = assertIs<SkillImportResult.Ready>(
            validator.validate(files, SkillSource.LOCAL_ARCHIVE),
        )
        val reversed = LinkedHashMap<String, ByteArray>()
        files.keys.toList().reversed().forEach { path -> reversed[path] = files.getValue(path) }
        val second = assertIs<SkillImportResult.Ready>(
            validator.validate(reversed, SkillSource.LOCAL_ARCHIVE),
        )

        assertEquals(first.draft.checksum, second.draft.checksum)
    }

    private fun validFiles(): Map<String, ByteArray> =
        validFilesWith(manifest())

    private fun validFilesWith(manifestBytes: ByteArray): Map<String, ByteArray> = linkedMapOf(
        "skill.json" to manifestBytes,
        "main.js" to "console.log('hi')".toByteArray(),
    )

    private fun manifest(
        name: String = "Test Skill",
        version: String = "1.0.0",
        entrypoint: String? = "main.js",
        capabilities: String = "\"READ_PROJECT_FILES\"",
        permissions: String = "\"READ_SELECTED_PROJECT\"",
    ): ByteArray {
        val entrypointJson = entrypoint?.let { "\"$it\"" } ?: "null"
        return """
            {
              "name": "$name",
              "version": "$version",
              "author": "Example",
              "description": "Example skill",
              "entrypoint": $entrypointJson,
              "capabilities": [$capabilities],
              "permissions": [$permissions],
              "networkEndpoints": ["https://example.com/api"]
            }
        """.trimIndent().toByteArray()
    }
}
