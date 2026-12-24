package com.deelabs.untisplus.widgets

import android.content.Context
import com.deelabs.untisplus.R
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.Period
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.data.database.entities.HolidayEntity
import com.deelabs.untisplus.data.database.entities.User
import com.deelabs.untisplus.data.database.entities.UserDao
import com.deelabs.untisplus.data.database.entities.getDisplayedName
import com.deelabs.untisplus.data.repository.MasterDataRepository
import com.deelabs.untisplus.data.repository.TimetableRepository
import com.deelabs.untisplus.data.repository.UserSettingsRepository
import com.deelabs.untisplus.models.PeriodItem
import com.deelabs.untisplus.models.mergeValuesWith
import com.deelabs.untisplus.ui.pages.holidays.FreeCalendar
import crocodile8.universal_cache.FromCache
import kotlinx.coroutines.flow.last
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toKotlinLocalDate
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val OVERVIEW_DAYS = 8
private const val CACHE_MAX_AGE_MS = 10 * 60 * 1000L

/**
 * Loads the shared overview data for the next-lesson and daily-overview widgets.
 * All data comes from the configured profile's official WebUntis connection and
 * locally synced master data; no proxy or third-party service is contacted.
 */
internal class WidgetOverviewLoader : KoinComponent {
	private val userDao by inject<UserDao>()
	private val timetableRepository by inject<TimetableRepository>()
	private val userSettingsRepository by inject<UserSettingsRepository>()

	suspend fun load(context: Context, configuration: WidgetConfiguration): WidgetDayOverview {
		val user = userDao.getById(configuration.userId)
			?: return WidgetDayOverview(message = context.getString(R.string.widget_timetable_no_profile))

		val element = resolveWidgetElement(configuration, user, userSettingsRepository)
			?: return WidgetDayOverview(message = context.getString(R.string.widget_timetable_no_element))

		val data = userDao.getByIdWithData(user.id)
		val title = WidgetMasterData(data).getShortName(element, user.getDisplayedName(context))
		val today = java.time.LocalDate.now().toKotlinLocalDate()
		val holiday = buildWidgetOverviewHoliday(buildWidgetFreeCalendar(data?.holidays.orEmpty(), today), today)

		val periods = loadPeriods(user, element, today)
		if (periods == null) {
			return WidgetDayOverview(
				title = title,
				holiday = holiday,
				message = context.getString(R.string.widget_timetable_load_error),
			)
		}

		val lessons = mergeWidgetPeriods(
			periods = periods,
			masterData = WidgetMasterData(data),
			unknownSubject = context.getString(R.string.widget_timetable_lesson_unknown),
		)
		val todayDate = today.toJavaLocalDate()
		return WidgetDayOverview(
			title = title,
			lessons = lessons.filter { it.start.toLocalDate() == todayDate },
			upcomingLessons = lessons.filter { it.start.toLocalDate() > todayDate },
			holiday = holiday,
		)
	}

	/** Holiday countdown needs only official master data already stored locally. */
	suspend fun loadHoliday(context: Context, configuration: WidgetConfiguration): WidgetHolidayState {
		val user = userDao.getById(configuration.userId)
			?: return WidgetHolidayState(message = context.getString(R.string.widget_timetable_no_profile))
		val today = java.time.LocalDate.now().toKotlinLocalDate()
		val holidays = userDao.getByIdWithData(user.id)?.holidays.orEmpty()
		val holiday = buildWidgetOverviewHoliday(buildWidgetFreeCalendar(holidays, today), today)
			?: return WidgetHolidayState(message = context.getString(R.string.widget_overview_holidays_unavailable))
		return WidgetHolidayState(holiday = holiday)
	}

	private suspend fun loadPeriods(
		user: User,
		element: PeriodElement,
		today: LocalDate,
	): List<Period>? {
		val params = TimetableRepository.TimetableParams(
			elementId = element.id,
			elementType = element.type,
			startDate = today,
			endDate = today.plus(OVERVIEW_DAYS - 1, DateTimeUnit.DAY),
		)
		val source = timetableRepository.timetableSource(user)
		return runCatching {
			source.get(
				params = params,
				fromCache = FromCache.CACHED_THEN_LOAD,
				maxAge = CACHE_MAX_AGE_MS,
				additionalKey = user.id
			).last()
		}.getOrNull() ?: runCatching {
			source.get(
				params = params,
				fromCache = FromCache.ONLY,
				additionalKey = user.id
			).last()
		}.getOrNull()
	}
}

/** Mirrors the Holidays screen's range logic around the locally stored master data. */
internal fun buildWidgetFreeCalendar(
	holidays: List<HolidayEntity>,
	today: LocalDate,
): FreeCalendar {
	val dated = holidays.mapNotNull { it.startDate } + holidays.mapNotNull { it.endDate }
	val rangeStart = dated.minOrNull() ?: today.minus(1, DateTimeUnit.YEAR)
	val rangeEnd = dated.maxOrNull() ?: today.plus(2, DateTimeUnit.YEAR)
	return FreeCalendar.build(holidays, minOf(rangeStart, today)..maxOf(rangeEnd, today))
}

/** Merges contemporaneous periods just like the timetable screen. */
internal fun mergeWidgetPeriods(
	periods: List<Period>,
	masterData: MasterDataRepository,
	unknownSubject: String,
): List<WidgetOverviewLesson> = periods
	.map { PeriodItem(masterData, it) }
	.groupBy { it.originalPeriod.startDateTime }
	.map { (_, group) ->
		val first = group.first()
		group.drop(1).forEach { first.mergeValuesWith(it) }
		WidgetOverviewLesson(
			start = first.originalPeriod.startDateTime.toJavaLocalDateTime(),
			end = group.maxOf { it.originalPeriod.endDateTime }.toJavaLocalDateTime(),
			subject = first.getShort(ElementType.SUBJECT)
				.split(", ").filter { it.isNotBlank() }.sorted().joinToString(", ")
				.ifBlank { first.originalPeriod.text.lesson }
				.ifBlank { unknownSubject },
			detail = listOf(
				first.getShort(ElementType.CLASS),
				first.getShort(ElementType.TEACHER),
				first.getShort(ElementType.ROOM),
			).map { group ->
				group.split(", ").filter { it.isNotBlank() }.sorted().joinToString(", ")
			}.filter { it.isNotBlank() }.joinToString(" · "),
			isCancelled = group.all { it.isCancelled() },
			isIrregular = group.any { it.isIrregular() },
			isExam = group.any { it.isExam() },
		)
	}
	.sortedBy { it.start }
