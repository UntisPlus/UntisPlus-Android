package com.deelabs.untisplus.ui.pages.holidays

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deelabs.untisplus.data.repository.MasterDataRepository
import com.deelabs.untisplus.ui.navigation.AppNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

enum class HolidayStatus { PAST, ONGOING, UPCOMING }

data class SchoolYearInfo(
	val name: String,
	val startDate: LocalDate,
	val endDate: LocalDate,
	val days: Int,
	val status: HolidayStatus,
	val daysRemaining: Int?,
	val progress: Float,
)

data class HolidaysUiState(
	val loading: Boolean = true,
	val today: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault()),
	val calendar: FreeCalendar = FreeCalendar.EMPTY,
	val currentStretch: FreeStretch? = null,
	val nextFerien: FreeStretch? = null,
	val schoolDaysUntilNextFerien: Int = 0,
	val stretches: List<FreeStretch> = emptyList(),
	val schoolYears: List<SchoolYearInfo> = emptyList(),
)

class HolidaysViewModel constructor(
	private val masterDataRepository: MasterDataRepository,
	private val navigator: AppNavigator,
) : ViewModel() {
	private val _state = MutableStateFlow(HolidaysUiState())
	val state: StateFlow<HolidaysUiState> = _state

	init {
		viewModelScope.launch { load() }
	}

	private suspend fun load() {
		_state.update { it.copy(loading = true) }
		runCatching { withContext(Dispatchers.Default) { computeState() } }
			.onSuccess { _state.value = it.copy(loading = false) }
			.onFailure { error ->
				android.util.Log.w("HolidaysViewModel", "Failed to load holidays", error)
				_state.update { it.copy(loading = false) }
			}
	}

	private suspend fun computeState(): HolidaysUiState {
		val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
		val years = masterDataRepository.schoolYears().sortedBy { it.startDate }
		val holidayEntities = masterDataRepository.holidays()
		val dated = holidayEntities.mapNotNull { h ->
			val start = h.startDate ?: return@mapNotNull null
			val end = h.endDate ?: return@mapNotNull null
			start to end
		}
		val rangeStart = listOfNotNull(years.minOfOrNull { it.startDate }, dated.minOfOrNull { it.first }).minOrNull()
			?: today.minus(1, DateTimeUnit.YEAR)
		val rangeEnd = listOfNotNull(years.maxOfOrNull { it.endDate }, dated.maxOfOrNull { it.second }).maxOrNull()
			?: today.plus(2, DateTimeUnit.YEAR)
		val calendar = FreeCalendar.build(holidayEntities, rangeStart..rangeEnd)

		val nextFerien = calendar.nextFerien(today)
		val schoolDaysUntil = if (nextFerien != null) calendar.schoolDaysBetween(today, nextFerien.start) else 0
		val schoolYearInfos = years.map { year ->
			val status = when {
				today > year.endDate -> HolidayStatus.PAST
				today < year.startDate -> HolidayStatus.UPCOMING
				else -> HolidayStatus.ONGOING
			}
			SchoolYearInfo(
				name = year.name,
				startDate = year.startDate,
				endDate = year.endDate,
				days = daysBetweenInclusive(year.startDate, year.endDate),
				status = status,
				daysRemaining = if (status != HolidayStatus.PAST) daysBetweenInclusive(today, year.endDate) else null,
				progress = calendar.schoolYearProgress(today, year.startDate, year.endDate),
			)
		}

		return HolidaysUiState(
			loading = false,
			today = today,
			calendar = calendar,
			currentStretch = calendar.stretchAt(today),
			nextFerien = nextFerien,
			schoolDaysUntilNextFerien = schoolDaysUntil,
			stretches = calendar.stretches().sortedWith(
				compareBy<FreeStretch> { it.end < today }.thenBy { if (it.end < today) -it.start.toEpochDays() else it.start.toEpochDays() }
			),
			schoolYears = schoolYearInfos,
		)
	}

	fun goBack() = navigator.popBackStack()

	private fun daysBetweenInclusive(from: LocalDate, to: LocalDate): Int =
		(to.toEpochDays() - from.toEpochDays() + 1).toInt().coerceAtLeast(1)
}
