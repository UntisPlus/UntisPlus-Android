package com.deelabs.untisplus.ui.pages.lessoncontent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deelabs.untisplus.api.client.CalendarEntryDetailPeriod
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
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
	val classes: String,
	val teachers: String,
	val topic: String,
	val canWrite: Boolean = false,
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
	private val navigator: AppNavigator,
	clock: Clock = Clock.system(ZoneId.systemDefault()),
) : ViewModel() {
	private val today = LocalDate.now(clock)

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
					from = current?.from ?: today.minusDays(30),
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
		_state.update { it.copy(loading = true, error = null, warning = null) }
		val result = withContext(Dispatchers.Default) { loadEntries(from, to) }
		_state.update { it.copy(loading = false, entries = result.first, warning = result.second) }
	}

	private suspend fun loadEntries(from: LocalDate, to: LocalDate): Pair<List<LessonContentEntry>, String?> {
		val elements = targetElements()
		if (elements.isEmpty()) return emptyList<LessonContentEntry>() to "No accessible timetables"

		val api = lessonContentApiFactory.create()
		val restBase = lessonContentApiFactory.restApiUrl()
		val token = lessonContentApiFactory.bearerToken()
		val byId = linkedMapOf<Long, LessonContentEntry>()
		var truncated = false
		var requests = 0

		var cursor = from
		while (!cursor.isAfter(to) && requests < MAX_REQUESTS) {
			val windowEnd = minOf(cursor.plusDays(CHUNK_DAYS - 1), to)
			val startText = "${cursor}T00:00:00"
			val endText = "${windowEnd}T23:59:00"
			for ((type, id) in elements) {
				if (requests >= MAX_REQUESTS) {
					truncated = true
					break
				}
				requests++
				val url = "$restBase/view/v2/calendar-entry/detail?elementType=${type.id.toInt()}&elementId=$id&startDateTime=$startText&endDateTime=$endText"
				runCatching {
					api.getCalendarEntryDetail(restBase, token, type.id.toInt(), id, startText, endText)
				}.onSuccess { response ->
					val withContent = response.periods.count { !it.teachingContent.isNullOrBlank() }
					android.util.Log.i("LessonContent", "$url -> ${response.periods.size} periods ($withContent with teachingContent)")
					response.periods.forEach { period ->
						val topic = period.teachingContent?.trim()?.takeIf { it.isNotBlank() } ?: return@forEach
						val entry = period.toEntry(topic)
						byId.putIfAbsent(entry.periodId, entry)
					}
				}.onFailure {
					android.util.Log.w("LessonContent", "$url failed: ${it.message}", it)
				}
			}
			cursor = windowEnd.plusDays(1)
		}
		if (!cursor.isAfter(to)) truncated = true

		// Some schools return an empty list from the range endpoint; fall back to
		// fetching the per-entry detail for recent lessons (the endpoint that
		// powers the individual lesson's teaching content).
		if (byId.isEmpty()) {
			byId.putAll(loadViaPeriodDetail(api, restBase, token, from, to))
		}

		val entries = byId.values.sortedWith(compareByDescending<LessonContentEntry> { it.date }.thenBy { it.time })
		val warning = if (truncated) "Date range truncated for safety; narrow the period to see all lessons." else null
		return entries to warning
	}

	private suspend fun loadViaPeriodDetail(
		api: com.deelabs.untisplus.api.client.LessonContentApi,
		restBase: String,
		token: String,
		from: LocalDate,
		to: LocalDate,
	): Map<Long, LessonContentEntry> {
		val userData = masterDataRepository.userData?.user?.userData
		val personal = userData?.getUsablePeriodElement() ?: userData?.getFallbackPeriodElements()?.firstOrNull()
			?: return emptyMap()
		val end = minOf(to, maxOf(from, today).plusDays(14))
		val start = maxOf(from, end.minusDays(14))
		val result: Result<List<Period>> = runCatching {
			timetableRepository.timetableSource().get(
				params = TimetableRepository.TimetableParams(
					personal.id,
					personal.type,
					kotlinx.datetime.LocalDate.parse(start.toString()),
					kotlinx.datetime.LocalDate.parse(end.toString()),
				),
				fromCache = FromCache.IF_FAILED,
				maxAge = ONE_HOUR,
				additionalKey = masterDataRepository.user?.id,
			).last()
		}
		val candidates = result.getOrDefault(emptyList())
			.sortedByDescending { it.startDateTime }
			.take(MAX_DETAIL_CALLS)
		android.util.Log.i("LessonContent", "fallback per-entry detail for ${candidates.size} periods ($start..$end)")
		return withContext(Dispatchers.IO) {
			candidates.map { period ->
				async {
					val entry = runCatching { api.getCalendarEntry(restBase, token, period.id) }.getOrNull()
					val topic = entry?.teachingContent?.trim()?.takeIf { it.isNotBlank() }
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
		masterDataRepository.userData?.user?.userData?.children.orEmpty().mapNotNull { it?.id?.takeIf { id -> id > 0 } }
			.take(3).forEach { add(ElementType.STUDENT to it) }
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
	}
}
