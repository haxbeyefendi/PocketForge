package com.pocketforge.app.ui.chat

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pocketforge.app.R
import com.pocketforge.app.ui.icons.PocketForgeIcons
import com.pocketforge.core.model.chat.ReasoningEffort

/** Compact entry point for the five-stop effort control. */
@Composable
fun EffortBar(
    effort: ReasoningEffort,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onClick,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Icon(
                imageVector = PocketForgeIcons.Effort,
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize),
            )
            Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
            Text(
                text = stringResource(R.string.effort_label, stringResource(effort.labelRes())),
            )
        }
    }
}

/**
 * Discrete five-stop selector. Choosing a level only updates the setting;
 * it never sends a request.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EffortSheet(
    selected: ReasoningEffort,
    onSelect: (ReasoningEffort) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.effort_sheet_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.height(4.dp))
            ReasoningEffort.entries.forEach { effort ->
                val isSelected = effort == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = isSelected,
                            onClick = { onSelect(effort) },
                            role = Role.RadioButton,
                        )
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = isSelected, onClick = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(effort.labelRes()),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(effort.descriptionRes()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (selected == ReasoningEffort.XHIGH || selected == ReasoningEffort.MAX) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.effort_warning),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
    }
}

@StringRes
fun ReasoningEffort.labelRes(): Int = when (this) {
    ReasoningEffort.LOW -> R.string.effort_low
    ReasoningEffort.MEDIUM -> R.string.effort_medium
    ReasoningEffort.HIGH -> R.string.effort_high
    ReasoningEffort.XHIGH -> R.string.effort_xhigh
    ReasoningEffort.MAX -> R.string.effort_max
}

@StringRes
fun ReasoningEffort.descriptionRes(): Int = when (this) {
    ReasoningEffort.LOW -> R.string.effort_low_description
    ReasoningEffort.MEDIUM -> R.string.effort_medium_description
    ReasoningEffort.HIGH -> R.string.effort_high_description
    ReasoningEffort.XHIGH -> R.string.effort_xhigh_description
    ReasoningEffort.MAX -> R.string.effort_max_description
}
