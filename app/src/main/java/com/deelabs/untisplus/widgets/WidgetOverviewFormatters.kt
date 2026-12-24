package com.deelabs.untisplus.widgets

import com.deelabs.untisplus.ui.pages.holidays.FreeCalendar
import com.deelabs.untisplus.ui.pages.holidays.FreeKind
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.max

private val TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_FORMATTER = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)
private const val MIN_FREE_SLOT_MINUTES = 10

internal data class WidgetOverviewLesson(
	val start: LocalDateTime,
	val end: LocalDateTime,
	val subject: String,
	val detail: String,
	val isCancelled: Boolean = false,
	val isIrregular: Boolean = false,
	val isExam: Boolean = false,
)

internal data class WidgetOverviewHoliday(
	val currentName: String? = null,
	val currentEnd: LocalDate? = null,
	val currentDaysLeft: Int = 0,
	val nextName: String,
	val nextStart: LocalDate,
	val nextEnd: LocalDate,
	val lengthDays: Int,
	val schoolDaysUntil: Int,
	val calendarDaysUntil: Int,
)

internal data class WidgetDayOverview(
	val title: String = "",
	val lessons: List<WidgetOverviewLesson> = emptyList(),
	val upcomingLessons: List<WidgetOverviewLesson> = emptyList(),
	val holiday: WidgetOverviewHoliday? = null,
	val message: String? = null,
)

internal enum class WidgetNextLessonPhase { CURRENT, FREE_NOW, NEXT, TOMORROW, EMPTY }

internal data class WidgetNextLessonState(
	val phase: WidgetNextLessonPhase = WidgetNextLessonPhase.EMPTY,
	val lesson: WidgetOverviewLesson? = null,
	val countdownMinutes: Int? = null,
	val startsAt: String? = null,
	val freeMinutes: Int? = null,
	val preview: WidgetOverviewLesson? = null,
	val previewIsTomorrow: Boolean = false,
	val message: String? = null,
)

internal enum class WidgetDailyEntryKind { LESSON, CANCELLED, FREE_SLOT }

internal data class WidgetDailyEntry(
	val start: LocalDateTime,
	val end: LocalDateTime,
	val subject: String,
	val detail: String,
	val kind: WidgetDailyEntryKind,
) {
	val minutes: Int get() = Duration.between(start, end).toMinutes().toInt().coerceAtLeast(0)
}

internal data class WidgetDailyOverviewState(
	val entries: List<WidgetDailyEntry> = emptyList(),
	val lessonCount: Int = 0,
	val cancellationCount: Int = 0,
	val freeSlotCount: Int = 0,
	val hiddenCount: Int = 0,
	val isFreeToday: Boolean = false,
	val message: String? = null,
	val holiday: WidgetOverviewHoliday? = null,
)

internal data class WidgetHolidayState(
	val holiday: WidgetOverviewHoliday? = null,
	val message: String? = null,
)

internal fun formatWidgetTimeRange(start: LocalDateTime, end: LocalDateTime): String =
	"${start.format(TIME_FORMATTER)}–${end.format(TIME_FORMATTER)}"

internal fun formatWidgetDateRange(start: LocalDate, end: LocalDate): String {
	val formattedStart = start.toJavaLocalDate().format(DATE_FORMATTER)
	return if (start == end) formattedStart
	else "$formattedStart–${end.toJavaLocalDate().format(DATE_FORMATTER)}"
}

/** Builds the holiday countdown solely from official WebUntis master-data holidays. */
internal fun buildWidgetOverviewHoliday(
	calendar: FreeCalendar,
	today: LocalDate,
): WidgetOverviewHoliday? {
	val current = calendar.stretchAt(today)?.takeIf { it.kind != FreeKind.WOCHENENDE }
	val next = calendar.nextFerien(today) ?: calendar.nextStretch(today) ?: return null
	return WidgetOverviewHoliday(
		currentName = current?.title,
		currentEnd = current?.end,
		currentDaysLeft = current?.let { max(0, (it.end.toEpochDays() - today.toEpochDays()).toInt() + 1) } ?: 0,
		nextName = next.title,
		nextStart = next.start,
		nextEnd = next.end,
		lengthDays = next.length,
		schoolDaysUntil = calendar.schoolDaysBetween(today, next.start),
		calendarDaysUntil = max(0, (next.start.toEpochDays() - today.toEpochDays()).toInt()),
	)
}

