package com.pocketforge.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.pocketforge.app.R
import com.pocketforge.app.ui.icons.PocketForgeIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PocketForgeTopAppBar(
    title: String,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProviderSetup: () -> Unit,
    onOpenSkills: () -> Unit,
    onOpenSafety: () -> Unit,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    TopAppBar(
        modifier = modifier,
        title = {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            if (onBack != null) {
                PocketForgeIconButton(
                    icon = PocketForgeIcons.Back,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack,
                )
            }
        },
        actions = {
            PocketForgeIconButton(
                icon = PocketForgeIcons.NewChat,
                contentDescription = stringResource(R.string.action_new_chat),
                onClick = onNewChat,
            )
            Box {
                PocketForgeIconButton(
                    icon = PocketForgeIcons.MoreOptions,
                    contentDescription = stringResource(R.string.action_more_options),
                    onClick = { menuExpanded = true },
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    OverflowMenuItem(
                        label = stringResource(R.string.action_settings),
                        icon = PocketForgeIcons.Settings,
                        onClick = {
                            menuExpanded = false
                            onOpenSettings()
                        },
                    )
                    OverflowMenuItem(
                        label = stringResource(R.string.action_provider_setup),
                        icon = PocketForgeIcons.ProviderSetup,
                        onClick = {
                            menuExpanded = false
                            onOpenProviderSetup()
                        },
                    )
                    OverflowMenuItem(
                        label = stringResource(R.string.action_skills),
                        icon = PocketForgeIcons.Skills,
                        onClick = {
                            menuExpanded = false
                            onOpenSkills()
                        },
                    )
                    OverflowMenuItem(
                        label = stringResource(R.string.action_safety),
                        icon = PocketForgeIcons.Safety,
                        onClick = {
                            menuExpanded = false
                            onOpenSafety()
                        },
                    )
                    OverflowMenuItem(
                        label = stringResource(R.string.action_account),
                        icon = PocketForgeIcons.Account,
                        onClick = {
                            menuExpanded = false
                            onOpenAccount()
                        },
                    )
                }
            }
        },
    )
}

@Composable
private fun OverflowMenuItem(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(text = label) },
        onClick = onClick,
        leadingIcon = {
            Icon(imageVector = icon, contentDescription = null)
        },
    )
}
