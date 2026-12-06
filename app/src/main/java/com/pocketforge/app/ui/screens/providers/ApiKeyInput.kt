package com.pocketforge.app.ui.screens.providers

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pocketforge.app.R
import com.pocketforge.app.ui.components.ApiKeyVisibilityButton
import kotlinx.coroutines.delay

/**
 * Secret input for BYOK provider keys.
 *
 * Plaintext is held by the caller only for the lifetime of the editor. The value
 * is masked by default, reveal is temporary, and the selection toolbar exposes
 * only Paste. The caller clears its value when the editor session ends.
 */
@Composable
fun ApiKeyInput(
    value: String,
    onValueChange: (String) -> Unit,
    revealed: Boolean,
    onRevealedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    supportingText: String? = null,
    enabled: Boolean = true,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnRevealedChange by rememberUpdatedState(onRevealedChange)

    LaunchedEffect(revealed) {
        if (revealed) {
            delay(KEY_REVEAL_TIMEOUT_MILLIS)
            currentOnRevealedChange(false)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                currentOnRevealedChange(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val helper: (@Composable () -> Unit)? = when {
        errorText != null -> {
            {
                Text(
                    text = errorText,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        supportingText != null -> {
            { Text(text = supportingText) }
        }
        else -> null
    }

    val revealSemantics = if (revealed) {
        Modifier
    } else {
        Modifier.semantics { password() }
    }

    val toolbar = LocalTextToolbar.current
    val pasteOnlyToolbar = remember(toolbar) { PasteOnlyTextToolbar(toolbar) }

    CompositionLocalProvider(
        LocalTextToolbar provides pasteOnlyToolbar,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    if (!focusState.isFocused) {
                        currentOnRevealedChange(false)
                    }
                }
                .onPreviewKeyEvent { event ->
                    event.type == KeyEventType.KeyDown &&
                        event.isCtrlPressed &&
                        event.key in BLOCKED_SHORTCUTS
                }
                .then(revealSemantics),
            enabled = enabled,
            label = { Text(text = label) },
            singleLine = true,
            isError = errorText != null,
            supportingText = helper,
            visualTransformation = if (revealed) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
            ),
            trailingIcon = {
                ApiKeyVisibilityButton(
                    isVisible = revealed,
                    onToggle = { onRevealedChange(!revealed) },
                )
            },
        )
    }
}

private const val KEY_REVEAL_TIMEOUT_MILLIS = 10_000L

private val BLOCKED_SHORTCUTS = setOf(Key.C, Key.X, Key.A)

/**
 * Wraps the platform text toolbar and exposes Paste only. Copy, Cut and
 * Select-all callbacks are dropped, so the selection menu cannot export the key.
 */
private class PasteOnlyTextToolbar(
    private val delegate: TextToolbar,
) : TextToolbar {

    override val status: TextToolbarStatus
        get() = delegate.status

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) {
        val paste = onPasteRequested
        if (paste == null) {
            delegate.hide()
        } else {
            delegate.showMenu(rect, null, paste, null, null)
        }
    }

    override fun hide() {
        delegate.hide()
    }
}
