package com.deelabs.untisplus.ui.pages.teacherabsences

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deelabs.untisplus.api.model.proxy.AnalyticsOptions
import com.deelabs.untisplus.data.repository.LocalTeacherAbsencesRepository
import com.deelabs.untisplus.data.repository.MasterDataRepository
import com.deelabs.untisplus.ui.navigation.AppNavigator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Local-only variant of the teacher absence tracker driven by official-direct WebUntis data. */
class LocalTeacherAbsencesViewModel constructor(
	private val repository: LocalTeacherAbsencesRepository,
	private val masterDataRepository: MasterDataRepository,
	private val navigator: AppNavigator,
	clock: Clock,
) : ViewModel() {
	private val today = LocalDate.now(clock)

	private val _state = MutableStateFlow(
		TeacherAbsencesUiState(
			supported = true,
			from = today.minusDays(7),
			to = today.plusDays(14),
		)
	)
	val state: StateFlow<TeacherAbsencesUiState> = _state

	init {
		viewModelScope.launch { loadOptions() }
	}

	private suspend fun loadOptions() {
		_state.update { it.copy(loadingOptions = true, optionsError = false) }
		runCatching {
			val years = masterDataRepository.schoolYears().map { it.toTeacherAbsencesYear() }
			years to repository.options()
		}.onSuccess { (years, options) ->
			runCatching {
			val defaultYear = years.defaultYear(today)
			val defaultFrom = defaultYear?.from?.let(LocalDate::parse)
			val defaultTo = defaultYear?.to?.let(LocalDate::parse)
			val defaultTarget = options.targets.firstOrNull { it.mode == "personal" }
				?: options.targets.firstOrNull()
			val defaultMode = AnalyticsReportMode.entries.firstOrNull { mode -> options.targets.any { mode.matches(it) } }
			_state.update {
				it.copy(
					loadingOptions = false,
					options = options,
					schoolYears = years,
					selectedMode = defaultMode,
					selectedTarget = defaultTarget,
					selectedYears = defaultYear?.name?.let(::setOf).orEmpty(),
					customRange = false,
					from = defaultFrom ?: it.from,
					to = defaultTo ?: it.to,
					reports = emptyList(),
				)
			}
			}.onFailure {
				android.util.Log.w("LocalTeacherAbsences", "Failed to initialize options", it)
				_state.update { it.copy(loadingOptions = false, optionsError = true) }
			}
		}.onFailure {
			_state.update { it.copy(loadingOptions = false, optionsError = true) }
		}
	}

	fun retryOptions() = viewModelScope.launch { loadOptions() }

	fun selectMode(mode: AnalyticsReportMode) = _state.update {
		it.copy(selectedMode = mode, selectedTarget = null, searchQuery = "", reports = emptyList())
	}

	fun setSearchQuery(query: String) = _state.update { it.copy(searchQuery = query) }

	fun selectTarget(target: com.deelabs.untisplus.api.model.proxy.AnalyticsTarget) = _state.update {
		it.copy(selectedTarget = target, selectedDataSource = null, reports = emptyList(), reportError = null)
	}

	fun clearTarget() = _state.update {
		it.copy(selectedTarget = null, selectedDataSource = null, searchQuery = "", reports = emptyList())
	}

	fun toggleYear(name: String) = _state.update { state ->
		val selected = state.selectedYears
		when {
			name in selected -> state.copy(selectedYears = selected - name, reports = emptyList(), customRange = false)
			selected.size >= TEACHER_ABSENCES_MAX_YEARS -> state.copy(tooManyYears = true)
			else -> state.copy(selectedYears = selected + name, reports = emptyList(), tooManyYears = false, customRange = false)
		}
	}

	fun useSchoolYears() = _state.update { it.copy(customRange = false, reports = emptyList(), invalidRange = false) }
	fun useCustomRange() = _state.update { it.copy(customRange = true, reports = emptyList(), invalidRange = false) }
	fun setFrom(date: LocalDate) = _state.update { it.copy(from = date, invalidRange = false, reports = emptyList()) }
	fun setTo(date: LocalDate) = _state.update { it.copy(to = date, invalidRange = false, reports = emptyList()) }

	fun runReport() = viewModelScope.launch {
		val state = _state.value
		val target = state.selectedTarget ?: return@launch
		val (from, to) = if (state.customRange) {
			if (state.from.isAfter(state.to) || ChronoUnit.DAYS.between(state.from, state.to) > 365) {
				_state.update { it.copy(loadingReport = false, invalidRange = true) }
				return@launch
			}
			state.from to state.to
		} else {
			val years = state.schoolYears.filter { it.name in state.selectedYears }
			if (years.isEmpty()) {
				_state.update { it.copy(loadingReport = false) }
				return@launch
			}
			LocalDate.parse(years.minOf { it.from }) to LocalDate.parse(years.maxOf { it.to })
		}
		_state.update { it.copy(loadingReport = true, reportError = null, reports = emptyList(), invalidRange = false) }
		runCatching { repository.buildReport(target, from, to) }
			.onSuccess { report ->
				_state.update {
					it.copy(
						loadingReport = false,
						reports = listOf(
							TeacherAbsencesReportEntry(
								label = "${from} – ${to}",
								targetName = target.name,
								report = report,
							)
						),
					)
				}
			}
			.onFailure { error ->
				_state.update { it.copy(loadingReport = false, reportError = error.message ?: error::class.simpleName) }
			}
	}

	fun backToSetup() = _state.update { it.copy(reports = emptyList(), reportError = null) }
	fun goBack() = navigator.popBackStack()
}
