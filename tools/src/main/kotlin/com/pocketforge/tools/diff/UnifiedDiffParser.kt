package com.pocketforge.tools.diff

import com.pocketforge.core.model.tools.DiffHunk
import com.pocketforge.core.model.tools.DiffLine
import com.pocketforge.core.model.tools.DiffLineKind
import com.pocketforge.core.model.tools.DiffSet
import com.pocketforge.core.model.tools.FileChangeKind
import com.pocketforge.core.model.tools.FileDiff

enum class DiffParseFailure {
    EMPTY,
    NO_FILES,
    INVALID_PATH,
    MALFORMED_HUNK,
    HUNK_COUNT_MISMATCH,
}

sealed interface DiffParseResult {
    data class Success(val diff: DiffSet) : DiffParseResult
    data class Failure(val reason: DiffParseFailure) : DiffParseResult
}

class UnifiedDiffParser(private val maxLinesPerFile: Int = 1_000) {

    fun parse(patch: String): DiffParseResult {
        val normalized = patch.replace("\r\n", "\n").replace('\r', '\n')
        if (normalized.isBlank()) return DiffParseResult.Failure(DiffParseFailure.EMPTY)

        val lines = normalized.split('\n')
        val files = mutableListOf<FileDiff>()
        var index = 0
        var oldSeen = false
        var newSeen = false
        var oldDevNull = false
        var newDevNull = false
        var oldPath: String? = null
        var newPath: String? = null
        var hunks = mutableListOf<DiffHunk>()

        fun flush() {
            if (!oldSeen && !newSeen) return
            val path = newPath ?: oldPath
            if (path != null && hunks.isNotEmpty()) {
                val changeKind = when {
                    oldDevNull -> FileChangeKind.ADDED
                    newDevNull -> FileChangeKind.DELETED
                    else -> FileChangeKind.MODIFIED
                }
                val (kept, truncated) = truncate(hunks)
                files += FileDiff(path = path, changeKind = changeKind, hunks = kept, truncated = truncated)
            }
            oldSeen = false
            newSeen = false
            oldDevNull = false
            newDevNull = false
            oldPath = null
            newPath = null
            hunks = mutableListOf()
        }

        while (index < lines.size) {
            val line = lines[index]
            when {
                line.startsWith("diff --git ") -> {
                    flush()
                    index++
                }

                line.startsWith("--- ") -> {
                    flush()
                    when (val ref = headerPath(line.removePrefix("--- "))) {
                        is PathRef.Invalid -> return DiffParseResult.Failure(DiffParseFailure.INVALID_PATH)
                        is PathRef.DevNull -> {
                            oldSeen = true
                            oldDevNull = true
                        }

                        is PathRef.File -> {
                            oldSeen = true
                            oldPath = ref.value
                        }
                    }
                    index++
                }

                line.startsWith("+++ ") -> {
                    when (val ref = headerPath(line.removePrefix("+++ "))) {
                        is PathRef.Invalid -> return DiffParseResult.Failure(DiffParseFailure.INVALID_PATH)
                        is PathRef.DevNull -> {
                            newSeen = true
                            newDevNull = true
                        }

                        is PathRef.File -> {
                            newSeen = true
                            newPath = ref.value
                        }
                    }
                    index++
                }

                line.startsWith("@@") -> {
                    if (!oldSeen || !newSeen) return DiffParseResult.Failure(DiffParseFailure.MALFORMED_HUNK)
                    val header = HUNK_HEADER.matchEntire(line)
                        ?: return DiffParseResult.Failure(DiffParseFailure.MALFORMED_HUNK)
                    val oldStart = header.groupValues[1].toInt()
                    val oldCount = header.groupValues[2].takeIf { it.isNotEmpty() }?.toInt() ?: 1
                    val newStart = header.groupValues[3].toInt()
                    val newCount = header.groupValues[4].takeIf { it.isNotEmpty() }?.toInt() ?: 1

                    val hunkLines = mutableListOf<DiffLine>()
                    var oldConsumed = 0
                    var newConsumed = 0
                    var oldNumber = oldStart
                    var newNumber = newStart
                    index++
                    while (index < lines.size && (oldConsumed < oldCount || newConsumed < newCount)) {
                        val raw = lines[index]
                        if (raw.startsWith("\\")) {
                            index++
                            continue
                        }
                        val marker = raw.firstOrNull()
                            ?: return DiffParseResult.Failure(DiffParseFailure.MALFORMED_HUNK)
                        val text = raw.substring(1)
                        when (marker) {
                            ' ' -> {
                                hunkLines += DiffLine(DiffLineKind.CONTEXT, text, oldNumber, newNumber)
                                oldNumber++
                                newNumber++
                                oldConsumed++
                                newConsumed++
                            }

                            '-' -> {
                                hunkLines += DiffLine(DiffLineKind.REMOVED, text, oldNumber, null)
                                oldNumber++
                                oldConsumed++
                            }

                            '+' -> {
                                hunkLines += DiffLine(DiffLineKind.ADDED, text, null, newNumber)
                                newNumber++
                                newConsumed++
                            }

                            else -> return DiffParseResult.Failure(DiffParseFailure.MALFORMED_HUNK)
                        }
                        index++
                    }
                    if (oldConsumed != oldCount || newConsumed != newCount) {
                        return DiffParseResult.Failure(DiffParseFailure.HUNK_COUNT_MISMATCH)
                    }
                    hunks += DiffHunk(
                        oldStart = oldStart,
                        oldCount = oldCount,
                        newStart = newStart,
                        newCount = newCount,
                        lines = hunkLines,
                    )
                }

                else -> index++
            }
        }
        flush()
        if (files.isEmpty()) return DiffParseResult.Failure(DiffParseFailure.NO_FILES)
        return DiffParseResult.Success(DiffSet(files))
    }

    private fun truncate(hunks: List<DiffHunk>): Pair<List<DiffHunk>, Boolean> {
        val total = hunks.sumOf { it.lines.size }
        if (total <= maxLinesPerFile) return hunks to false
        var remaining = maxLinesPerFile
        val kept = mutableListOf<DiffHunk>()
        for (hunk in hunks) {
            if (remaining <= 0) break
            if (hunk.lines.size <= remaining) {
                kept += hunk
                remaining -= hunk.lines.size
            } else {
                kept += hunk.copy(lines = hunk.lines.take(remaining))
                remaining = 0
            }
        }
        return kept to true
    }

    private sealed interface PathRef {
        data object DevNull : PathRef
        data class File(val value: String) : PathRef
        data object Invalid : PathRef
    }

    private fun headerPath(raw: String): PathRef {
        val value = raw.substringBefore('\t').trim()
        if (value == "/dev/null") return PathRef.DevNull
        val stripped = when {
            value.startsWith("a/") -> value.removePrefix("a/")
            value.startsWith("b/") -> value.removePrefix("b/")
            else -> value
        }
        return if (isSafeRelativePath(stripped)) PathRef.File(stripped) else PathRef.Invalid
    }

    private fun isSafeRelativePath(path: String): Boolean {
        if (path.isBlank()) return false
        if (path.startsWith('/') || path.startsWith('\\')) return false
        if (path.contains('\\') || path.contains(':')) return false
        if (path.any { it.isISOControl() }) return false
        return path.split('/').none { it.isEmpty() || it == "." || it == ".." }
    }

    private companion object {
        val HUNK_HEADER = Regex("""^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@.*$""")
    }
}
