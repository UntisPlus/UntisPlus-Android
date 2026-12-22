package com.deelabs.untisplus.data.repository

import com.deelabs.untisplus.api.model.response.ClassRegDataAbsence
import com.deelabs.untisplus.api.model.response.ClassRegDataEvent
import com.deelabs.untisplus.api.model.untis.classreg.ClassRegEvent
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.Period
import com.deelabs.untisplus.data.database.entities.jsonRpcApiUrlString
import com.deelabs.untisplus.data.database.entities.publicJsonRpcApiUrlString
import crocodile8.universal_cache.FromCache
import kotlinx.coroutines.flow.last
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** A student absence from official SAA or period-data fallback. */
data class StudentAbsenceEntry(
	val id: Long,
	val studentName: String,
	val studentId: Long? = null,
	val date: String,
	val time: String,
	val reason: String,
	val reasonId: Long? = null,
	val excuseStatusName: String = "",
	val excuseStatusId: Long? = null,
	val text: String,
	val excused: Boolean,
	val editable: Boolean = false,
	val deletable: Boolean = false,
	val excuseStatusEditable: Boolean = false,
	val studentOfAge: Boolean = false,
	val startDateTime: String? = null,
	val endDateTime: String? = null,
)

/** A class register event or individual-student absence attached to one of the current user's lessons. */
data class ClassRegisterEntry(
	val id: Long,
	val date: String,
	val time: String,
	val lesson: String,
	val reason: String,
	val text: String,
	val studentName: String = "",
	val studentId: Long? = null,
)

/** A student id/name pair derived from official API responses (no third-party directory). */
data class StudentRef(val id: Long, val name: String)

data class AbsenceLoadResult(
	val entries: List<StudentAbsenceEntry>,
	val meta: com.deelabs.untisplus.api.model.untis.saa.SaaMetaDataDto? = null,
	val students: List<StudentRef> = emptyList(),
	val warning: String? = null,
)

data class ClassRegisterLoadResult(
	val entries: List<ClassRegisterEntry>,
	val students: List<StudentRef> = emptyList(),
	val warning: String? = null,
)

interface ClassRegisterRepository {
	suspend fun loadAbsences(
		from: LocalDate,
		to: LocalDate,
		dateRangeType: String? = null,
		studentId: Long? = null,
		classId: Long? = null,
		excuseStatusType: String? = null,
	): Result<AbsenceLoadResult>
	suspend fun loadEvents(from: LocalDate, to: LocalDate): Result<ClassRegisterLoadResult>
	suspend fun getAbsenceMeta(): Result<com.deelabs.untisplus.api.model.untis.saa.SaaMetaDataDto>
	suspend fun createOrUpdateAbsence(request: com.deelabs.untisplus.api.model.untis.saa.SubmitSaaAbsenceRequestDto): Result<Unit>
	suspend fun deleteAbsence(absenceId: Long): Result<Unit>
}

/**
 * Teacher-facing class register.
 *
 * Absences use official SAA REST endpoints only. Class register events use
 * official `getClassregData2017` first, then public JSON-RPC `getClassregEvents`,
 * then bounded periodData extraction (official classRegEvents in PeriodData) as
 * fallback. No full-year/50-period unbounded scan.
 */
