package com.pocketforge.app.ui.skills

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.pocketforge.app.R
import com.pocketforge.app.ui.components.PocketForgeIconTextButton
import com.pocketforge.app.ui.icons.PocketForgeIcons
import com.pocketforge.skills.install.SkillDraft
import com.pocketforge.skills.model.SkillCapability
import com.pocketforge.skills.model.SkillPermission

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillReviewScreen(
    draft: SkillDraft,
    isInstalling: Boolean,
    onCancel: () -> Unit,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val needsAllFilesAccess = SkillPermission.ALL_FILES_ACCESS in draft.requestedPermissions ||
        SkillCapability.ACCESS_EXTERNAL_STORAGE in draft.requiredCapabilities
    val requestsApkInstall = SkillPermission.INSTALL_APK in draft.requestedPermissions ||
        SkillCapability.INSTALL_PACKAGES in draft.requiredCapabilities
    val mayRunCommands = SkillCapability.RUN_COMMANDS in draft.requiredCapabilities ||
        SkillPermission.RUN_APPROVED_COMMANDS in draft.requestedPermissions

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.skills_review_title)) },
                navigationIcon = { SkillBackButton(onClick = onCancel) },
            )
        },
        bottomBar = {
            SkillReviewActions(
                isInstalling = isInstalling,
                onCancel = onCancel,
                onInstall = onInstall,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = draft.name,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(R.string.skills_version, draft.version),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                draft.author?.let { author ->
                    Text(
                        text = stringResource(R.string.skills_author, author),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            draft.description?.takeIf { it.isNotBlank() }?.let { description ->
                Text(text = description, style = MaterialTheme.typography.bodyMedium)
            }

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.skills_review_untrusted),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp),
                )
            }

            SkillSection(stringResource(R.string.skills_review_source)) {
                Text(
                    text = stringResource(draft.source.labelRes()),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            SkillSection(stringResource(R.string.skills_review_capabilities)) {
                SkillBulletList(draft.requiredCapabilities.map { stringResource(it.labelRes()) })
            }

            SkillSection(stringResource(R.string.skills_review_permissions)) {
                SkillBulletList(draft.requestedPermissions.map { stringResource(it.labelRes()) })
            }

            SkillSection(stringResource(R.string.skills_review_commands)) {
                Text(
                    text = stringResource(
                        if (mayRunCommands) {
                            R.string.skills_review_commands_yes
                        } else {
                            R.string.skills_review_commands_no
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            SkillSection(stringResource(R.string.skills_review_network)) {
                if (draft.networkEndpoints.isEmpty()) {
                    Text(
                        text = stringResource(R.string.skills_review_network_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    SkillBulletList(draft.networkEndpoints)
                }
            }

            SkillSection(stringResource(R.string.skills_review_all_files)) {
                Text(
                    text = stringResource(
                        if (needsAllFilesAccess) {
                            R.string.skills_review_requested
                        } else {
                            R.string.skills_review_not_requested
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            SkillSection(stringResource(R.string.skills_review_install_apk)) {
                Text(
                    text = stringResource(
                        if (requestsApkInstall) {
                            R.string.skills_review_requested
                        } else {
                            R.string.skills_review_not_requested
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            SkillSection(stringResource(R.string.skills_review_files)) {
                SkillFileList(draft.files)
            }

            SkillSection(stringResource(R.string.skills_review_checksum)) {
                SelectionContainer {
                    Text(
                        text = draft.checksum,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    )
                }
            }
        }
    }
}

@Composable
private fun SkillReviewActions(
    isInstalling: Boolean,
    onCancel: () -> Unit,
    onInstall: () -> Unit,
) {
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PocketForgeIconTextButton(
                label = stringResource(R.string.button_cancel),
                icon = PocketForgeIcons.Close,
                onClick = onCancel,
                modifier = Modifier.weight(1f),
                enabled = !isInstalling,
                outlined = true,
            )
            PocketForgeIconTextButton(
                label = stringResource(
                    if (isInstalling) R.string.skills_installing else R.string.skills_review_install,
                ),
                icon = PocketForgeIcons.Add,
                onClick = onInstall,
                modifier = Modifier.weight(1f),
                enabled = !isInstalling,
            )
        }
    }
}
