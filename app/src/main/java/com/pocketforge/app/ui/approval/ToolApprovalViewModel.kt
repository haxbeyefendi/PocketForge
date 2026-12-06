package com.pocketforge.app.ui.approval

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketforge.agent.approval.ToolApprovalCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ToolApprovalViewModel(private val coordinator: ToolApprovalCoordinator) : ViewModel() {

    private val mutableState = MutableStateFlow(ToolApprovalUiState())
    val uiState: StateFlow<ToolApprovalUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            coordinator.pending.collect { request ->
                mutableState.update { state ->
                    val stillReviewing = state.isReviewingDiff &&
                        request != null &&
                        state.request?.id == request.id
                    state.copy(request = request, isReviewingDiff = stillReviewing)
                }
            }
        }
    }

    fun reviewDiff() {
        if (mutableState.value.request?.diff != null) {
            mutableState.update { it.copy(isReviewingDiff = true) }
        }
    }

    fun closeDiff() {
        mutableState.update { it.copy(isReviewingDiff = false) }
    }

    fun approve() {
        coordinator.approve()
    }

    fun reject() {
        coordinator.reject()
    }
}