class RestClassRegisterRepository constructor(
	private val userRepository: UserRepository,
	private val timetableRepository: TimetableRepository,
	private val masterDataRepository: MasterDataRepository,
	private val publicClassRegApi: com.deelabs.untisplus.api.client.PublicClassRegApi,
	private val saaApiFactory: com.deelabs.untisplus.modules.SaaApiFactory,
	private val classRegApi: com.deelabs.untisplus.api.client.ClassRegApi,
) : ClassRegisterRepository {

	override suspend fun loadAbsences(
		from: LocalDate,
		to: LocalDate,
		dateRangeType: String?,
		studentId: Long?,
		classId: Long?,
		excuseStatusType: String?,
	): Result<AbsenceLoadResult> = runCatching {
		val api = saaApiFactory.create()
		val token = saaApiFactory.bearerToken()
		val restBase = saaApiFactory.restApiUrl()
		val meta = runCatching { api.getMeta(restBase, token) }.getOrNull()
		val effectiveRangeType = dateRangeType ?: inferDateRangeType(from, to)
		// Official SAA sends either a named range type (e.g. SCHOOL_YEAR) or an
		// explicit dateRange, never both.
		val customRange = if (effectiveRangeType == null) {
			com.deelabs.untisplus.api.model.untis.saa.SaaDateRangeDto("${from}T00:00:00", "${to}T23:59:59")
		} else null
		val response = api.getAbsences(
			restApiUrl = restBase,
			bearerToken = token,
			request = com.deelabs.untisplus.api.model.untis.saa.SaaDataRequestDto(
				classId = classId,
				dateRange = customRange,
				dateRangeType = effectiveRangeType,
				studentId = studentId,
				excuseStatusType = excuseStatusType,
			)
		)
		val entries = response.absences.map { it.toEntry() }
			.sortedWith(compareByDescending<StudentAbsenceEntry> { it.date }.thenByDescending { it.time }.thenBy { it.studentName })
		val students = response.absences.mapNotNull { absence ->
			val id = absence.student?.id?.takeIf { it > 0 } ?: return@mapNotNull null
			val name = absence.studentName()
			StudentRef(id, name.ifBlank { id.toString() })
		}.distinctBy { it.id }.sortedBy { it.name }
		AbsenceLoadResult(entries = entries, meta = meta, students = students)
	}

	override suspend fun getAbsenceMeta(): Result<com.deelabs.untisplus.api.model.untis.saa.SaaMetaDataDto> = runCatching {
		val api = saaApiFactory.create()
		api.getMeta(saaApiFactory.restApiUrl(), saaApiFactory.bearerToken())
	}

	override suspend fun createOrUpdateAbsence(request: com.deelabs.untisplus.api.model.untis.saa.SubmitSaaAbsenceRequestDto): Result<Unit> = runCatching {
		val api = saaApiFactory.create()
		api.submitAbsence(saaApiFactory.restApiUrl(), saaApiFactory.bearerToken(), request)
		Unit
	}

	override suspend fun deleteAbsence(absenceId: Long): Result<Unit> = runCatching {
		val api = saaApiFactory.create()
		api.deleteAbsence(saaApiFactory.restApiUrl(), saaApiFactory.bearerToken(), absenceId)
		Unit
	}

	override suspend fun loadEvents(from: LocalDate, to: LocalDate): Result<ClassRegisterLoadResult> = runCatching {
		val user = userRepository.currentUser ?: throw IllegalStateException("No active user")
		val warnings = mutableListOf<String>()
		val events = linkedMapOf<Long, ClassRegisterEntry>()
		val students = linkedMapOf<Long, StudentRef>()

		loadEventsFromOfficialClassregData(user, from, to, events, students, warnings)

		if (events.isEmpty()) {
			runCatching {
				publicClassRegApi.getClassregEvents(
					apiUrl = user.publicJsonRpcApiUrlString,
					startDate = from,
					endDate = to,
				)
			}.onSuccess { publicEvents ->
				publicEvents.forEach { e ->
					val key = if (e.id != 0L) e.id else ("${e.date}-${e.studentId ?: e.studentid}-${e.text ?: e.reason}").hashCode().toLong()
					events[key] = e.toEntry()
				}
			}.onFailure { warnings += "getClassregEvents: ${it.message ?: it::class.simpleName}" }
		}

		if (events.isEmpty()) {
			val element = user.userData.getUsablePeriodElement() ?: user.userData.getFallbackPeriodElements().firstOrNull()
			if (element == null) {
				warnings += "No personal timetable element for period-data fallback"
			} else {
				loadEventsFromPeriodData(user.id, element.id, element.type, from, to, events, students, warnings)
			}
		}

		val sorted = events.values.sortedWith(compareByDescending<ClassRegisterEntry> { it.date }.thenByDescending { it.time }.thenBy { it.lesson })
		ClassRegisterLoadResult(
			entries = sorted,
			students = students.values.sortedBy { it.name },
			warning = warnings.takeIf { it.isNotEmpty() && sorted.isEmpty() }?.joinToString(" | "),
		)
	}

	/**
	 * Official app class-register source: JSON-RPC `getClassregData2017` with
	 * `klasseId`, `startDate`, `endDate` (yyyy-MM-dd) and the user's auth token.
	 * Bounded by class and date chunk so a school-year range stays fast.
	 */
	private suspend fun loadEventsFromOfficialClassregData(
		user: com.deelabs.untisplus.data.database.entities.User,
		from: LocalDate,
		to: LocalDate,
		out: MutableMap<Long, ClassRegisterEntry>,
		students: MutableMap<Long, StudentRef>,
		warnings: MutableList<String>,
	) {
		val metaClasses = runCatching { getAbsenceMeta().getOrThrow().classes.map { it.id } }
			.getOrDefault(emptyList())
		val classIds = (user.userData.klassenIds + metaClasses)
			.filter { it > 0 }
			.distinct()
			.ifEmpty {
				masterDataRepository.allClasses.value
					.filter { masterDataRepository.isAllowed(it) }
					.map { it.id }
			}
			.take(MAX_CLASSREG_CLASSES)
		if (classIds.isEmpty()) {
			warnings += "No classes available for getClassregData2017"
			return
		}

		var calls = 0
		var cursor = from
		while (cursor <= to && calls < MAX_CLASSREG_CALLS) {
			val windowEnd = minOf(cursor.plus(CLASSREG_CHUNK_DAYS, DateTimeUnit.DAY).minus(1, DateTimeUnit.DAY), to)
			for (classId in classIds) {
				if (calls >= MAX_CLASSREG_CALLS) break
				calls++
				runCatching {
					classRegApi.getClassregData(
						apiUrl = user.jsonRpcApiUrlString,
						klasseId = classId,
						startDate = cursor,
						endDate = windowEnd,
						user = user.user,
						key = user.key,
					)
				}.onSuccess { result ->
					result.referencedStudents.forEach { student ->
						if (student.id > 0) {
							val name = listOfNotNull(student.firstName, student.lastName).filter { it.isNotBlank() }.joinToString(" ")
							students[student.id] = StudentRef(student.id, name.ifBlank { student.id.toString() })
						}
					}
					result.classRegEvents.filter { !it.delete }.forEach { event ->
						out[event.id] = event.toEntry(classId)
					}
					// Individual-student entries come from `absences`, with names in `referencedStudents`.
					result.absences.forEach { absence ->
						if (absence.id > 0) out[-absence.id - 1] = absence.toEntry(students)
					}
				}.onFailure { error ->
					warnings += "getClassregData2017($classId, $cursor): ${error.message ?: error::class.simpleName}"
				}
			}
			cursor = windowEnd.plus(1, DateTimeUnit.DAY)
		}
		if (cursor <= to) warnings += "Class register range truncated after $calls requests for safety"
	}

	private fun ClassRegDataEvent.toEntry(fallbackClassId: Long): ClassRegisterEntry {
		val elementId = elementId.takeIf { it > 0 } ?: fallbackClassId
		val type = parseElementType(elementType) ?: ElementType.CLASS
		return ClassRegisterEntry(
			id = id,
			date = dateTime?.substringBefore('T').orEmpty(),
			time = dateTime?.substringAfter('T', "")?.take(5).orEmpty(),
			lesson = masterDataRepository.getShortName(elementId, type, "").ifBlank { elementId.toString() },
			reason = masterDataRepository.getEventReasonName(eventReasonId)
				?: eventReasonId.takeIf { it > 0 }?.toString().orEmpty(),
			text = text.orEmpty(),
		)
	}

	private fun ClassRegDataAbsence.toEntry(students: Map<Long, StudentRef>): ClassRegisterEntry {
		val studentId = studentId.takeIf { it > 0 }
		val studentName = students[studentId]?.name
			?: masterDataRepository.getShortName(studentId ?: 0, ElementType.STUDENT, "").takeIf { it.isNotBlank() }
			.orEmpty()
		val date = startDateTime?.substringBefore('T').orEmpty()
		val start = startDateTime?.substringAfter('T', "")?.take(5).orEmpty()
		val end = endDateTime?.substringAfter('T', "")?.take(5).orEmpty()
		val time = listOfNotNull(start.takeIf { it.isNotBlank() }, end.takeIf { it.isNotBlank() && it != start }).joinToString(" – ")
		return ClassRegisterEntry(
			id = -id - 1,
			date = date,
			time = time,
			lesson = klasseId.takeIf { it > 0 }?.let { masterDataRepository.getShortName(it, ElementType.CLASS, "") }.orEmpty(),
			reason = listOfNotNull(
				absenceReason?.takeIf { it.isNotBlank() },
				masterDataRepository.getEventReasonName(absenceReasonId),
			).distinct().joinToString(" · "),
			text = listOfNotNull(text?.takeIf { it.isNotBlank() }, excuse?.text?.takeIf { it.isNotBlank() }).joinToString(" · "),
			studentName = studentName,
			studentId = studentId,
		)
	}

	private fun parseElementType(value: JsonElement?): ElementType? {
		val primitive = value?.jsonPrimitive ?: return null
		primitive.intOrNull?.toLong()?.let { return elementTypeFor(it) }
		primitive.longOrNull?.let { return elementTypeFor(it) }
		return primitive.content.let { name -> ElementType.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } }
	}

	private fun elementTypeFor(id: Long): ElementType? =
		ElementType.entries.firstOrNull { it.id.toLong() == id }

	private suspend fun loadEventsFromPeriodData(
		userId: Long,
		elementId: Long,
		elementType: com.deelabs.untisplus.api.model.untis.enumeration.ElementType,
		from: LocalDate,
		to: LocalDate,
		out: MutableMap<Long, ClassRegisterEntry>,
		students: MutableMap<Long, StudentRef>,
		warnings: MutableList<String>,
	) {
		var cursor = from
		var windowsLoaded = 0
		var periodDataCalls = 0
		while (cursor <= to && windowsLoaded < MAX_EVENT_WINDOWS && periodDataCalls < MAX_PERIOD_DATA_CALLS) {
			val windowEnd = minOf(cursor.plus(EVENT_WINDOW_DAYS, DateTimeUnit.DAY).minus(1, DateTimeUnit.DAY), to)
			val periods = runCatching {
				timetableRepository.timetableSource().get(
					params = TimetableRepository.TimetableParams(elementId, elementType, cursor, windowEnd),
					fromCache = FromCache.IF_FAILED,
					maxAge = ONE_HOUR,
					additionalKey = userId
				).last().sortedBy { it.startDateTime }
			}.onFailure { warnings += "timetable ${cursor}: ${it.message ?: it::class.simpleName}" }.getOrDefault(emptyList())

			val chunks = periods.chunked(PERIOD_DATA_CHUNK_SIZE)
			for (chunk in chunks) {
				if (periodDataCalls >= MAX_PERIOD_DATA_CALLS) break
				periodDataCalls++
				runCatching {
					timetableRepository.periodDataSource().get(
						params = chunk.toSet(),
						fromCache = FromCache.IF_FAILED,
						maxAge = ONE_HOUR,
						additionalKey = userId
					).last()
				}.onSuccess { periodData ->
					periodData.dataByTTId.forEach { (ttId, data) ->
						val period = chunk.firstOrNull { it.id == ttId }
						data.studentIds.orEmpty().forEach { id ->
							if (id > 0 && id !in students) students[id] = StudentRef(id, masterDataRepository.getShortName(id, com.deelabs.untisplus.api.model.untis.enumeration.ElementType.STUDENT, id.toString()))
						}
						data.classRegEvents.orEmpty().forEach { event ->
							out[event.id] = event.toEntry(period)
						}
					}
				}.onFailure { warnings += "periodData: ${it.message ?: it::class.simpleName}" }
			}
			windowsLoaded++
			cursor = windowEnd.plus(1, DateTimeUnit.DAY)
		}
		if (cursor <= to) warnings += "Range truncated after $windowsLoaded windows for safety"
	}

	private fun com.deelabs.untisplus.api.model.untis.saa.SaaAbsenceDto.studentName(): String =
		student?.name?.takeIf { it.isNotBlank() }.orEmpty()

	private fun com.deelabs.untisplus.api.model.untis.saa.SaaAbsenceDto.toEntry() = StudentAbsenceEntry(
		id = id,
		studentName = studentName(),
		studentId = student?.id?.takeIf { it > 0 },
		date = duration?.start?.substringBefore('T', "").orEmpty(),
		time = listOfNotNull(duration?.start?.substringAfter('T', "")?.takeIf { it.isNotBlank() }, duration?.end?.substringAfter('T', "")?.takeIf { it.isNotBlank() }).distinct().joinToString(" – "),
		reason = reason?.name.orEmpty(),
		reasonId = reason?.id?.takeIf { it > 0 },
		excuseStatusName = excuseStatus?.name.orEmpty(),
		excuseStatusId = excuseStatus?.id?.takeIf { it > 0 },
		text = listOfNotNull(text?.takeIf { it.isNotBlank() }, excuseText.takeIf { it.isNotBlank() }).joinToString(" · "),
		excused = excuseStatus?.type == "EXCUSED",
		editable = editable,
		deletable = deletable,
		excuseStatusEditable = excuseStatusEditable,
		studentOfAge = studentOfAge,
		startDateTime = duration?.start,
		endDateTime = duration?.end,
	)

	private fun ClassRegEvent.toEntry(period: Period?) = ClassRegisterEntry(
		id = id,
		date = period?.startDateTime?.date?.toString().orEmpty(),
		time = dateTime?.takeIf { it.isNotBlank() }
			?: period?.startDateTime?.time?.toString().orEmpty(),
		lesson = period?.text?.lesson?.takeIf { it.isNotBlank() }
			?: masterDataRepository.getShortName(elementId, elementType),
		reason = masterDataRepository.getEventReasonName(eventReasonId)
			?: eventReasonId.takeIf { it > 0 }?.toString().orEmpty(),
		text = text.orEmpty(),
	)

	private fun com.deelabs.untisplus.api.model.untis.publicapi.PublicClassRegEvent.toEntry() = ClassRegisterEntry(
		id = if (id != 0L) id else ("$date-${studentId ?: studentid}-${text ?: reason}").hashCode().toLong(),
		date = formatUntisDate(date),
		time = "",
		lesson = listOfNotNull(subject?.takeIf { it.isNotBlank() }, `class`?.takeIf { it.isNotBlank() }).joinToString(" / "),
		reason = reason?.takeIf { it.isNotBlank() }
			?: reasonId?.let { masterDataRepository.getEventReasonName(it) }
			?: categoryId?.let { masterDataRepository.getEventReasonName(it) }
			?: reasonId?.takeIf { it > 0 }?.toString().orEmpty(),
		text = listOfNotNull(
			listOfNotNull(foreName ?: forename, surName ?: surname, longname, name).filter { it.isNotBlank() }.joinToString(" ").takeIf { it.isNotBlank() },
			text?.takeIf { it.isNotBlank() }
		).joinToString(" · "),
	)

	private fun formatUntisDate(value: Int): String {
		if (value <= 0) return ""
		val s = value.toString()
		return if (s.length == 8) "${s.substring(0,4)}-${s.substring(4,6)}-${s.substring(6,8)}" else s
	}

	private fun inferDateRangeType(from: LocalDate, to: LocalDate): String? {
		val days = (to.toEpochDays() - from.toEpochDays()).toInt()
		return when {
			days <= 1 -> "DAY"
			days in 6..8 -> "WEEK"
			days in 27..32 -> "MONTH"
			days >= 150 -> "SCHOOL_YEAR"
			else -> null
		}
	}

	private companion object {
		const val ONE_HOUR = 60 * 60 * 1000L
		const val PERIOD_DATA_CHUNK_SIZE = 50
		const val EVENT_WINDOW_DAYS = 14
		const val MAX_EVENT_WINDOWS = 12
		const val MAX_PERIOD_DATA_CALLS = 24
		const val CLASSREG_CHUNK_DAYS = 90
		const val MAX_CLASSREG_CLASSES = 12
		const val MAX_CLASSREG_CALLS = 60
	}
}
