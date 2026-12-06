package com.pocketforge.skills.repository

import com.pocketforge.skills.install.SkillDraft
import com.pocketforge.skills.model.Skill
import kotlinx.coroutines.flow.Flow

interface SkillRepository {
    val skills: Flow<List<Skill>>

    suspend fun install(draft: SkillDraft): Skill

    suspend fun setEnabled(skillId: String, enabled: Boolean): Boolean

    suspend fun uninstall(skillId: String): Boolean
}
