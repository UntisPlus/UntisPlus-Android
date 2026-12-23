package com.deelabs.untisplus.ui.pages.lessoncontent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.enumeration.PeriodRight
import com.deelabs.untisplus.api.model.untis.timetable.Period
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.data.repository.MasterDataRepository
import com.deelabs.untisplus.data.repository.TimetableRepository
import com.deelabs.untisplus.ui.navigation.AppNavigator
import com.deelabs.untisplus.ui.pages.classregister.SchoolYearOption
import crocodile8.universal_cache.FromCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class LessonContentEntry(
	val periodId: Long,
	val date: LocalDate,
	val time: String,
	val subject: String,
	val classes: String,
	val teachers: String,
	val topic: String,
	val canWrite: Boolean,
)

data class LessonContentUiState(
	val from: LocalDate? = null,
	val to: LocalDate? = null,
	val schoolYears: List<SchoolYearOption> = emptyList(),
	val selectedYear: String? = null,
	val searchQuery: String = "",
	val loading: Boolean = true,
	val error: String? = null,
	val warning: String? = null,
	val entries: List<LessonContentEntry> = emptyList(),
	val editing: LessonContentEntry? = null,
	val saving: Boolean = false,
)

/** Official-direct lesson content (Lehrstoff / lesson topic) overview and editor. */
class LessonContentViewModel constructor(
	private val timetableRepository: TimetableRepository,
	private val masterDataRepository: MasterDataRepository,
	private val navigator: AppNavigator,
	clock: Clock = Clock.system(ZoneId.systemDefault()),
) : ViewModel() {
	private val today = LocalDate.now(clock)
	private val userId: Long? get() = masterDataRepository.user?.id

	private val _state = MutableStateFlow(LessonContentUiState())
	val state: StateFlow<LessonContentUiState> = _state

	init {
		viewModelScope.launch {
			val years = runCatching { masterDataRepository.schoolYears() }.getOrDefault(emptyList())
				.sortedBy { it.startDate }.takeLast(6).map {
					SchoolYearOption(
						it.name,
						java.time.LocalDate.parse(it.startDate.toString()),
						java.time.LocalDate.parse(it.endDate.toString()),
					)
				}
			val current = years.firstOrNull { !today.isBefore(it.from) && !today.isAfter(it.to) }
			_state.update {
				it.copy(
					schoolYears = years,
					selectedYear = current?.name,
					from = current?.from ?: today,
					to = current?.to ?: today,
				)
			}
			reload()
		}
	}

	fun setSearchQuery(query: String) = _state.update { it.copy(searchQuery = query) }

	fun selectYear(name: String?) {
		val year = _state.value.schoolYears.firstOrNull { it.name == name }
		_state.update {
			it.copy(
				selectedYear = year?.name,
				from = year?.from ?: it.from,
				to = year?.to ?: it.to,
			)
		}
		reload()
	}

	fun setFrom(from: LocalDate) { _state.update { it.copy(from = from, selectedYear = null) }; reload() }
	fun setTo(to: LocalDate) { _state.update { it.copy(to = to, selectedYear = null) }; reload() }

	fun startEdit(entry: LessonContentEntry) = _state.update { it.copy(editing = entry) }
	fun dismissEdit() = _state.update { it.copy(editing = null) }

	fun saveTopic(text: String) = viewModelScope.launch {
		val entry = _state.value.editing ?: return@launch
		_state.update { it.copy(saving = true) }
		timetableRepository.postLessonTopic(entry.periodId, text.trim())
			.onSuccess {
				_state.update { state ->
					state.copy(
						saving = false,
						editing = null,
						entries = state.entries.map { e -> if (e.periodId == entry.periodId) e.copy(topic = text.trim()) else e },
					)
				}
			}
			.onFailure { error ->
				_state.update { it.copy(saving = false, error = error.message ?: "Could not save lesson content") }
			}
	}

	fun reload() = viewModelScope.launch {
		val state = _state.value
		val from = state.from ?: return@launch
		val to = state.to ?: return@launch
		if (to.isBefore(from)) {
			_state.update { it.copy(loading = false, error = "End date must be on or after the start date.") }
			return@launch
		}
		_state.update { it.copy(loading = true, error = null, warning = null) }
		val result = withContext(Dispatchers.Default) { loadEntries(from, to) }
		_state.update { it.copy(loading = false, entries = result.first, warning = result.second) }
	}

	private suspend fun loadEntries(from: LocalDate, to: LocalDate): Pair<List<LessonContentEntry>, String?> {
		val elements = buildList<PeriodElement> {
			val userData = masterDataRepository.userData?.user?.userData
			(userData?.getUsablePeriodElement() ?: userData?.getFallbackPeriodElements()?.firstOrNull())?.let { add(it) }
			masterDataRepository.allClasses.value
				.filter { masterDataRepository.isAllowed(it) }
				.take(MAX_CLASSES)
				.forEach { add(it) }
		}.distinct()
		if (elements.isEmpty()) return emptyList<LessonContentEntry>() to "No accessible timetables"

		val periodById = linkedMapOf<Long, Period>()
		var cursor = from
		var windows = 0
		while (!cursor.isAfter(to) && windows < MAX_WINDOWS) {
			val end = minOf(cursor.plusDays(WINDOW_DAYS.toLong()).minusDays(1), to)
			for (element in elements) {
				val periodsForWindow: List<Period> = runCatching {
					timetableRepository.timetableSource().get(
						params = TimetableRepository.TimetableParams(
							element.id,
							element.type,
							kotlinx.datetime.LocalDate.parse(cursor.toString()),
							kotlinx.datetime.LocalDate.parse(end.toString()),
						),
						fromCache = FromCache.IF_FAILED,
						maxAge = ONE_HOUR,
						additionalKey = userId,
					).last()
				}.getOrDefault(emptyList())
				periodsForWindow.forEach { periodById.putIfAbsent(it.id, it) }
			}
			cursor = end.plusDays(1)
			windows++
		}
		val truncated = !cursor.isAfter(to)
		val periods = periodById.values.sortedByDescending { it.startDateTime }

		val topicByPeriod = mutableMapOf<Long, String>()
		var calls = 0
		for (chunk in periods.chunked(CHUNK_SIZE)) {
			if (calls >= MAX_CALLS) break
			calls++
			val periodData: com.deelabs.untisplus.api.model.response.PeriodDataResult = runCatching {
				timetableRepository.periodDataSource().get(
					params = chunk.toSet(),
					fromCache = FromCache.IF_FAILED,
					maxAge = ONE_HOUR,
					additionalKey = userId,
				).last()
			}.getOrDefault(
				com.deelabs.untisplus.api.model.response.PeriodDataResult(
					dataByTTId = emptyMap(),
					referencedStudents = emptyList(),
				)
			)
			periodData.dataByTTId.forEach { (periodId, data) ->
				data.topic?.text?.takeIf { it.isNotBlank() }?.let { topicByPeriod[periodId] = it.trim() }
			}
		}

		val entries = periods.mapNotNull { period ->
			val topic = topicByPeriod[period.id] ?: return@mapNotNull null
			fun names(type: ElementType): String = period.elements.filter { it.type == type }
				.map { masterDataRepository.getShortName(it, it.id.toString()).takeIf { n -> n != "?" } ?: it.id.toString() }
				.distinct().joinToString(", ")
			LessonContentEntry(
				periodId = period.id,
				date = LocalDate.parse(period.startDateTime.date.toString()),
				time = "${period.startDateTime.time.toString().take(5)}–${period.endDateTime.time.toString().take(5)}",
				subject = names(ElementType.SUBJECT),
				classes = names(ElementType.CLASS),
				teachers = names(ElementType.TEACHER),
				topic = topic,
				canWrite = PeriodRight.WRITE_LESSONTOPIC in period.can,
			)
		}
		val warning = buildList {
			if (truncated) add("Date range truncated for safety")
			if (calls >= MAX_CALLS) add("Too many lessons; narrow the period")
		}.joinToString("; ").takeIf { it.isNotBlank() }
		return entries to warning
	}

	fun goBack() = navigator.popBackStack()

	private companion object {
		const val ONE_HOUR = 60 * 60 * 1000L
		const val WINDOW_DAYS = 30
		const val MAX_WINDOWS = 12
		const val MAX_CLASSES = 12
		const val CHUNK_SIZE = 20
		const val MAX_CALLS = 60
	}
}
