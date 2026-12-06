package com.pocketforge.app.ui.skills

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pocketforge.app.R
import com.pocketforge.app.ui.components.PocketForgeIconTextButton
import com.pocketforge.app.ui.icons.PocketForgeIcons
import com.pocketforge.skills.model.Skill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillDetailScreen(
    skill: Skill,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onUninstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val toggleDescription = stringResource(R.string.skills_toggle, skill.name)
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = skill.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { SkillBackButton(onClick = onBack) },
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SkillTrustBadge(trustLevel = skill.trustLevel)
                Text(
                    text = stringResource(
                        if (skill.isEnabled) R.string.skills_status_enabled else R.string.skills_status_disabled,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            skill.description?.takeIf { it.isNotBlank() }?.let { description ->
                Text(text = description, style = MaterialTheme.typography.bodyMedium)
            }

            SkillDetailRow(
                label = stringResource(R.string.skills_version_label),
                value = skill.version,
            )
            skill.author?.let { author ->
                SkillDetailRow(
                    label = stringResource(R.string.skills_author_label),
                    value = author,
                )
            }
            SkillDetailRow(
                label = stringResource(R.string.skills_review_source),
                value = stringResource(skill.source.labelRes()),
            )
            skill.installedAt?.let { installedAt ->
                SkillDetailRow(
                    label = stringResource(R.string.skills_installed_label),
                    value = formatSkillInstalledAt(installedAt),
                )
            }

            SkillSection(stringResource(R.string.skills_review_capabilities)) {
                SkillBulletList(skill.requiredCapabilities.map { stringResource(it.labelRes()) })
            }

            SkillSection(stringResource(R.string.skills_review_permissions)) {
                SkillBulletList(skill.requestedPermissions.map { stringResource(it.labelRes()) })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.skills_detail_enable),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = skill.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.semantics { contentDescription = toggleDescription },
                )
            }

            SkillSection(stringResource(R.string.skills_review_files)) {
                SkillFileList(skill.files)
            }

            skill.checksum?.let { checksum ->
                SkillSection(stringResource(R.string.skills_review_checksum)) {
                    SelectionContainer {
                        Text(
                            text = checksum,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        )
                    }
                }
            }

            PocketForgeIconTextButton(
                label = stringResource(R.string.skills_uninstall),
                icon = PocketForgeIcons.Delete,
                onClick = onUninstall,
                modifier = Modifier.fillMaxWidth(),
                destructive = true,
                outlined = true,
            )
        }
    }
}
