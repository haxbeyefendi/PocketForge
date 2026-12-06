package com.pocketforge.skills.install

import com.pocketforge.skills.model.SkillCapability
import com.pocketforge.skills.model.SkillFile
import com.pocketforge.skills.model.SkillPermission
import com.pocketforge.skills.model.SkillSource
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

const val SKILL_MANIFEST_FILE_NAME = "skill.json"

data class SkillImportLimits(
    val maxFiles: Int = 200,
    val maxFileBytes: Long = 1_048_576,
    val maxTotalBytes: Long = 10_485_760,
    val maxManifestBytes: Long = 65_536,
)

enum class SkillImportProblem {
    EMPTY,
    NO_MANIFEST,
    INVALID_MANIFEST,
    UNSAFE_PATH,
    DUPLICATE_PATH,
    TOO_MANY_FILES,
    TOO_LARGE,
    UNKNOWN_CAPABILITY,
    UNKNOWN_PERMISSION,
    INVALID_ENTRYPOINT,
    READ_FAILED,
    ALREADY_INSTALLED,
}

sealed interface SkillImportResult {
    data class Ready(val draft: SkillDraft) : SkillImportResult
    data class Invalid(val problems: List<SkillImportProblem>) : SkillImportResult
}

/**
 * A fully validated skill that has not been written to disk yet. [contents] holds the
 * file bytes keyed by their relative path; [files] is the same inventory for display.
 */
data class SkillDraft(
    val id: String,
    val name: String,
    val version: String,
    val author: String?,
    val description: String?,
    val entrypoint: String?,
    val requiredCapabilities: Set<SkillCapability>,
    val requestedPermissions: Set<SkillPermission>,
    val networkEndpoints: List<String>,
    val files: List<SkillFile>,
    val contents: Map<String, ByteArray>,
    val checksum: String,
    val source: SkillSource,
)

object SkillPaths {
    private const val MAX_PATH_LENGTH = 256

    fun isSafeRelative(path: String): Boolean {
        if (path.isEmpty() || path.length > MAX_PATH_LENGTH) return false
        if (path.startsWith('/') || path.startsWith('\\')) return false
        if (path.contains('\\') || path.contains(':')) return false
        if (path.any { it.isISOControl() }) return false
        val segments = path.split('/')
        return segments.none { it.isEmpty() || it == "." || it == ".." }
    }
}

/**
 * Root manifest contract for imported skill archives and folders.
 *
 * ```json
 * {
 *   "name": "Example skill",
 *   "version": "1.0.0",
 *   "author": "Optional",
 *   "description": "Optional",
 *   "entrypoint": "main.js",
 *   "capabilities": ["READ_PROJECT_FILES"],
 *   "permissions": ["READ_SELECTED_PROJECT"],
 *   "networkEndpoints": ["https://example.com/api"]
 * }
 * ```
 *
 * [name] and [version] are required. Capability and permission names map to
 * [SkillCapability] and [SkillPermission]; unknown names reject the import.
 */
@Serializable
internal data class SkillManifest(
    val name: String,
    val version: String,
    val author: String? = null,
    val description: String? = null,
    val entrypoint: String? = null,
    val capabilities: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
    val networkEndpoints: List<String> = emptyList(),
)

