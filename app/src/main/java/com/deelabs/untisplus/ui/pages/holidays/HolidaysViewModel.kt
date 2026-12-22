package com.deelabs.untisplus.ui.pages.holidays

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deelabs.untisplus.data.repository.MasterDataRepository
import com.deelabs.untisplus.ui.navigation.AppNavigator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

enum class HolidayStatus { PAST, ONGOING, UPCOMING }

data class HolidayItem(
	val id: Long,
	val name: String,
	val startDate: LocalDate,
	val endDate: LocalDate,
	val days: Int,
	val status: HolidayStatus,
	val daysUntilStart: Int?,
	val daysRemaining: Int?,
	val schoolYear: String?,
)

data class SchoolYearInfo(
	val name: String,
	val startDate: LocalDate,
	val endDate: LocalDate,
	val days: Int,
	val status: HolidayStatus,
	val daysUntilStart: Int?,
	val daysRemaining: Int?,
)

data class HolidaysUiState(
	val today: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault()),
	val holidays: List<HolidayItem> = emptyList(),
	val currentHoliday: HolidayItem? = null,
	val nextHoliday: HolidayItem? = null,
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
		val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
		val years = masterDataRepository.schoolYears().sortedBy { it.startDate }
		val userData = masterDataRepository.userData
		val holidays = userData?.holidays.orEmpty()
			.filter { holiday -> holiday.startDate != null && holiday.endDate != null && holiday.startDate!! <= holiday.endDate!! }
			.mapNotNull { holiday ->
				val start = holiday.startDate ?: return@mapNotNull null
				val end = holiday.endDate ?: return@mapNotNull null
				val status = when {
					today > end -> HolidayStatus.PAST
					today < start -> HolidayStatus.UPCOMING
					else -> HolidayStatus.ONGOING
				}
				val yearName = years.firstOrNull { it.startDate <= start && end <= it.endDate }?.name
				HolidayItem(
					id = holiday.id,
					name = holiday.longName.takeIf { it.isNotBlank() } ?: holiday.name,
					startDate = start,
					endDate = end,
					days = daysBetweenInclusive(start, end),
					status = status,
					daysUntilStart = if (today < start) daysBetweenInclusive(today, start) - 1 else null,
					daysRemaining = if (status != HolidayStatus.PAST) daysBetweenInclusive(today, end) else null,
					schoolYear = yearName,
				)
			}
			.sortedWith(compareBy<HolidayItem> { it.startDate }.thenBy { it.id })
			.distinctBy { listOf(it.name, it.startDate, it.endDate) }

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
				daysUntilStart = if (today < year.startDate) daysBetweenInclusive(today, year.startDate) - 1 else null,
				daysRemaining = if (status != HolidayStatus.PAST) daysBetweenInclusive(today, year.endDate) else null,
			)
		}

		_state.value = HolidaysUiState(
			today = today,
			holidays = holidays,
			currentHoliday = holidays.firstOrNull { it.status == HolidayStatus.ONGOING },
			nextHoliday = holidays.firstOrNull { it.status == HolidayStatus.UPCOMING },
			schoolYears = schoolYearInfos,
		)
	}

	fun goBack() = navigator.popBackStack()

	private fun daysBetweenInclusive(from: LocalDate, to: LocalDate): Int =
		(to.toEpochDays() - from.toEpochDays() + 1).toInt().coerceAtLeast(1)
}
