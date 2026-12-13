package com.deelabs.untisplus.ui.pages.substitutionrequests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deelabs.untisplus.api.model.untis.substitutionplanning.SubstitutionRequestDto
import com.deelabs.untisplus.api.model.untis.substitutionplanning.SubstitutionRequestState
import com.deelabs.untisplus.api.model.untis.substitutionplanning.displayableClasses
import com.deelabs.untisplus.api.model.untis.substitutionplanning.displayableEnd
import com.deelabs.untisplus.api.model.untis.substitutionplanning.displayableRooms
import com.deelabs.untisplus.api.model.untis.substitutionplanning.displayableStart
import com.deelabs.untisplus.api.model.untis.substitutionplanning.displayableSubject
import com.deelabs.untisplus.api.model.untis.substitutionplanning.displayableTeacher
import com.deelabs.untisplus.data.repository.SubstitutionPlanningRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

data class SubstitutionRequestUi(
	val id: Long,
	val state: SubstitutionRequestState,
	val subject: String?,
	val start: LocalDateTime?,
	val end: LocalDateTime?,
	val classes: List<String>,
	val rooms: List<String>,
	val teacher: String?,
	val asked: Int?,
	val declined: Int?,
) {
	val canRespond: Boolean
		get() = state == SubstitutionRequestState.PENDING || state == SubstitutionRequestState.UNKNOWN
}

data class SubstitutionRequestsUiState(
	val loading: Boolean = true,
	val refreshing: Boolean = false,
	val error: String? = null,
	val requests: List<SubstitutionRequestUi> = emptyList(),
	val actionInProgressId: Long? = null,
) {
	val pendingCount: Int
		get() = requests.count { it.canRespond }
}

class SubstitutionRequestsViewModel constructor(
	private val substitutionPlanningRepository: SubstitutionPlanningRepository,
) : ViewModel() {
	private val _state = MutableStateFlow(SubstitutionRequestsUiState())
	val state: StateFlow<SubstitutionRequestsUiState> = _state.asStateFlow()

	/** Module availability is data-driven for accounts that can receive requests. */
	val isAvailable: Boolean
		get() = substitutionPlanningRepository.isSupportedForCurrentUser

	fun load(refresh: Boolean = false) {
		if (!isAvailable) {
			_state.update { it.copy(loading = false, refreshing = false) }
			return
		}
		_state.update {
			it.copy(
				loading = !refresh && it.requests.isEmpty(),
				refreshing = refresh,
				error = null
			)
		}
		viewModelScope.launch {
			substitutionPlanningRepository.requests()
				.onSuccess { requests ->
					_state.update {
						it.copy(
							loading = false,
							refreshing = false,
							error = null,
							requests = requests.toUi().sortedWith(
								compareBy({ it.start ?: LocalDateTime.MAX }, { it.subject.orEmpty() })
							)
						)
					}
				}
				.onFailure { throwable ->
					_state.update {
						it.copy(
							loading = false,
							refreshing = false,
							error = throwable.message
						)
					}
				}
		}
	}

	fun accept(request: SubstitutionRequestUi) = respond(request, accept = true)

	fun decline(request: SubstitutionRequestUi) = respond(request, accept = false)

	private fun respond(request: SubstitutionRequestUi, accept: Boolean) {
		if (_state.value.actionInProgressId != null) return
		_state.update { it.copy(actionInProgressId = request.id, error = null) }
		viewModelScope.launch {
			val result = if (accept) {
				substitutionPlanningRepository.accept(request.id)
			} else {
				substitutionPlanningRepository.decline(request.id)
			}
			result
				.onSuccess {
					val newState = if (accept) {
						SubstitutionRequestState.ACCEPTED
					} else {
						SubstitutionRequestState.DECLINED
					}
					_state.update { current ->
						current.copy(
							actionInProgressId = null,
							requests = current.requests.map { item ->
								if (item.id == request.id) item.copy(state = newState) else item
							}
						)
					}
					load(refresh = true)
				}
				.onFailure { throwable ->
					_state.update {
						it.copy(
							actionInProgressId = null,
							error = throwable.message
						)
					}
				}
		}
	}
}

internal fun List<SubstitutionRequestDto>.toUi(): List<SubstitutionRequestUi> =
	mapNotNull { dto ->
		val id = dto.requestId ?: return@mapNotNull null
		SubstitutionRequestUi(
			id = id,
			state = dto.state,
			subject = dto.displayableSubject(),
			start = parsePlanningDateTime(dto.displayableStart()),
			end = parsePlanningDateTime(dto.displayableEnd()),
			classes = dto.displayableClasses(),
			rooms = dto.displayableRooms(),
			teacher = dto.displayableTeacher(),
			asked = dto.periodConflict?.askTeacherStats?.asked,
			declined = dto.periodConflict?.askTeacherStats?.declined,
		)
	}

private val planningDateTimeFormatter: DateTimeFormatter =
	DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")

/**
 * The direct API serialises local date-times as ISO strings. Some deployments
 * append `Z` or a numeric offset, so parse defensively.
 */
internal fun parsePlanningDateTime(value: String?): LocalDateTime? {
	val raw = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
	runCatching { return LocalDateTime.parse(raw, planningDateTimeFormatter) }
	runCatching { return LocalDateTime.parse(raw) }
	runCatching { return OffsetDateTime.parse(raw).toLocalDateTime() }
	runCatching {
		return LocalDateTime.parse(raw.removeSuffix("Z"))
	}
	return null
}
