package com.pocketforge.app.ui.skills

import com.pocketforge.skills.install.SkillDraft
import com.pocketforge.skills.install.SkillImportProblem
import com.pocketforge.skills.model.Skill

data class SkillsUiState(
    val skills: List<Skill> = emptyList(),
    val isLoading: Boolean = true,
    val selectedSkillId: String? = null,
    val pendingDraft: SkillDraft? = null,
    val isImporting: Boolean = false,
    val importProblems: List<SkillImportProblem> = emptyList(),
    val isInstalling: Boolean = false,
    val installFailed: Boolean = false,
    val actionFailed: Boolean = false,
    val pendingEnableId: String? = null,
    val uninstallSkillId: String? = null,
) {
    val selectedSkill: Skill?
        get() = skills.firstOrNull { it.id == selectedSkillId }

    val pendingEnableSkill: Skill?
        get() = skills.firstOrNull { it.id == pendingEnableId }

    val uninstallSkill: Skill?
        get() = skills.firstOrNull { it.id == uninstallSkillId }
}
