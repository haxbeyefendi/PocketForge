package com.pocketforge.data.skills

import com.pocketforge.skills.install.SkillDraft
import com.pocketforge.skills.model.SkillCapability
import com.pocketforge.skills.model.SkillFile
import com.pocketforge.skills.model.SkillPermission
import com.pocketforge.skills.model.SkillSource
import com.pocketforge.skills.model.SkillTrustLevel
import java.io.File
import java.nio.file.Files
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest

class DefaultSkillRepositoryTest {

    private val dao = FakeSkillDao()
    private val directory = Files.createTempDirectory("pocketforge-skills").toFile()
    private val repository = DefaultSkillRepository(
        dao = dao,
        skillsDirectory = directory,
        ioDispatcher = Dispatchers.Unconfined,
        now = { Instant.ofEpochMilli(1_234) },
    )

    @AfterTest
    fun cleanUp() {
        directory.deleteRecursively()
    }

    @Test
    fun installWritesFilesAndPersistsDisabledUntrustedSkill() = runTest {
        val skill = repository.install(draft())

        val root = File(directory, skill.id)
        assertTrue(File(root, "skill.json").isFile)
        assertTrue(File(root, "lib/main.js").isFile)
        assertEquals("run()", File(root, "lib/main.js").readText())
        assertFalse(skill.isEnabled)
        assertEquals(SkillTrustLevel.UNTRUSTED, skill.trustLevel)
        assertEquals(1_234L, skill.installedAt?.toEpochMilli())
        assertEquals("Test Skill", dao.rows[skill.id]?.name)
    }

    @Test
    fun duplicateIdIsRejected() = runTest {
        repository.install(draft())

        var failed = false
        try {
            repository.install(draft())
        } catch (_: IllegalStateException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun storedEntityRoundTripsToDomain() = runTest {
        val installed = repository.install(draft())
        val entity = dao.rows.getValue(installed.id)

        assertEquals(installed, entity.toDomain())
    }

    @Test
    fun setEnabledUpdatesStoredRow() = runTest {
        val skill = repository.install(draft())

        assertTrue(repository.setEnabled(skill.id, enabled = true))
        assertTrue(dao.rows.getValue(skill.id).isEnabled)

        assertTrue(repository.setEnabled(skill.id, enabled = false))
        assertFalse(dao.rows.getValue(skill.id).isEnabled)

        assertFalse(repository.setEnabled("missing", enabled = true))
    }

    @Test
    fun uninstallRemovesRowAndFiles() = runTest {
        val skill = repository.install(draft())
        val root = File(directory, skill.id)
        assertTrue(root.exists())

        assertTrue(repository.uninstall(skill.id))
        assertFalse(root.exists())
        assertFalse(dao.rows.containsKey(skill.id))

        assertFalse(repository.uninstall(skill.id))
    }

    private fun draft() = SkillDraft(
        id = "test-skill",
        name = "Test Skill",
        version = "1.0.0",
        author = "Example",
        description = "Example skill",
        entrypoint = "lib/main.js",
        requiredCapabilities = setOf(SkillCapability.READ_PROJECT_FILES),
        requestedPermissions = setOf(SkillPermission.READ_SELECTED_PROJECT),
        networkEndpoints = emptyList(),
        files = listOf(
            SkillFile("lib/main.js", 5),
            SkillFile("skill.json", 2),
        ),
        contents = linkedMapOf(
            "skill.json" to "{}".toByteArray(),
            "lib/main.js" to "run()".toByteArray(),
        ),
        checksum = "checksum",
        source = SkillSource.LOCAL_FOLDER,
    )
}

private class FakeSkillDao : SkillDao {
    val rows = LinkedHashMap<String, SkillEntity>()
    private val flow = MutableStateFlow<List<SkillEntity>>(emptyList())

    override fun observeAll(): Flow<List<SkillEntity>> = flow

    override suspend fun getById(id: String): SkillEntity? = rows[id]

    override suspend fun insert(entity: SkillEntity) {
        rows[entity.id] = entity
        flow.value = rows.values.toList()
    }

    override suspend fun setEnabled(id: String, enabled: Boolean): Int {
        val entity = rows[id] ?: return 0
        rows[id] = entity.copy(isEnabled = enabled)
        flow.value = rows.values.toList()
        return 1
    }

    override suspend fun deleteById(id: String): Int {
        rows.remove(id) ?: return 0
        flow.value = rows.values.toList()
        return 1
    }
}
