package com.pocketforge.core.model.tools

enum class DiffLineKind {
    CONTEXT,
    ADDED,
    REMOVED,
}

data class DiffLine(
    val kind: DiffLineKind,
    val text: String,
    val oldLineNumber: Int?,
    val newLineNumber: Int?,
)

data class DiffHunk(
    val oldStart: Int,
    val oldCount: Int,
    val newStart: Int,
    val newCount: Int,
    val lines: List<DiffLine>,
)

enum class FileChangeKind {
    ADDED,
    MODIFIED,
    DELETED,
}

data class FileDiff(
    val path: String,
    val changeKind: FileChangeKind,
    val hunks: List<DiffHunk>,
    val truncated: Boolean = false,
) {
    val addedLines: Int
        get() = hunks.sumOf { hunk -> hunk.lines.count { it.kind == DiffLineKind.ADDED } }

    val removedLines: Int
        get() = hunks.sumOf { hunk -> hunk.lines.count { it.kind == DiffLineKind.REMOVED } }
}

data class DiffSet(val files: List<FileDiff>) {
    val addedLines: Int
        get() = files.sumOf { it.addedLines }

    val removedLines: Int
        get() = files.sumOf { it.removedLines }

    val isEmpty: Boolean
        get() = files.isEmpty()
}