/**
 * Picks the lesson in progress, the next lesson (including tomorrow), and a
 * compact preview of the lesson after it. Cancelled lessons are skipped.
 */
internal fun buildWidgetNextLessonState(
	now: LocalDateTime,
	overview: WidgetDayOverview,
): WidgetNextLessonState {
	if (overview.message != null) {
		return WidgetNextLessonState(message = overview.message)
	}

	val candidates = (overview.lessons + overview.upcomingLessons)
		.filterNot { it.isCancelled }
		.sortedBy { it.start }
	val remaining = candidates.filter { it.end.isAfter(now) }
	val active = remaining.firstOrNull { it.start <= now }
	val next = remaining.firstOrNull { it.start > now }

	val lesson = active ?: next
		?: return WidgetNextLessonState(message = null)

	val startsInMinutes = next?.let { ceilMinutes(Duration.between(now, it.start)) }
	val preview = when {
		active != null -> next
		else -> remaining.firstOrNull { it.start > lesson.start }
	}
	val phase = when {
		active != null -> WidgetNextLessonPhase.CURRENT
		next == null -> WidgetNextLessonPhase.EMPTY
		next.start.toLocalDate() > now.toLocalDate() -> WidgetNextLessonPhase.TOMORROW
		overview.lessons.any { it.start <= now && it.end <= now && !it.isCancelled } -> WidgetNextLessonPhase.FREE_NOW
		else -> WidgetNextLessonPhase.NEXT
	}

	return WidgetNextLessonState(
		phase = phase,
		lesson = lesson,
		countdownMinutes = if (active != null) ceilMinutes(Duration.between(now, active.end)) else startsInMinutes,
		startsAt = if (active == null && (startsInMinutes ?: 0) > 90) next?.start?.format(TIME_FORMATTER) else null,
		freeMinutes = if (phase == WidgetNextLessonPhase.FREE_NOW) startsInMinutes else null,
		preview = preview,
		previewIsTomorrow = preview != null && preview.start.toLocalDate() > now.toLocalDate(),
	)
}

/**
 * Builds today's timeline: lessons, cancellations, and highlighted free gaps
 * between lesson blocks (including cancelled blocks, which are also free).
 */
internal fun buildWidgetDailyOverviewState(
	overview: WidgetDayOverview,
	maxEntries: Int = 6,
): WidgetDailyOverviewState {
	if (overview.message != null) {
		return WidgetDailyOverviewState(
			message = overview.message,
			holiday = overview.holiday,
		)
	}

	val sorted = overview.lessons.sortedBy { it.start }
	val entries = mutableListOf<WidgetDailyEntry>()
	sorted.forEachIndexed { index, lesson ->
		if (index > 0) {
			val previous = sorted[index - 1]
			val gapMinutes = Duration.between(previous.end, lesson.start).toMinutes().toInt()
			if (gapMinutes >= MIN_FREE_SLOT_MINUTES) {
				entries.add(
					WidgetDailyEntry(
						start = previous.end,
						end = lesson.start,
						subject = "",
						detail = "",
						kind = WidgetDailyEntryKind.FREE_SLOT,
					)
				)
			}
		}
		entries.add(
			WidgetDailyEntry(
				start = lesson.start,
				end = lesson.end,
				subject = lesson.subject,
				detail = lesson.detail,
				kind = if (lesson.isCancelled) WidgetDailyEntryKind.CANCELLED else WidgetDailyEntryKind.LESSON,
			)
		)
	}

	val limit = maxEntries.coerceAtLeast(0)
	return WidgetDailyOverviewState(
		entries = entries.take(limit),
		lessonCount = entries.count { it.kind == WidgetDailyEntryKind.LESSON },
		cancellationCount = entries.count { it.kind == WidgetDailyEntryKind.CANCELLED },
		freeSlotCount = entries.count { it.kind == WidgetDailyEntryKind.FREE_SLOT },
		hiddenCount = (entries.size - limit).coerceAtLeast(0),
		isFreeToday = entries.isEmpty(),
		holiday = overview.holiday,
	)
}

private fun ceilMinutes(duration: Duration): Int =
	max(1, (duration.seconds + 59).div(60).toInt())
