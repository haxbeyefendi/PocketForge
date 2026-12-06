package com.pocketforge.app.ui.skills

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketforge.data.skills.SkillImporter
import com.pocketforge.skills.install.SkillImportProblem
import com.pocketforge.skills.install.SkillImportResult
import com.pocketforge.skills.model.SkillTrustLevel
import com.pocketforge.skills.repository.SkillRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SkillsViewModel(
    private val repository: SkillRepository,
    private val importer: SkillImporter,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SkillsUiState())
    val uiState: StateFlow<SkillsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.skills.collect { skills ->
                _uiState.update { current ->
                    current.copy(
                        skills = skills,
                        isLoading = false,
                        selectedSkillId = current.selectedSkillId
                            ?.takeIf { id -> skills.any { it.id == id } },
                        pendingEnableId = current.pendingEnableId
                            ?.takeIf { id -> skills.any { it.id == id } },
                        uninstallSkillId = current.uninstallSkillId
                            ?.takeIf { id -> skills.any { it.id == id } },
                    )
                }
            }
        }
    }

    fun selectSkill(skillId: String) {
        _uiState.update { it.copy(selectedSkillId = skillId) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedSkillId = null) }
    }

    fun importArchive(uri: Uri) {
        importSkill { importer.importArchive(uri) }
    }

    fun importFolder(uri: Uri) {
        importSkill { importer.importFolder(uri) }
    }

    private fun importSkill(source: suspend () -> SkillImportResult) {
        if (_uiState.value.isImporting) return
        _uiState.update { it.copy(isImporting = true, importProblems = emptyList()) }
        viewModelScope.launch {
            val result = try {
                source()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                SkillImportResult.Invalid(listOf(SkillImportProblem.READ_FAILED))
            }
            _uiState.update { current ->
                when (result) {
                    is SkillImportResult.Ready -> {
                        if (current.skills.any { it.id == result.draft.id }) {
                            current.copy(
                                isImporting = false,
                                importProblems = listOf(SkillImportProblem.ALREADY_INSTALLED),
                            )
                        } else {
                            current.copy(isImporting = false, pendingDraft = result.draft)
                        }
                    }

                    is SkillImportResult.Invalid -> current.copy(
                        isImporting = false,
                        importProblems = result.problems,
                    )
                }
            }
        }
    }

    fun cancelPendingImport() {
        _uiState.update { it.copy(pendingDraft = null) }
    }

    fun installPending() {
        val draft = _uiState.value.pendingDraft ?: return
        if (_uiState.value.isInstalling) return
        _uiState.update { it.copy(isInstalling = true) }
        viewModelScope.launch {
            try {
                repository.install(draft)
                _uiState.update { it.copy(pendingDraft = null, isInstalling = false) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _uiState.update { it.copy(isInstalling = false, installFailed = true) }
            }
        }
    }

    fun dismissInstallFailure() {
        _uiState.update { it.copy(installFailed = false) }
    }

    fun dismissImportProblems() {
        _uiState.update { it.copy(importProblems = emptyList()) }
    }

    fun dismissActionFailure() {
        _uiState.update { it.copy(actionFailed = false) }
    }

    fun requestSetEnabled(skillId: String, enabled: Boolean) {
        val skill = _uiState.value.skills.firstOrNull { it.id == skillId } ?: return
        if (enabled && skill.trustLevel == SkillTrustLevel.UNTRUSTED &&
            skill.requestedPermissions.isNotEmpty()
        ) {
            _uiState.update { it.copy(pendingEnableId = skillId) }
        } else {
            applyEnabled(skillId, enabled)
        }
    }

    fun confirmEnable() {
        val skillId = _uiState.value.pendingEnableId ?: return
        _uiState.update { it.copy(pendingEnableId = null) }
        applyEnabled(skillId, enabled = true)
    }

    fun cancelEnable() {
        _uiState.update { it.copy(pendingEnableId = null) }
    }

    private fun applyEnabled(skillId: String, enabled: Boolean) {
        viewModelScope.launch {
            try {
                repository.setEnabled(skillId, enabled)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _uiState.update { it.copy(actionFailed = true) }
            }
        }
    }

    fun requestUninstall(skillId: String) {
        _uiState.update { it.copy(uninstallSkillId = skillId) }
    }

    fun cancelUninstall() {
        _uiState.update { it.copy(uninstallSkillId = null) }
    }

    fun confirmUninstall() {
        val skillId = _uiState.value.uninstallSkillId ?: return
        _uiState.update { it.copy(uninstallSkillId = null) }
        viewModelScope.launch {
            try {
                repository.uninstall(skillId)
                _uiState.update { current ->
                    if (current.selectedSkillId == skillId) {
                        current.copy(selectedSkillId = null)
                    } else {
                        current
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _uiState.update { it.copy(actionFailed = true) }
            }
        }
    }
}
