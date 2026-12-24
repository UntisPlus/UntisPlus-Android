package com.deelabs.untisplus.ui.pages.lessoncontent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deelabs.untisplus.api.client.CalendarEntryDetailPeriod
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.data.repository.ChildSelectionRepository
import com.deelabs.untisplus.data.repository.MasterDataRepository
import com.deelabs.untisplus.api.model.untis.timetable.Period
import crocodile8.universal_cache.FromCache
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.last
import com.deelabs.untisplus.data.repository.TimetableRepository
import com.deelabs.untisplus.modules.LessonContentApiFactory
import com.deelabs.untisplus.ui.navigation.AppNavigator
import com.deelabs.untisplus.ui.pages.classregister.SchoolYearOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

data class LessonContentEntry(
	val periodId: Long,
	val date: LocalDate,
	val time: String,
	val subject: String,
	val lesson: String = "",
	val classes: String,
	val teachers: String,
	val topic: String,
	val canWrite: Boolean = false,
)

data class LessonContentUiState(
	val children: List<Pair<Long, String>> = emptyList(),
	val selectedChildId: Long? = null,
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
	val hasMore: Boolean = false,
	val loadingMore: Boolean = false,
)

/**
 * Official-direct lesson content (Lehrstoff) overview and editor.
 *
 * Uses `GET view/v2/calendar-entry/detail`, the same REST endpoint Untis Mobile
 * uses for its teaching content page, so a whole date range loads in a few
 * bounded requests instead of scanning every period.
 */
