package com.deelabs.untisplus.ui.pages.parentsday

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deelabs.untisplus.api.model.response.ParentDayAppointmentsResult
import com.deelabs.untisplus.api.model.untis.enumeration.Right
import com.deelabs.untisplus.data.repository.MasterDataRepository
import com.deelabs.untisplus.data.repository.UserRepository
import com.deelabs.untisplus.domain.GetParentDayAppointmentsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ParentDayViewModel constructor(
	private val userRepository: UserRepository,
	internal val masterDataRepository: MasterDataRepository,
	private val getParentDayAppointments: GetParentDayAppointmentsUseCase,
) : ViewModel() {
	private val _state = MutableStateFlow<ParentDayUiState>(ParentDayUiState.Loading)
	val state: StateFlow<ParentDayUiState> = _state.asStateFlow()

	/** Parents' day is available when the server grants the right. */
	val isAvailable: Boolean
		get() = userRepository.currentUser?.userData
			?.let { Right.R_PARENTSDAY in it.rights.orEmpty() } == true

	fun load() {
		if (!isAvailable) {
			_state.value = ParentDayUiState.Unavailable
			return
		}
		_state.value = ParentDayUiState.Loading
		viewModelScope.launch {
			_state.value = getParentDayAppointments()
				.fold(
					onSuccess = { ParentDayUiState.Success(it) },
					onFailure = { ParentDayUiState.Error(it) }
				)
		}
	}
}

sealed interface ParentDayUiState {
	data object Loading : ParentDayUiState

	data object Unavailable : ParentDayUiState

	data class Success(val result: ParentDayAppointmentsResult) : ParentDayUiState

	data class Error(val throwable: Throwable) : ParentDayUiState
}
