package com.deelabs.untisplus.data.repository

import com.deelabs.untisplus.api.model.proxy.AnalyticsBucket
import com.deelabs.untisplus.api.model.proxy.AnalyticsChangeCount
import com.deelabs.untisplus.api.model.proxy.AnalyticsCoverPair
import com.deelabs.untisplus.api.model.proxy.AnalyticsElementReference
import com.deelabs.untisplus.api.model.proxy.AnalyticsLessonChange
import com.deelabs.untisplus.api.model.proxy.AnalyticsOptions
import com.deelabs.untisplus.api.model.proxy.AnalyticsReport
import com.deelabs.untisplus.api.model.proxy.AnalyticsTarget
import com.deelabs.untisplus.api.model.proxy.AnalyticsTeacher
import com.deelabs.untisplus.api.model.proxy.AnalyticsWindow
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.enumeration.PeriodState
import com.deelabs.untisplus.api.model.untis.timetable.Period
import com.deelabs.untisplus.api.model.untis.timetable.PeriodData
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import crocodile8.universal_cache.FromCache
import kotlinx.coroutines.flow.last
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toJavaLocalDate
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * Local-only teacher absence analytics built from official-direct WebUntis data.
 *
 * Scans the timetables the account can access (`getTimetable2017`), using
 * official `PeriodState.CANCELLED` plus `getPeriodData2017` class-register
 * events for substitution hints. No proxy or third-party service is contacted;
 * the resulting [AnalyticsReport] reuses the existing dashboard UI.
 */
