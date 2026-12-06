package com.pocketforge.app.ui.approval

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.pocketforge.app.R
import com.pocketforge.app.ui.components.PocketForgeIconButton
import com.pocketforge.app.ui.icons.PocketForgeIcons
import com.pocketforge.core.model.tools.DiffHunk
import com.pocketforge.core.model.tools.DiffLineKind
import com.pocketforge.core.model.tools.DiffSet
import com.pocketforge.core.model.tools.FileChangeKind
import com.pocketforge.core.model.tools.FileDiff

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiffReviewScreen(
    diff: DiffSet,
    onBack: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.diff_title)) },
                navigationIcon = {
                    PocketForgeIconButton(
                        icon = PocketForgeIcons.Back,
                        contentDescription = stringResource(R.string.action_back),
                        onClick = onBack,
                    )
                },
            )
        },
        bottomBar = { ApprovalActions(onApprove = onApprove, onReject = onReject) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "summary") { DiffSummary(diff = diff) }
            if (diff.isEmpty) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.diff_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            diff.files.forEach { file ->
                item(key = "file:${file.path}") { FileHeaderItem(file = file) }
                file.hunks.forEachIndexed { index, hunk ->
                    item(key = "hunk:${file.path}:$index") { DiffHunkBlock(hunk = hunk) }
                }
            }
        }
    }
}

@Composable
private fun DiffSummary(diff: DiffSet) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = pluralStringResource(
                R.plurals.diff_file_count,
                diff.files.size,
                diff.files.size,
            ),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.diff_added_lines, diff.addedLines),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            text = stringResource(R.string.diff_removed_lines, diff.removedLines),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun FileHeaderItem(file: FileDiff) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = file.path,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f),
            )
            if (file.changeKind != FileChangeKind.MODIFIED) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (file.changeKind == FileChangeKind.ADDED) {
                                R.string.diff_new_file
                            } else {
                                R.string.diff_deleted_file
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.diff_added_lines, file.addedLines),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                text = stringResource(R.string.diff_removed_lines, file.removedLines),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelMedium,
            )
            if (file.truncated) {
                Text(
                    text = stringResource(R.string.diff_truncated),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun DiffHunkBlock(hunk: DiffHunk) {
    val addedColor = MaterialTheme.colorScheme.primary
    val removedColor = MaterialTheme.colorScheme.error
    val contextColor = MaterialTheme.colorScheme.onSurface
    val text = remember(hunk, addedColor, removedColor, contextColor) {
        hunk.toAnnotatedString(addedColor, removedColor, contextColor)
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                softWrap = false,
            )
        }
    }
}

private fun DiffHunk.toAnnotatedString(added: Color, removed: Color, context: Color): AnnotatedString =
    buildAnnotatedString {
        withStyle(SpanStyle(color = context.copy(alpha = 0.7f))) {
            append("@@ -$oldStart,$oldCount +$newStart,$newCount @@")
            append('\n')
        }
        lines.forEach { line ->
            val color = when (line.kind) {
                DiffLineKind.ADDED -> added
                DiffLineKind.REMOVED -> removed
                DiffLineKind.CONTEXT -> context
            }
            withStyle(SpanStyle(color = color)) {
                append(line.oldLineNumber?.toString()?.padStart(4) ?: "    ")
                append(' ')
                append(line.newLineNumber?.toString()?.padStart(4) ?: "    ")
                append(' ')
                append(
                    when (line.kind) {
                        DiffLineKind.ADDED -> '+'
                        DiffLineKind.REMOVED -> '-'
                        DiffLineKind.CONTEXT -> ' '
                    },
                )
                append(' ')
                append(line.text)
                append('\n')
            }
        }
    }