class SkillImportValidator(
    private val limits: SkillImportLimits = SkillImportLimits(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun validate(files: Map<String, ByteArray>, source: SkillSource): SkillImportResult {
        if (files.isEmpty()) return SkillImportResult.Invalid(listOf(SkillImportProblem.EMPTY))
        if (files.size > limits.maxFiles) {
            return SkillImportResult.Invalid(listOf(SkillImportProblem.TOO_MANY_FILES))
        }

        var totalBytes = 0L
        for ((path, bytes) in files) {
            if (!SkillPaths.isSafeRelative(path)) {
                return SkillImportResult.Invalid(listOf(SkillImportProblem.UNSAFE_PATH))
            }
            if (bytes.size.toLong() > limits.maxFileBytes) {
                return SkillImportResult.Invalid(listOf(SkillImportProblem.TOO_LARGE))
            }
            totalBytes += bytes.size
        }
        if (totalBytes > limits.maxTotalBytes) {
            return SkillImportResult.Invalid(listOf(SkillImportProblem.TOO_LARGE))
        }

        val manifestBytes = files[SKILL_MANIFEST_FILE_NAME]
            ?: return SkillImportResult.Invalid(listOf(SkillImportProblem.NO_MANIFEST))
        if (manifestBytes.size.toLong() > limits.maxManifestBytes) {
            return SkillImportResult.Invalid(listOf(SkillImportProblem.INVALID_MANIFEST))
        }

        val manifest = try {
            json.decodeFromString<SkillManifest>(manifestBytes.decodeToString())
        } catch (_: SerializationException) {
            return SkillImportResult.Invalid(listOf(SkillImportProblem.INVALID_MANIFEST))
        } catch (_: IllegalArgumentException) {
            return SkillImportResult.Invalid(listOf(SkillImportProblem.INVALID_MANIFEST))
        }

        val name = manifest.name.trim()
        val version = manifest.version.trim()
        if (name.isEmpty() || version.isEmpty()) {
            return SkillImportResult.Invalid(listOf(SkillImportProblem.INVALID_MANIFEST))
        }
        if (name.length > 80 || version.length > 40) {
            return SkillImportResult.Invalid(listOf(SkillImportProblem.INVALID_MANIFEST))
        }
        if (name.any { it.isISOControl() } || version.any { it.isISOControl() }) {
            return SkillImportResult.Invalid(listOf(SkillImportProblem.INVALID_MANIFEST))
        }

        val capabilities = mutableSetOf<SkillCapability>()
        for (raw in manifest.capabilities) {
            val capability = runCatching {
                SkillCapability.valueOf(raw.trim().uppercase(Locale.ROOT))
            }.getOrNull() ?: return SkillImportResult.Invalid(
                listOf(SkillImportProblem.UNKNOWN_CAPABILITY),
            )
            capabilities += capability
        }

        val permissions = mutableSetOf<SkillPermission>()
        for (raw in manifest.permissions) {
            val permission = runCatching {
                SkillPermission.valueOf(raw.trim().uppercase(Locale.ROOT))
            }.getOrNull() ?: return SkillImportResult.Invalid(
                listOf(SkillImportProblem.UNKNOWN_PERMISSION),
            )
            permissions += permission
        }

        val entrypoint = manifest.entrypoint?.trim()?.takeIf { it.isNotEmpty() }
        if (entrypoint != null && !SkillPaths.isSafeRelative(entrypoint)) {
            return SkillImportResult.Invalid(listOf(SkillImportProblem.INVALID_ENTRYPOINT))
        }
        if (entrypoint != null && entrypoint !in files) {
            return SkillImportResult.Invalid(listOf(SkillImportProblem.INVALID_ENTRYPOINT))
        }

        val id = slugify(name)
        if (id.isEmpty()) {
            return SkillImportResult.Invalid(listOf(SkillImportProblem.INVALID_MANIFEST))
        }

        val networkEndpoints = manifest.networkEndpoints
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.length <= 200 && it.none { char -> char.isISOControl() } }
            .take(10)

        val inventory = files.keys.sorted().map { path ->
            SkillFile(path = path, sizeBytes = files.getValue(path).size.toLong())
        }

        val draft = SkillDraft(
            id = id,
            name = name,
            version = version,
            author = manifest.author?.trim()?.takeIf { it.isNotEmpty() },
            description = manifest.description?.trim()?.takeIf { it.isNotEmpty() },
            entrypoint = entrypoint,
            requiredCapabilities = capabilities,
            requestedPermissions = permissions,
            networkEndpoints = networkEndpoints,
            files = inventory,
            contents = files.toMap(),
            checksum = sha256(files),
            source = source,
        )
        return SkillImportResult.Ready(draft)
    }

    private fun slugify(name: String): String = name
        .lowercase(Locale.ROOT)
        .map { char -> if (char in 'a'..'z' || char in '0'..'9') char else '-' }
        .joinToString("")
        .replace(Regex("-+"), "-")
        .trim('-')
        .take(64)
}

class SkillArchiveReader(
    private val limits: SkillImportLimits = SkillImportLimits(),
    private val validator: SkillImportValidator = SkillImportValidator(limits),
) {
    fun read(archive: InputStream, source: SkillSource): SkillImportResult {
        val files = LinkedHashMap<String, ByteArray>()
        var totalBytes = 0L
        try {
            ZipInputStream(archive).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) {
                        zip.closeEntry()
                        continue
                    }
                    val path = entry.name
                    if (!SkillPaths.isSafeRelative(path)) {
                        return SkillImportResult.Invalid(listOf(SkillImportProblem.UNSAFE_PATH))
                    }
                    if (files.containsKey(path)) {
                        return SkillImportResult.Invalid(listOf(SkillImportProblem.DUPLICATE_PATH))
                    }
                    if (files.size >= limits.maxFiles) {
                        return SkillImportResult.Invalid(listOf(SkillImportProblem.TOO_MANY_FILES))
                    }
                    val bytes = zip.readBounded(limits.maxFileBytes)
                        ?: return SkillImportResult.Invalid(listOf(SkillImportProblem.TOO_LARGE))
                    totalBytes += bytes.size
                    if (totalBytes > limits.maxTotalBytes) {
                        return SkillImportResult.Invalid(listOf(SkillImportProblem.TOO_LARGE))
                    }
                    files[path] = bytes
                    zip.closeEntry()
                }
            }
        } catch (_: IOException) {
            return SkillImportResult.Invalid(listOf(SkillImportProblem.READ_FAILED))
        }
        return validator.validate(files, source)
    }
}

private fun InputStream.readBounded(limit: Long): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    while (true) {
        val read = read(buffer)
        if (read < 0) break
        total += read
        if (total > limit) return null
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

private fun sha256(files: Map<String, ByteArray>): String {
    val digest = MessageDigest.getInstance("SHA-256")
    files.keys.sorted().forEach { path ->
        digest.update(path.toByteArray(Charsets.UTF_8))
        digest.update(0.toByte())
        digest.update(files.getValue(path))
        digest.update(0.toByte())
    }
    return digest.digest().joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
}