class LocalTeacherAbsencesRepository constructor(
	private val timetableRepository: TimetableRepository,
	private val masterDataRepository: MasterDataRepository,
) {
	private val userId: Long? get() = masterDataRepository.user?.id
	private var detectedForUser: Long? = null
	private var detectedElements: List<PeriodElement> = emptyList()

	/** Probes official timetables so only calendars the account can actually open are offered. */
	private suspend fun detectAccessibleElements(): List<PeriodElement> {
		if (detectedElements.isNotEmpty() && detectedForUser == userId) return detectedElements
		masterDataRepository.awaitMasterData()
		val userData = masterDataRepository.currentUserData()?.user?.userData
		masterDataRepository.loadStudents()
		val isParent = userData?.elemType in setOf(
			ElementType.PARENT, ElementType.LEGAL_GUARDIAN, ElementType.APPRENTICE_REPRESENTATIVE
		)
		val candidates = buildList<PeriodElement> {
			if (!isParent) personalElement()?.let { add(it) }
			addAll(childElements())
			userData?.klassenIds.orEmpty().filter { it > 0 }.forEach { add(PeriodElement(ElementType.CLASS, it)) }
			masterDataRepository.allClasses.value.filter { masterDataRepository.isAllowed(it) }.take(6).forEach { add(it) }
			if (!isParent) {
				masterDataRepository.studentNames.value.keys.sorted().take(4)
					.forEach { add(PeriodElement(ElementType.STUDENT, it)) }
			}
		}.distinct().take(MAX_ALL_ELEMENTS + 4)

		val todayKt = kotlinx.datetime.LocalDate.parse(java.time.LocalDate.now().toString())
		val fromKt = todayKt.minus(30, DateTimeUnit.DAY)
		val toKt = todayKt.plus(14, DateTimeUnit.DAY)
		val confirmed = candidates.filter { element ->
			val result = runCatching {
				timetableRepository.timetableSource().get(
					params = TimetableRepository.TimetableParams(element.id, element.type, fromKt, toKt),
					fromCache = FromCache.IF_FAILED,
					maxAge = ONE_HOUR,
					additionalKey = userId,
				).last()
			}
			// A successful official timetable response confirms access, even during holidays.
			result.isSuccess
		}
		detectedForUser = userId
		detectedElements = confirmed
		android.util.Log.i("LocalTeacherAbsences", "Detected ${confirmed.size} accessible timetables for ${userData?.elemType}")
		return confirmed
	}

	suspend fun options(): AnalyticsOptions = AnalyticsOptions(
		school = masterDataRepository.currentUserData()?.user?.userData?.schoolName,
		targets = accessibleTargets(),
	)

	suspend fun accessibleTargets(): List<AnalyticsTarget> = buildList {
		add(AnalyticsTarget(mode = "all", name = "All accessible timetables"))
		masterDataRepository.awaitMasterData()
		val userData = masterDataRepository.currentUserData()?.user?.userData
		val isParent = userData?.elemType in setOf(
			ElementType.PARENT, ElementType.LEGAL_GUARDIAN, ElementType.APPRENTICE_REPRESENTATIVE
		)
		val isTeacher = userData?.elemType == ElementType.TEACHER
		if (isTeacher) masterDataRepository.loadStudents()
		val personal = personalElement()

		if (!isParent && personal != null) {
			add(
				AnalyticsTarget(
					mode = "personal",
					id = personal.id,
					name = userData?.displayName?.takeIf { it.isNotBlank() }
						?: masterDataRepository.getLongName(personal),
				)
			)
		}
		(childElements().map { it to masterDataRepository.getShortName(it, it.id.toString()) } + if (isTeacher) {
			masterDataRepository.studentNames.value.entries.sortedBy { it.value }
				.map { (id, name) -> PeriodElement(ElementType.STUDENT, id) to name }
		} else emptyList()).distinctBy { it.first.id }.forEach { (student, fallbackName) ->
			add(AnalyticsTarget(mode = "student", id = student.id, name = masterDataRepository.getShortName(student, fallbackName)))
		}
		val classIds = (userData?.klassenIds.orEmpty().filter { it > 0 } +
			if (isTeacher || !isParent) masterDataRepository.allClasses.value.map { it.id }
			else masterDataRepository.allClasses.value.filter { masterDataRepository.isAllowed(it) }.map { it.id }
			).distinct()
		classIds.forEach { classId ->
			add(AnalyticsTarget(mode = "class", id = classId, name = masterDataRepository.getShortName(classId, ElementType.CLASS, classId.toString())))
		}
		// Teachers can only view their own teacher calendar, not other teachers'.
		if (isTeacher && personal != null) {
			add(AnalyticsTarget(mode = "teacher", id = personal.id, name = masterDataRepository.getLongName(personal)))
		}
	}

	suspend fun buildReport(
		target: AnalyticsTarget,
		from: LocalDate,
		to: LocalDate,
	): AnalyticsReport {
		val elements = targetElements(target)
		val fromKt = from.toKotlinDate()
		val toKt = to.toKotlinDate()
		val periodById = linkedMapOf<Long, Period>()
		var cursor = fromKt
		var windowsLoaded = 0
		while (cursor <= toKt && windowsLoaded < MAX_WINDOWS) {
			val windowEnd = minOf(cursor.plus(WINDOW_DAYS, DateTimeUnit.DAY).minus(1, DateTimeUnit.DAY), toKt)
			for (element in elements) {
				runCatching {
					timetableRepository.timetableSource().get(
						params = TimetableRepository.TimetableParams(element.id, element.type, cursor, windowEnd),
						fromCache = FromCache.IF_FAILED,
						maxAge = ONE_HOUR,
						additionalKey = userId,
					).last()
				}.getOrNull()?.forEach { period ->
					val date = period.startDateTime.date
					if (date >= cursor && date <= windowEnd) periodById.putIfAbsent(period.id, period)
				}
			}
			windowsLoaded++
			cursor = windowEnd.plus(1, DateTimeUnit.DAY)
		}
		var truncated = cursor <= toKt

		val periods = periodById.values.sortedBy { it.startDateTime }
		val dataByTTId = linkedMapOf<Long, PeriodData>()
		var dataCalls = 0
		for (chunk in periods.chunked(PERIOD_DATA_CHUNK_SIZE)) {
			if (dataCalls >= MAX_PERIOD_DATA_CALLS) {
				truncated = true
				break
			}
			dataCalls++
			runCatching {
				timetableRepository.periodDataSource().get(
					params = chunk.toSet(),
					fromCache = FromCache.IF_FAILED,
					maxAge = ONE_HOUR,
					additionalKey = userId,
				).last()
			}.getOrNull()?.dataByTTId?.let { dataByTTId.putAll(it) }
		}

		val changes = mutableListOf<AnalyticsLessonChange>()
		val scheduledTeacherCounts = linkedMapOf<Long, AnalyticsChangeCount>()
		val scheduledSubjectCounts = linkedMapOf<Long, AnalyticsChangeCount>()
		val missedTeacherCounts = linkedMapOf<Long, AnalyticsChangeCount>()
		val missedSubjectCounts = linkedMapOf<Long, AnalyticsChangeCount>()
		val coverTeacherCounts = linkedMapOf<Long, AnalyticsChangeCount>()
		val weekBuckets = linkedMapOf<String, AnalyticsBucket>()

		val knownTeachers = masterDataRepository.allTeachers.value
			.map { it.id to masterDataRepository.getShortName(it, "") }
			.filter { (_, name) -> name.isNotBlank() && name != "?" }
		val normalCancelledColor = periods.filter { it.`is`(PeriodState.CANCELLED) }
			.groupingBy { it.backColor }.eachCount().maxByOrNull { it.value }?.key

		periods.forEach { period ->
			val date = period.startDateTime.date
			val weekKey = "${date.year}-W${String.format("%02d", date.toJavaLocalDate().get(WeekFields.of(Locale.GERMANY).weekOfWeekBasedYear()))}"
			val week = weekBuckets.getOrPut(weekKey) { AnalyticsBucket(key = weekKey) }
			weekBuckets[weekKey] = week.copy(scheduled = week.scheduled + 1)

			val subjects = period.elements.filter { it.type == ElementType.SUBJECT }.map { ref ->
				AnalyticsElementReference(ref.id.toString(), masterDataRepository.getShortName(ref, ref.id.toString()).takeIf { it != "?" } ?: ref.id.toString())
			}
			val teachers = period.elements.filter { it.type == ElementType.TEACHER }.map { ref ->
				AnalyticsElementReference(ref.id.toString(), masterDataRepository.getShortName(ref, ref.id.toString()).takeIf { it != "?" } ?: ref.id.toString())
			}
			teachers.forEach { teacher ->
				val teacherId = teacher.id?.toLongOrNull()
				if (teacherId != null) {
					val count = scheduledTeacherCounts.getOrPut(teacherId) { AnalyticsChangeCount(id = teacher.id, name = teacher.name) }
					scheduledTeacherCounts[teacherId] = count.copy(lessons = count.lessons + 1)
				}
			}
			subjects.forEach { subject ->
				val subjectId = subject.id?.toLongOrNull()
				if (subjectId != null) {
					val count = scheduledSubjectCounts.getOrPut(subjectId) { AnalyticsChangeCount(id = subject.id, name = subject.name) }
					scheduledSubjectCounts[subjectId] = count.copy(lessons = count.lessons + 1)
				}
			}

			val cancelled = period.`is`(PeriodState.CANCELLED)
			val eventText = dataByTTId[period.id]?.classRegEvents.orEmpty()
				.filter { !it.delete && isAbsenceOrSubstitutionEvent(it) }
				.joinToString(" · ") { listOfNotNull(masterDataRepository.getEventReasonName(it.eventReasonId), it.text).joinToString(": ").takeIf { it.isNotBlank() }.orEmpty() }
			val substitutionText = listOfNotNull(eventText, period.text.substitution.takeIf { it.isNotBlank() }, period.text.info.takeIf { it.isNotBlank() })
				.joinToString(" · ")
			val hasSubstitutionSignal = eventText.isNotBlank() || SUBSTITUTION_KEYWORDS.any { substitutionText.lowercase().contains(it) }
			if (!cancelled && !hasSubstitutionSignal) return@forEach

			val covers = mutableListOf<AnalyticsCoverPair>()
			if (substitutionText.isNotBlank()) {
				knownTeachers.forEach { (teacherId, name) ->
					val last = name.substringAfterLast(' ', name)
					if (last.length >= 3 && substitutionText.contains(last, ignoreCase = true)) {
						covers += AnalyticsCoverPair(
							original = teachers.firstOrNull() ?: AnalyticsElementReference(),
							teacher = AnalyticsElementReference(teacherId.toString(), name),
						)
					}
				}
			}
			val allEventsText = dataByTTId[period.id]?.classRegEvents.orEmpty()
				.filter { !it.delete }
				.joinToString(" · ") { listOfNotNull(masterDataRepository.getEventReasonName(it.eventReasonId), it.text).joinToString(" ") }
			val (category, exclusionReason) = classifyMissed(
				period = period,
				cancelled = cancelled,
				substitutionText = substitutionText,
				allEventsText = allEventsText,
				normalCancelledColor = normalCancelledColor,
			)
			val change = AnalyticsLessonChange(
				date = date.toString(),
				start = period.startDateTime.time.toString().take(5),
				end = period.endDateTime.time.toString().take(5),
				cancelled = cancelled,
				clash = exclusionReason,
				subjects = subjects,
				missedTeachers = teachers,
				covers = covers.distinctBy { it.teacher.id },
				missedCategory = category,
				exclusionReason = exclusionReason,
			)
			changes += change
			val currentWeek = weekBuckets[weekKey]!!
			weekBuckets[weekKey] = currentWeek.copy(
				cancelled = currentWeek.cancelled + if (cancelled) 1 else 0,
				notCancelled = currentWeek.notCancelled + if (cancelled) 0 else 1,
			)

			teachers.forEach { teacher ->
				val teacherId = teacher.id?.toLongOrNull()
				if (teacherId != null) {
					val count = missedTeacherCounts.getOrPut(teacherId) { AnalyticsChangeCount(id = teacher.id, name = teacher.name) }
					missedTeacherCounts[teacherId] = count.copy(
						cancelled = count.cancelled + if (cancelled) 1 else 0,
						covered = count.covered + change.covers.size,
					)
				}
			}
			subjects.forEach { subject ->
				val subjectId = subject.id?.toLongOrNull()
				if (subjectId != null) {
					val count = missedSubjectCounts.getOrPut(subjectId) { AnalyticsChangeCount(id = subject.id, name = subject.name) }
					missedSubjectCounts[subjectId] = count.copy(cancelled = count.cancelled + if (cancelled) 1 else 0)
				}
			}
			change.covers.forEach { cover ->
				val coverId = cover.teacher.id?.toLongOrNull()
				if (coverId != null) {
					val count = coverTeacherCounts.getOrPut(coverId) { AnalyticsChangeCount(id = cover.teacher.id, name = cover.teacher.name) }
					coverTeacherCounts[coverId] = count.copy(covered = count.covered + 1)
				}
			}
		}

		return AnalyticsReport(
			source = "local",
			dataSource = "local-direct",
			from = from.toString(),
			to = to.toString(),
			complete = !truncated,
			warnings = buildList { if (truncated) add("Range truncated for safety; narrow the period to see all lessons.") },
			windows = listOf(AnalyticsWindow(from = from.toString(), to = to.toString(), status = if (truncated) "partial" else "observed")),
			teachers = scheduledTeacherCounts.values.mapIndexed { index, count ->
				AnalyticsTeacher(
					id = count.id,
					name = count.name,
					rank = index + 1,
					scheduled = count.lessons,
					cancelled = missedTeacherCounts[count.id?.toLongOrNull()]?.cancelled ?: 0,
				)
			},
			uniqueLessons = periods.size,
			cancelledLessons = changes.count { it.cancelled },
			coveredLessons = changes.sumOf { it.covers.size },
			lessonChanges = changes,
			missedTeachers = missedTeacherCounts.values.toList(),
			missedSubjects = (scheduledSubjectCounts.keys + missedSubjectCounts.keys).distinct().map { id ->
				val scheduled = scheduledSubjectCounts[id]
				val missed = missedSubjectCounts[id]
				AnalyticsChangeCount(
					id = id.toString(),
					name = scheduled?.name ?: missed?.name.orEmpty(),
					lessons = scheduled?.lessons ?: 0,
					cancelled = missed?.cancelled ?: 0,
				)
			},
			coverTeachers = coverTeacherCounts.values.toList(),
			byWeek = weekBuckets.values.sortedBy { it.key },
		)
	}

	private suspend fun personalElement(): PeriodElement? =
		masterDataRepository.currentUserData()?.user?.userData?.getUsablePeriodElement()
			?: masterDataRepository.currentUserData()?.user?.userData?.getFallbackPeriodElements()?.firstOrNull()

	private suspend fun childElements(): List<PeriodElement> =
		masterDataRepository.currentUserData()?.user?.userData?.children.orEmpty()
			.mapNotNull { it?.id?.takeIf { id -> id > 0 } }
			.distinct()
			.map { PeriodElement(ElementType.STUDENT, it) }

	private suspend fun targetElements(target: AnalyticsTarget): List<PeriodElement> = when (target.mode) {
		"all" -> detectAccessibleElements().take(MAX_ALL_ELEMENTS)
		"personal" -> listOfNotNull(personalElement())
		"student" -> target.id?.let { listOf(PeriodElement(ElementType.STUDENT, it)) }.orEmpty()
		"teacher" -> target.id?.let { listOf(PeriodElement(ElementType.TEACHER, it)) }.orEmpty()
		"class", "class-history" -> target.id?.let { listOf(PeriodElement(ElementType.CLASS, it)) }.orEmpty()
		else -> emptyList()
	}

	/** Categories used by the dashboard toggle and examples. */
	private fun classifyMissed(
		period: Period,
		cancelled: Boolean,
		substitutionText: String,
		allEventsText: String,
		normalCancelledColor: String?,
	): Pair<String, String?> {
		val combined = "$substitutionText $allEventsText".lowercase()
		if (SCHOOL_TRIP_KEYWORDS.any { combined.contains(it) }) {
			return "school_trip" to "School trip / whole-day event (not a teacher absence)"
		}
		val hasSubstitution = period.elements.any { it.id != it.orgId } ||
			PeriodState.IRREGULAR in period.`is` ||
			COLLISION_KEYWORDS.any { combined.contains(it) }
		if (hasSubstitution && !cancelled) {
			return "collision" to "Lesson moved / replaced by another lesson"
		}
		if (cancelled && hasSubstitution) {
			return "collision" to "Cancelled but replaced or collided with another lesson"
		}
		if (cancelled && normalCancelledColor != null && period.backColor != normalCancelledColor) {
			return "special" to "Different cancellation shading (special school event)"
		}
		if (cancelled && SPECIAL_CANCELLATION_KEYWORDS.any { combined.contains(it) }) {
			return "special" to "Special cancellation reason"
		}
		return "teacher_absence" to null
	}

	private fun isAbsenceOrSubstitutionEvent(event: com.deelabs.untisplus.api.model.untis.classreg.ClassRegEvent): Boolean {
		val reason = masterDataRepository.getEventReasonName(event.eventReasonId).orEmpty()
		val combined = "$reason ${event.text.orEmpty()}".lowercase()
		return (CANCELLATION_KEYWORDS + SUBSTITUTION_KEYWORDS).any { combined.contains(it) }
	}

	private fun LocalDate.toKotlinDate() = kotlinx.datetime.LocalDate.parse(toString())

	private companion object {
		const val ONE_HOUR = 60 * 60 * 1000L
		const val WINDOW_DAYS = 30
		const val MAX_WINDOWS = 12
		const val MAX_CLASSES = 12
		const val MAX_ELEMENTS_PER_TYPE = 24
		const val MAX_STUDENT_TARGETS = 50
		const val MAX_ALL_ELEMENTS = 8
		const val PERIOD_DATA_CHUNK_SIZE = 20
		const val MAX_PERIOD_DATA_CALLS = 60
		val CANCELLATION_KEYWORDS = listOf("entfall", "ausfall", "fällt aus", "verfällt", "cancel", "cancelled", "canceled")
		val SUBSTITUTION_KEYWORDS = listOf("vertretung", "vertritt", "substitut", "substitute", "cover", "ersatz")
		val SCHOOL_TRIP_KEYWORDS = listOf("ausflug", "klassenfahrt", "exkursion", "wandertag", "schulveranstaltung", "school trip", "excursion", "trip", "lager")
		val COLLISION_KEYWORDS = listOf("klub", "club", "verlegt", "zusatzunterricht", "collision", "collides", "überschneid", "ag ")
		val SPECIAL_CANCELLATION_KEYWORDS = listOf("pädagogischer tag", "fortbildung", "konferenz", "ferien", "feiertag", "prüfung", "freistellung")
	}
}
