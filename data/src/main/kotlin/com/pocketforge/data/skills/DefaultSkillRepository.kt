package com.pocketforge.data.skills

import com.pocketforge.skills.install.SkillDraft
import com.pocketforge.skills.model.Skill
import com.pocketforge.skills.model.SkillTrustLevel
import com.pocketforge.skills.repository.SkillRepository
import java.io.File
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class DefaultSkillRepository(
    private val dao: SkillDao,
    private val skillsDirectory: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Instant = { Instant.now() },
) : SkillRepository {

    override val skills: Flow<List<Skill>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun install(draft: SkillDraft): Skill = withContext(ioDispatcher) {
        check(dao.getById(draft.id) == null) { "Skill already installed" }

        if (!skillsDirectory.exists() && !skillsDirectory.mkdirs()) {
            throw IOException("Could not create skills directory")
        }
        val directory = File(skillsDirectory, draft.id)
        if (directory.exists()) directory.deleteRecursively()
        if (!directory.mkdirs() && !directory.isDirectory) {
            throw IOException("Could not create skill directory")
        }

        try {
            val root = directory.canonicalFile
            val rootPrefix = root.path + File.separator
            draft.contents.forEach { (path, bytes) ->
                val target = File(directory, path).canonicalFile
                if (!target.path.startsWith(rootPrefix)) {
                    throw IOException("Unsafe skill path")
                }
                target.parentFile?.mkdirs()
                target.writeBytes(bytes)
            }

            val skill = Skill(
                id = draft.id,
                name = draft.name,
                version = draft.version,
                author = draft.author,
                description = draft.description,
                source = draft.source,
                entrypoint = draft.entrypoint,
                requiredCapabilities = draft.requiredCapabilities,
                requestedPermissions = draft.requestedPermissions,
                files = draft.files,
                isEnabled = false,
                trustLevel = SkillTrustLevel.UNTRUSTED,
                installedAt = now(),
                checksum = draft.checksum,
            )
            dao.insert(skill.toEntity())
            skill
        } catch (error: Throwable) {
            directory.deleteRecursively()
            throw error
        }
    }

    override suspend fun setEnabled(skillId: String, enabled: Boolean): Boolean =
        withContext(ioDispatcher) {
            dao.setEnabled(skillId, enabled) > 0
        }

    override suspend fun uninstall(skillId: String): Boolean = withContext(ioDispatcher) {
        val existing = dao.getById(skillId) ?: return@withContext false
        dao.deleteById(skillId)
        File(skillsDirectory, existing.id).deleteRecursively()
        true
    }
}
