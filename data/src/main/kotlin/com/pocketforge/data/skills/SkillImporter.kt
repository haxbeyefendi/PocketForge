package com.pocketforge.data.skills

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.pocketforge.skills.install.SkillArchiveReader
import com.pocketforge.skills.install.SkillImportLimits
import com.pocketforge.skills.install.SkillImportProblem
import com.pocketforge.skills.install.SkillImportResult
import com.pocketforge.skills.install.SkillImportValidator
import com.pocketforge.skills.install.SkillPaths
import com.pocketforge.skills.model.SkillSource
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface SkillImporter {
    suspend fun importArchive(uri: Uri): SkillImportResult
    suspend fun importFolder(uri: Uri): SkillImportResult
}

class AndroidSkillImporter(
    private val context: Context,
    private val limits: SkillImportLimits = SkillImportLimits(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SkillImporter {

    private val archiveReader = SkillArchiveReader(limits)
    private val validator = SkillImportValidator(limits)

    override suspend fun importArchive(uri: Uri): SkillImportResult = withContext(ioDispatcher) {
        val stream = try {
            context.contentResolver.openInputStream(uri)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
        if (stream == null) {
            return@withContext invalid(SkillImportProblem.READ_FAILED)
        }
        stream.use { archiveReader.read(it, SkillSource.LOCAL_ARCHIVE) }
    }

    override suspend fun importFolder(uri: Uri): SkillImportResult = withContext(ioDispatcher) {
        val root = DocumentFile.fromTreeUri(context, uri)
            ?: return@withContext invalid(SkillImportProblem.READ_FAILED)
        val files = LinkedHashMap<String, ByteArray>()
        val problem = try {
            collect(root, prefix = "", out = files)
        } catch (_: IOException) {
            SkillImportProblem.READ_FAILED
        } catch (_: SecurityException) {
            SkillImportProblem.READ_FAILED
        }
        if (problem != null) {
            return@withContext invalid(problem)
        }
        validator.validate(files, SkillSource.LOCAL_FOLDER)
    }

    private fun collect(
        directory: DocumentFile,
        prefix: String,
        out: MutableMap<String, ByteArray>,
    ): SkillImportProblem? {
        for (child in directory.listFiles()) {
            val name = child.name ?: return SkillImportProblem.READ_FAILED
            val relative = if (prefix.isEmpty()) name else "$prefix/$name"
            if (!SkillPaths.isSafeRelative(relative)) {
                return SkillImportProblem.UNSAFE_PATH
            }
            if (child.isDirectory) {
                val problem = collect(child, relative, out)
                if (problem != null) return problem
            } else {
                if (out.size >= limits.maxFiles) {
                    return SkillImportProblem.TOO_MANY_FILES
                }
                val stream = (try {
                    context.contentResolver.openInputStream(child.uri)
                } catch (_: IOException) {
                    null
                } catch (_: SecurityException) {
                    null
                }) ?: return SkillImportProblem.READ_FAILED

                val bytes = stream.use { it.readBounded(limits.maxFileBytes) }
                    ?: return SkillImportProblem.TOO_LARGE
                out[relative] = bytes
                if (out.values.sumOf { it.size.toLong() } > limits.maxTotalBytes) {
                    return SkillImportProblem.TOO_LARGE
                }
            }
        }
        return null
    }
}

private fun invalid(problem: SkillImportProblem) =
    SkillImportResult.Invalid(listOf(problem))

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
