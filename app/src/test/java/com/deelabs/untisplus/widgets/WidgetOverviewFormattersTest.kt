package com.deelabs.untisplus.widgets

import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.enumeration.PeriodState
import com.deelabs.untisplus.api.model.untis.timetable.Period
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.api.model.untis.timetable.PeriodText
import com.deelabs.untisplus.data.database.entities.HolidayEntity
import com.deelabs.untisplus.data.repository.DefaultMasterDataRepository
import com.deelabs.untisplus.ui.pages.holidays.FreeCalendar
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime as KotlinLocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class WidgetOverviewFormattersTest {
	private fun lesson(
		start: String,
		end: String,
		subject: String = "Math",
		detail: String = "5a · Mue · R204",
		cancelled: Boolean = false,
	) = WidgetOverviewLesson(
		start = LocalDateTime.parse(start),
		end = LocalDateTime.parse(end),
		subject = subject,
		detail = detail,
		isCancelled = cancelled,
	)

	@Test
	fun currentLesson_showsCountdownAndNextPreview() {
		val overview = WidgetDayOverview(
			lessons = listOf(
				lesson("2026-12-24T08:00", "2026-12-24T08:45", "Math"),
				lesson("2026-12-24T09:00", "2026-12-24T09:45", "English"),
				lesson("2026-12-24T10:00", "2026-12-24T10:45", "Physics"),
			),
		)

		val state = buildWidgetNextLessonState(LocalDateTime.parse("2026-12-24T08:30"), overview)

		assertEquals(WidgetNextLessonPhase.CURRENT, state.phase)
		assertEquals("Math", state.lesson?.subject)
		assertEquals(15, state.countdownMinutes)
		assertEquals("English", state.preview?.subject)
		assertFalse(state.previewIsTomorrow)
	}

	@Test
	fun freeGap_betweenLessons_showsFreeNowAndUpcomingLesson() {
		val overview = WidgetDayOverview(
			lessons = listOf(
				lesson("2026-12-24T08:00", "2026-12-24T08:45", "Math"),
				lesson("2026-12-24T09:30", "2026-12-24T10:15", "English"),
				lesson("2026-12-24T10:30", "2026-12-24T11:15", "Physics"),
			),
		)

		val state = buildWidgetNextLessonState(LocalDateTime.parse("2026-12-24T09:00"), overview)

		assertEquals(WidgetNextLessonPhase.FREE_NOW, state.phase)
		assertEquals("English", state.lesson?.subject)
		assertEquals(30, state.freeMinutes)
		assertEquals("Physics", state.preview?.subject)
	}

	@Test
	fun cancelledLesson_isSkippedAndTomorrowIsUsed() {
		val overview = WidgetDayOverview(
			lessons = listOf(lesson("2026-12-24T08:00", "2026-12-24T08:45", "Math", cancelled = true)),
			upcomingLessons = listOf(lesson("2026-12-25T08:00", "2026-12-25T08:45", "Biology")),
		)

		val state = buildWidgetNextLessonState(LocalDateTime.parse("2026-12-24T09:00"), overview)

		assertEquals(WidgetNextLessonPhase.TOMORROW, state.phase)
		assertEquals("Biology", state.lesson?.subject)
	}

	@Test
	fun emptyOverview_returnsEmptyPhase() {
		val state = buildWidgetNextLessonState(LocalDateTime.parse("2026-12-24T09:00"), WidgetDayOverview())

		assertEquals(WidgetNextLessonPhase.EMPTY, state.phase)
		assertNull(state.lesson)
		assertNull(state.message)
	}

	@Test
	fun dailyOverview_highlightsFreeSlotsAndCancellations() {
		val overview = WidgetDayOverview(
			lessons = listOf(
				lesson("2026-12-24T08:00", "2026-12-24T08:45", "Math"),
				lesson("2026-12-24T09:00", "2026-12-24T09:45", "English", cancelled = true),
				lesson("2026-12-24T11:00", "2026-12-24T11:45", "Physics"),
			),
		)

		val state = buildWidgetDailyOverviewState(overview)

		assertEquals(2, state.lessonCount)
		assertEquals(1, state.cancellationCount)
		assertEquals(2, state.freeSlotCount)
		assertEquals(5, state.entries.size)
		assertEquals(WidgetDailyEntryKind.LESSON, state.entries[0].kind)
		assertEquals(WidgetDailyEntryKind.FREE_SLOT, state.entries[1].kind)
		assertEquals(15, state.entries[1].minutes)
		assertEquals(WidgetDailyEntryKind.CANCELLED, state.entries[2].kind)
		assertEquals(WidgetDailyEntryKind.FREE_SLOT, state.entries[3].kind)
		assertEquals(75, state.entries[3].minutes)
		assertEquals(WidgetDailyEntryKind.LESSON, state.entries[4].kind)
		assertFalse(state.isFreeToday)
	}

	@Test
	fun dailyOverview_capsEntriesButKeepsWholeDayCounts() {
		val overview = WidgetDayOverview(
			lessons = listOf(
				lesson("2026-12-24T08:00", "2026-12-24T08:45", "A"),
				lesson("2026-12-24T09:00", "2026-12-24T09:45", "B"),
				lesson("2026-12-24T10:00", "2026-12-24T10:45", "C"),
				lesson("2026-12-24T11:00", "2026-12-24T11:45", "D"),
			),
		)

		val state = buildWidgetDailyOverviewState(overview, maxEntries = 2)

		assertEquals(2, state.entries.size)
		assertEquals(4, state.lessonCount)
		assertEquals(5, state.hiddenCount)
	}

	@Test
	fun holidayCountdown_countsOnlySchoolDaysUntilFerien() {
		// Friday 18.12.2026 -> Christmas holidays start Saturday 19.12.2026.
		// Mon 14..Fri 18 Dec are five school days; the weekend is excluded.
		val holidays = listOf(
			HolidayEntity(
				id = 1,
				name = "Weihnachtsferien",
				longName = "Weihnachtsferien",
				startDate = LocalDate(2026, 12, 19),
				endDate = LocalDate(2027, 1, 6),
			),
		)
		val calendar = FreeCalendar.build(holidays, LocalDate(2026, 8, 1)..LocalDate(2027, 7, 31))

		val holiday = buildWidgetOverviewHoliday(calendar, LocalDate(2026, 12, 14))

		assertEquals("Weihnachtsferien", holiday?.nextName)
		assertEquals(5, holiday?.schoolDaysUntil)
		assertEquals(5, holiday?.calendarDaysUntil)
		assertEquals(19, holiday?.lengthDays)
		assertNull(holiday?.currentName)
	}

	@Test
	fun holidayCountdown_detectsOngoingHoliday() {
		val holidays = listOf(
			HolidayEntity(
				id = 1,
				name = "Weihnachtsferien",
				longName = "Weihnachtsferien",
				startDate = LocalDate(2026, 12, 19),
				endDate = LocalDate(2027, 1, 6),
			),
			HolidayEntity(
				id = 2,
				name = "Osterferien",
				longName = "Osterferien",
				startDate = LocalDate(2027, 3, 22),
				endDate = LocalDate(2027, 4, 2),
			),
		)
		val calendar = FreeCalendar.build(holidays, LocalDate(2026, 8, 1)..LocalDate(2027, 7, 31))

		val holiday = buildWidgetOverviewHoliday(calendar, LocalDate(2026, 12, 24))

		assertEquals("Weihnachtsferien", holiday?.currentName)
		assertEquals(14, holiday?.currentDaysLeft)
		assertEquals("Osterferien", holiday?.nextName)
		assertTrue((holiday?.schoolDaysUntil ?: 0) > 0)
	}

	@Test
	fun mergeWidgetPeriods_combinesContemporaneousPeriods() {
		val first = period(
			id = 1,
			start = "2026-12-24T08:00",
			end = "2026-12-24T08:45",
			subjectId = 10,
			classId = 1,
			teacherId = 2,
			roomId = 3,
		)
		val second = first.copy(
			id = 2,
			elements = listOf(
				PeriodElement(ElementType.SUBJECT, 11),
				PeriodElement(ElementType.CLASS, 4),
			),
		)

		val merged = mergeWidgetPeriods(listOf(second, first), DefaultMasterDataRepository(), "Lesson")

		assertEquals(1, merged.size)
		assertEquals("SUBJECT:10, SUBJECT:11", merged[0].subject)
		assertEquals("CLASS:1, CLASS:4 · TEACHER:2 · ROOM:3", merged[0].detail)
		assertEquals(LocalDateTime.parse("2026-12-24T08:00"), merged[0].start)
		assertEquals(LocalDateTime.parse("2026-12-24T08:45"), merged[0].end)
		assertFalse(merged[0].isCancelled)
	}

	@Test
	fun mergeWidgetPeriods_keepsCancelledStateWhenAllPeriodsCancelled() {
		val cancelled = period(
			id = 1,
			start = "2026-12-24T08:00",
			end = "2026-12-24T08:45",
			states = listOf(PeriodState.CANCELLED),
		)

		val merged = mergeWidgetPeriods(listOf(cancelled), DefaultMasterDataRepository(), "Lesson")

		assertTrue(merged[0].isCancelled)
		assertEquals("SUBJECT:10", merged[0].subject)
	}

	private fun period(
		id: Long,
		start: String,
		end: String,
		subjectId: Long = 10,
		classId: Long = 1,
		teacherId: Long = 2,
		roomId: Long = 3,
		states: List<PeriodState> = listOf(PeriodState.REGULAR),
	) = Period(
		id = id,
		lessonId = id,
		startDateTime = KotlinLocalDateTime.parse(start),
		endDateTime = KotlinLocalDateTime.parse(end),
		foreColor = "",
		backColor = "",
		innerForeColor = "",
		innerBackColor = "",
		text = PeriodText(lesson = "", substitution = "", info = ""),
		elements = listOf(
			PeriodElement(ElementType.SUBJECT, subjectId),
			PeriodElement(ElementType.CLASS, classId),
			PeriodElement(ElementType.TEACHER, teacherId),
			PeriodElement(ElementType.ROOM, roomId),
		),
		`is` = states,
		homeWorks = emptyList(),
	)
}
