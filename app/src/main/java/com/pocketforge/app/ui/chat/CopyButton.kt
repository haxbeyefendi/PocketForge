package com.pocketforge.app.ui.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import com.pocketforge.app.R
import com.pocketforge.app.ui.components.PocketForgeIconButton
import com.pocketforge.app.ui.icons.PocketForgeIcons
import kotlinx.coroutines.delay

/**
 * Copies [text] to the clipboard and briefly swaps to a confirmation glyph.
 * The confirmation is announced through a polite live region.
 */
@Composable
fun CopyButton(
    text: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(COPIED_INDICATOR_MILLIS)
            copied = false
        }
    }

    PocketForgeIconButton(
        icon = if (copied) PocketForgeIcons.Approve else PocketForgeIcons.Copy,
        contentDescription = if (copied) {
            stringResource(R.string.action_copied)
        } else {
            contentDescription
        },
        onClick = {
            clipboard.setText(AnnotatedString(text))
            copied = true
        },
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

private const val COPIED_INDICATOR_MILLIS = 1_500L