class LessonContentViewModel constructor(
	private val lessonContentApiFactory: LessonContentApiFactory,
	private val timetableRepository: TimetableRepository,
	private val masterDataRepository: MasterDataRepository,
	private val childSelectionRepository: ChildSelectionRepository,
	private val navigator: AppNavigator,
	clock: Clock = Clock.system(ZoneId.systemDefault()),
) : ViewModel() {
	private val today = LocalDate.now(clock)
	private var loadedUntil: LocalDate? = null
	private var scrollFloor: LocalDate = today.minusYears(2)

	private val _state = MutableStateFlow(LessonContentUiState())
	val state: StateFlow<LessonContentUiState> = _state

	init {
		val childOptions = masterDataRepository.userData?.user?.userData?.children.orEmpty()
			.mapNotNull { child -> child?.id?.takeIf { it > 0 }?.let { it to child.fullName() } }
		val initialChild = childSelectionRepository.selectedChildId.value
			?.takeIf { it in childOptions.map { pair -> pair.first } }
			?: childOptions.firstOrNull()?.first
		_state.update { it.copy(children = childOptions, selectedChildId = initialChild) }
		viewModelScope.launch {
			childSelectionRepository.selectedChildId.collect { id ->
				if (childOptions.isNotEmpty() && id != _state.value.selectedChildId && id in childOptions.map { it.first }) {
					_state.update { it.copy(selectedChildId = id) }
					reload()
				}
			}
		}
		viewModelScope.launch {
			val years = runCatching { masterDataRepository.schoolYears() }.getOrDefault(emptyList())
				.sortedBy { it.startDate }.takeLast(6).map {
					SchoolYearOption(
						it.name,
						java.time.LocalDate.parse(it.startDate.toString()),
						java.time.LocalDate.parse(it.endDate.toString()),
					)
				}
			scrollFloor = years.minOfOrNull { it.from } ?: today.minusYears(2)
			val current = years.firstOrNull { !today.isBefore(it.from) && !today.isAfter(it.to) }
			_state.update {
				it.copy(
					schoolYears = years,
					selectedYear = current?.name,
					from = current?.from?.let { if (it > today.minusDays(30)) it else today.minusDays(30) } ?: today.minusDays(30),
					to = today,
				)
			}
			reload()
		}
	}

	fun setSearchQuery(query: String) = _state.update { it.copy(searchQuery = query) }

	fun selectChild(id: Long) {
		if (id !in _state.value.children.map { it.first }) return
		childSelectionRepository.selectChild(id)
		_state.update { it.copy(selectedChildId = id) }
		reload()
	}

	fun selectYear(name: String?) {
		val year = _state.value.schoolYears.firstOrNull { it.name == name }
		if (year != null && year.from.isBefore(scrollFloor)) scrollFloor = year.from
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
		val value = text.trim()
		val saved = runCatching {
			lessonContentApiFactory.create().saveTeachingContent(
				lessonContentApiFactory.restApiUrl(),
				lessonContentApiFactory.bearerToken(),
				entry.periodId,
				value,
			)
		}.onFailure {
			android.util.Log.w("LessonContent", "REST teaching content save failed, trying JSON-RPC", it)
		}.isSuccess || runCatching {
			timetableRepository.postLessonTopic(entry.periodId, value).getOrThrow()
		}.isSuccess
		if (saved) {
			_state.update { state ->
				state.copy(
					saving = false,
					editing = null,
					entries = state.entries.map { e -> if (e.periodId == entry.periodId) e.copy(topic = value) else e },
				)
			}
		} else {
			_state.update { it.copy(saving = false, error = "Could not save lesson content") }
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
		_state.update { it.copy(loading = true, error = null, warning = null, hasMore = false) }
		loadedUntil = null
		val result = runCatching { withContext(Dispatchers.Default) { loadWindow(from, to, emptySet()) } }
		loadedUntil = to.plusDays(1)
		_state.update {
			it.copy(
				loading = false,
				entries = result.getOrDefault(emptyList()),
				warning = result.exceptionOrNull()?.message,
				hasMore = to.isAfter(scrollFloor),
			)
		}
	}

	/** Infinite-scroll: load the next older 30-day window. */
	fun loadMore() = viewModelScope.launch {
		val state = _state.value
		val from = state.from ?: return@launch
		val to = state.to ?: return@launch
		val until = loadedUntil ?: return@launch
		if (state.loading || state.loadingMore || !state.hasMore || !until.isAfter(from)) return@launch
		val prevEnd = until.minusDays(1)
		val windowEnd = if (prevEnd.isBefore(to)) prevEnd else to
		val startCandidate = windowEnd.minusDays(29)
		val windowStart = if (startCandidate.isAfter(scrollFloor)) startCandidate else scrollFloor
		_state.update { it.copy(loadingMore = true) }
		val more = runCatching {
			withContext(Dispatchers.Default) {
				loadWindow(windowStart, windowEnd, state.entries.map { it.periodId }.toSet())
			}
		}.getOrDefault(emptyList())
		loadedUntil = windowStart
		_state.update {
			it.copy(
				loadingMore = false,
				entries = (it.entries + more).distinctBy { e -> e.periodId }
					.sortedWith(compareByDescending<LessonContentEntry> { e -> e.date }.thenBy { e -> e.time }),
				hasMore = windowStart.isAfter(scrollFloor),
			)
		}
	}

	private suspend fun loadWindow(from: LocalDate, to: LocalDate, existingIds: Set<Long>): List<LessonContentEntry> {
		val api = lessonContentApiFactory.create()
		val restBase = lessonContentApiFactory.restApiUrl()
		val token = lessonContentApiFactory.bearerToken()
		return loadViaPeriodDetail(api, restBase, token, from, to, existingIds).values
			.sortedWith(compareByDescending<LessonContentEntry> { it.date }.thenBy { it.time })
	}

	private suspend fun loadViaPeriodDetail(
		api: com.deelabs.untisplus.api.client.LessonContentApi,
		restBase: String,
		token: String,
		from: LocalDate,
		to: LocalDate,
		existingIds: Set<Long> = emptySet(),
	): Map<Long, LessonContentEntry> {
		val userData = masterDataRepository.userData?.user?.userData
		val personal = userData?.getUsablePeriodElement() ?: userData?.getFallbackPeriodElements()?.firstOrNull()
			?: return emptyMap()
		val isParent = userData?.isParentAccount() == true
		val selectedChildId = _state.value.selectedChildId ?: childSelectionRepository.selectedChildId.value
		val children = userData?.children.orEmpty().mapNotNull { it?.id?.takeIf { id -> id > 0 } }
		val orderedChildren = if (selectedChildId in children)
			listOf(selectedChildId!!) + children.filter { it != selectedChildId }
		else children
		val elements = buildList {
			if (isParent && selectedChildId != null) {
				add(com.deelabs.untisplus.api.model.untis.timetable.PeriodElement(ElementType.STUDENT, selectedChildId))
			} else {
				add(personal)
			}
			if (isParent) {
				orderedChildren.take(4).forEach {
					add(com.deelabs.untisplus.api.model.untis.timetable.PeriodElement(ElementType.STUDENT, it))
				}
			}
			userData?.klassenIds.orEmpty().filter { it > 0 }.distinct().take(2).forEach {
				add(com.deelabs.untisplus.api.model.untis.timetable.PeriodElement(ElementType.CLASS, it))
			}
		}.distinct().toMutableList()
		val periodById = linkedMapOf<Long, Period>()
		var cursor = from
		var windows = 0
		while (!cursor.isAfter(to) && windows < MAX_TIMETABLE_WINDOWS && periodById.size < MAX_DETAIL_CALLS) {
			val end = minOf(cursor.plusDays(29), to)
			for (element in elements) {
				val result: Result<List<Period>> = runCatching {
					timetableRepository.timetableSource().get(
						params = TimetableRepository.TimetableParams(
							element.id,
							element.type,
							kotlinx.datetime.LocalDate.parse(cursor.toString()),
							kotlinx.datetime.LocalDate.parse(end.toString()),
						),
						fromCache = FromCache.IF_FAILED,
						maxAge = ONE_HOUR,
						additionalKey = masterDataRepository.user?.id,
					).last()
				}
				val fetched = result.getOrDefault(emptyList())
				android.util.Log.i("LessonContent", "timetable ${element.type}/${element.id} $cursor..$end -> ${fetched.size} periods")
				fetched.forEach { periodById.putIfAbsent(it.id, it) }
				// Parent accounts sometimes cannot read a child's STUDENT timetable but can
				// read the child's CLASS timetable; pick up class ids from any periods found.
				if (isParent) {
					val classIds = fetched.flatMap { it.elements }
						.filter { it.type == ElementType.CLASS }
						.map { it.id }.distinct()
					for (classId in classIds) {
						val classElement = com.deelabs.untisplus.api.model.untis.timetable.PeriodElement(ElementType.CLASS, classId)
						if (!elements.add(classElement)) continue
						val classPeriods = runCatching {
							timetableRepository.timetableSource().get(
								params = TimetableRepository.TimetableParams(
									classElement.id, classElement.type,
									kotlinx.datetime.LocalDate.parse(cursor.toString()),
									kotlinx.datetime.LocalDate.parse(end.toString()),
								),
								fromCache = FromCache.IF_FAILED,
								maxAge = ONE_HOUR,
								additionalKey = masterDataRepository.user?.id,
							).last()
						}.getOrDefault(emptyList())
						classPeriods.forEach { periodById.putIfAbsent(it.id, it) }
					}
				}
				if (periodById.size >= MAX_DETAIL_CALLS) break
			}
			cursor = end.plusDays(1)
			windows++
		}
		val candidates = periodById.values
			.filter { it.id !in existingIds }
			.sortedByDescending { it.startDateTime }
			.take(MAX_DETAIL_CALLS)
		android.util.Log.i("LessonContent", "checking per-entry teaching content for ${candidates.size} periods")
		return withContext(Dispatchers.IO) {
			candidates.map { period ->
				async {
					val detail = runCatching { api.getCalendarEntry(restBase, token, period.id) }.getOrNull()
					var topic = detail?.teachingContent?.trim()?.takeIf { it.isNotBlank() }
					if (topic == null) {
						topic = runCatching { api.getRecentTeachingContents(restBase, token, period.id, 3) }
							.getOrNull()?.teachingContents?.firstNotNullOfOrNull { it.text?.trim()?.takeIf { t -> t.isNotBlank() } }
					}
					if (topic != null) period.toLessonContentEntry(topic) else null
				}
			}.awaitAll().filterNotNull().associateBy { it.periodId }
		}
	}

	private fun Period.toLessonContentEntry(topic: String): LessonContentEntry {
		fun names(type: ElementType): String = elements.filter { it.type == type }
			.map { masterDataRepository.getShortName(it, it.id.toString()).takeIf { it != "?" } ?: it.id.toString() }
			.distinct().joinToString(", ")
		return LessonContentEntry(
			periodId = id,
			date = LocalDate.parse(startDateTime.date.toString()),
			time = "${startDateTime.time.toString().take(5)}–${endDateTime.time.toString().take(5)}",
			subject = names(ElementType.SUBJECT),
			lesson = text.lesson.takeIf { it.isNotBlank() }.orEmpty(),
			classes = names(ElementType.CLASS),
			teachers = names(ElementType.TEACHER),
			topic = topic,
			canWrite = false,
		)
	}

	private fun targetElements(): List<Pair<ElementType, Long>> = buildList<Pair<ElementType, Long>> {
		val userData = masterDataRepository.userData?.user?.userData
		userData?.klassenIds?.filter { it > 0 }?.take(2)?.forEach { add(ElementType.CLASS to it) }
		(userData?.getUsablePeriodElement() ?: userData?.getFallbackPeriodElements()?.firstOrNull())?.let {
			add(it.type to it.id)
		}
		val selectedChildId = childSelectionRepository.selectedChildId.value
		val children = masterDataRepository.userData?.user?.userData?.children.orEmpty()
			.mapNotNull { it?.id?.takeIf { id -> id > 0 } }
		val orderedChildren = if (selectedChildId in children)
			listOf(selectedChildId!!) + children.filter { it != selectedChildId }
		else children
		orderedChildren.take(4).forEach { add(ElementType.STUDENT to it) }
	}.distinct().take(4)

	private fun CalendarEntryDetailPeriod.toEntry(topic: String): LessonContentEntry {
		val start = start.orEmpty()
		val end = end.orEmpty()
		val date = runCatching { LocalDate.parse(start.take(10)) }.getOrDefault(LocalDate.now())
		val time = listOfNotNull(start.take(11).takeLast(5).takeIf { it.length == 5 }, end.take(11).takeLast(5).takeIf { it.length == 5 })
			.distinct().joinToString("–")
		return LessonContentEntry(
			periodId = id,
			date = date,
			time = time,
			subject = labelOf(subject),
			classes = labelOf(klassen),
			teachers = labelOf(teachers),
			topic = topic,
			canWrite = true,
		)
	}

	private fun labelOf(element: JsonElement?): String {
		if (element == null) return ""
		val labels = mutableListOf<String>()
		fun collect(node: JsonElement, depth: Int) {
			if (depth > 3) return
			when (node) {
				is JsonObject -> {
					listOf("displayName", "longName", "name", "shortName").firstOrNull { key ->
						node[key]?.jsonPrimitive?.content?.isNotBlank() == true
					}?.let { key -> node[key]?.jsonPrimitive?.content?.trim()?.let { labels += it } }
					if (labels.isEmpty()) node.values.forEach { collect(it, depth + 1) }
				}
				is JsonArray -> node.forEach { collect(it, depth + 1) }
				else -> node.jsonPrimitive.content.takeIf { it.isNotBlank() && !it.all(Char::isDigit) }?.let { labels += it }
			}
		}
		collect(element, 0)
		return labels.distinct().joinToString(", ")
	}

	fun goBack() = navigator.popBackStack()

	private companion object {
		const val ONE_HOUR = 60 * 60 * 1000L
		const val CHUNK_DAYS = 120L
		const val MAX_REQUESTS = 16
		const val MAX_DETAIL_CALLS = 25
		const val MAX_TIMETABLE_WINDOWS = 6
	}
}
