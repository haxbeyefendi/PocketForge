package com.pocketforge.data.skills

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.pocketforge.skills.model.Skill
import com.pocketforge.skills.model.SkillCapability
import com.pocketforge.skills.model.SkillFile
import com.pocketforge.skills.model.SkillPermission
import com.pocketforge.skills.model.SkillSource
import com.pocketforge.skills.model.SkillTrustLevel
import java.time.Instant

@Entity(tableName = "skills")
data class SkillEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: String,
    val author: String?,
    val description: String?,
    val source: String,
    val entrypoint: String?,
    val capabilities: String,
    val permissions: String,
    val trustLevel: String,
    val files: String,
    val checksum: String?,
    val isEnabled: Boolean,
    val installedAtEpochMillis: Long?,
)

fun SkillEntity.toDomain(): Skill = Skill(
    id = id,
    name = name,
    version = version,
    author = author,
    description = description,
    source = SkillSource.valueOf(source),
    entrypoint = entrypoint,
    requiredCapabilities = splitList(capabilities)
        .map { SkillCapability.valueOf(it) }
        .toSet(),
    requestedPermissions = splitList(permissions)
        .map { SkillPermission.valueOf(it) }
        .toSet(),
    files = decodeFiles(files),
    isEnabled = isEnabled,
    trustLevel = SkillTrustLevel.valueOf(trustLevel),
    installedAt = installedAtEpochMillis?.let(Instant::ofEpochMilli),
    checksum = checksum,
)

fun Skill.toEntity(): SkillEntity = SkillEntity(
    id = id,
    name = name,
    version = version,
    author = author,
    description = description,
    source = source.name,
    entrypoint = entrypoint,
    capabilities = requiredCapabilities.joinToString(",") { it.name },
    permissions = requestedPermissions.joinToString(",") { it.name },
    trustLevel = trustLevel.name,
    files = encodeFiles(files),
    checksum = checksum,
    isEnabled = isEnabled,
    installedAtEpochMillis = installedAt?.toEpochMilli(),
)

private fun splitList(raw: String): List<String> =
    raw.split(',').filter { it.isNotEmpty() }

private fun encodeFiles(files: List<SkillFile>): String =
    files.joinToString("\n") { file -> "${file.path}\t${file.sizeBytes}" }

private fun decodeFiles(raw: String): List<SkillFile> =
    raw.split('\n')
        .filter { it.isNotEmpty() }
        .map { line ->
            val separator = line.lastIndexOf('\t')
            SkillFile(
                path = line.substring(0, separator),
                sizeBytes = line.substring(separator + 1).toLong(),
            )
        }
