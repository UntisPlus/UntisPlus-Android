package com.deelabs.untisplus.ui.pages.holidays

import com.deelabs.untisplus.data.database.entities.HolidayEntity
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.toJavaLocalDate
import java.time.DayOfWeek
import java.time.temporal.ChronoUnit
import kotlin.math.max

/**
 * GreatUntis-style free-day calendar built exclusively from official WebUntis
 * master-data holidays (school holidays, public holidays and free days).
 * No third-party holiday service is contacted.
 */
enum class FreeKind { FERIEN, FEIERTAG, BRUECKENTAG, SCHULFREI, WOCHENENDE }

data class FreeDay(
	val date: LocalDate,
	val kind: FreeKind,
	val name: String,
)

data class FreeStretch(
	val start: LocalDate,
	val end: LocalDate,
	val title: String,
	val kind: FreeKind,
	val days: List<FreeDay>,
) {
	val length: Int = (end.toEpochDays() - start.toEpochDays() + 1).toInt().coerceAtLeast(1)

	val label: String
		get() {
			fun fmt(d: LocalDate): String {
				val java = d.toJavaLocalDate()
				val dow = when (java.dayOfWeek) {
					DayOfWeek.MONDAY -> "Mo"
					DayOfWeek.TUESDAY -> "Di"
					DayOfWeek.WEDNESDAY -> "Mi"
					DayOfWeek.THURSDAY -> "Do"
					DayOfWeek.FRIDAY -> "Fr"
					DayOfWeek.SATURDAY -> "Sa"
					DayOfWeek.SUNDAY -> "So"
				}
				return "$dow %02d.%02d.".format(java.dayOfMonth, java.monthValue)
			}
			return if (length == 1) "${fmt(start)} · 1 Tag frei" else "${fmt(start)} – ${fmt(end)} · $length Tage frei"
		}
}

object HolidayNames {
	val GERMAN_PUBLIC_HOLIDAYS = listOf(
		"Neujahr", "Heilige Drei Könige", "Karfreitag", "Ostersonntag", "Ostermontag",
		"Tag der Arbeit", "Christi Himmelfahrt", "Pfingstsonntag", "Pfingstmontag",
		"Fronleichnam", "Mariä Himmelfahrt", "Tag der Deutschen Einheit",
		"Reformationstag", "Allerheiligen", "Buß- und Bettag",
		"1. Weihnachtsfeiertag", "2. Weihnachtsfeiertag", "1. Weihnachtstag",
		"2. Weihnachtstag", "Erster Weihnachtstag", "Zweiter Weihnachtstag",
		"Heiligabend", "Silvester",
	)
	val KNOWN_SCHOOL_HOLIDAYS = listOf(
		"Herbstferien", "Weihnachtsferien", "Osterferien", "Pfingstferien", "Sommerferien", "Winterferien",
	)
	private val ALL_KNOWN_HOLIDAYS = GERMAN_PUBLIC_HOLIDAYS + KNOWN_SCHOOL_HOLIDAYS
	private val DATE_PATTERN = Regex("""^\d{1,2}\.\d{1,2}\b.*""")
	private val FERIEN_PATTERN = Regex("""(?i)^ferien\s*\d*$""")
	val BRUECKENTAG_NAMES = setOf("brückentag", "beweglicher ferientag", "rosenmontag", "veilchendienstag", "weiberfastnacht", "fastnachtsdienstag")

	fun isUnnamed(text: String?): Boolean {
		val trimmed = text?.trim() ?: return true
		return trimmed.isEmpty() || trimmed.equals("unnamed", ignoreCase = true)
			|| DATE_PATTERN.matches(trimmed) || FERIEN_PATTERN.matches(trimmed)
	}

	fun cleanNamed(raw: String): String {
		var cleaned = raw.trim().replace(Regex("""_\d+$"""), "").trim()
		cleaned = when {
			cleaned.equals("Sommferferien", ignoreCase = true) -> "Sommerferien"
			cleaned.equals("Chr. Himmelfahrt", ignoreCase = true) -> "Christi Himmelfahrt"
			cleaned.equals("Osterferiern", ignoreCase = true) -> "Osterferien"
			else -> cleaned
		}
		if (cleaned.length <= 20) {
			ALL_KNOWN_HOLIDAYS.firstOrNull { it.startsWith(cleaned, ignoreCase = true) }?.let { cleaned = it }
		}
		return cleaned
	}

	fun kindFor(name: String): FreeKind {
		val lower = name.lowercase().trim()
		return when {
			lower.contains("ferien") && !BRUECKENTAG_NAMES.contains(lower) -> FreeKind.FERIEN
			GERMAN_PUBLIC_HOLIDAYS.any { it.equals(name, ignoreCase = true) } || lower == "chr. himmelfahrt" -> FreeKind.FEIERTAG
			BRUECKENTAG_NAMES.contains(lower) || lower.startsWith("tag nach ") -> FreeKind.BRUECKENTAG
			else -> FreeKind.SCHULFREI
		}
	}

	fun easterSunday(year: Int): java.time.LocalDate {
		val a = year % 19
		val b = year / 100
		val c = year % 100
		val d = b / 4
		val e = b % 4
		val f = (b + 8) / 25
		val g = (b - f + 1) / 3
		val h = (19 * a + b - d - g + 15) % 30
		val i = c / 4
		val k = c % 4
		val l = (32 + 2 * e + 2 * i - h - k) % 7
		val m = (a + 11 * h + 22 * l) / 451
		val month = (h + l - 7 * m + 114) / 31
		val day = ((h + l - 7 * m + 114) % 31) + 1
		return java.time.LocalDate.of(year, month, day)
	}

	/** Derives a name/kind for WebUntis entries stored only as a date ("25.5.2026"). */
	fun deriveUnnamed(
		date: LocalDate,
		isFeiertag: (java.time.LocalDate) -> Boolean,
		isWeekendOrFree: (java.time.LocalDate) -> Boolean,
	): Pair<String, FreeKind> {
		val java = date.toJavaLocalDate()
		val easter = easterSunday(java.year)
		when (java) {
			easter.minusDays(52) -> return "Weiberfastnacht" to FreeKind.BRUECKENTAG
			easter.minusDays(48) -> return "Rosenmontag" to FreeKind.BRUECKENTAG
			easter.minusDays(47) -> return "Veilchendienstag" to FreeKind.BRUECKENTAG
			easter.plusDays(39) -> return "Christi Himmelfahrt" to FreeKind.FEIERTAG
			easter.plusDays(50) -> return "Pfingstmontag" to FreeKind.FEIERTAG
			easter.plusDays(60) -> return "Fronleichnam" to FreeKind.FEIERTAG
		}
		val beforeFeiertag = isFeiertag(java.plusDays(1)) && isWeekendOrFree(java.minusDays(1))
		val afterFeiertag = isFeiertag(java.minusDays(1)) && isWeekendOrFree(java.plusDays(1))
		return if (beforeFeiertag || afterFeiertag)
			"Brückentag" to FreeKind.BRUECKENTAG
		else "Beweglicher Ferientag" to FreeKind.SCHULFREI
	}
}

class FreeCalendar private constructor(
	private val dayMap: Map<LocalDate, FreeDay>,
	private val stretchList: List<FreeStretch>,
) {
	fun freeDay(date: LocalDate): FreeDay? {
		dayMap[date]?.let { return it }
		val dow = date.toJavaLocalDate().dayOfWeek
		return if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY)
			FreeDay(date, FreeKind.WOCHENENDE, "Wochenende") else null
	}

	fun stretchAt(date: LocalDate): FreeStretch? = stretchList.firstOrNull { date in it.start..it.end }
	fun nextStretch(after: LocalDate): FreeStretch? = stretchList.firstOrNull { it.start > after }
	fun nextFerien(after: LocalDate): FreeStretch? = stretchList.firstOrNull { it.kind == FreeKind.FERIEN && it.start > after }
	fun stretches(): List<FreeStretch> = stretchList

	/** Mon–Fri days in [from, to) that are not free. */
	fun schoolDaysBetween(from: LocalDate, to: LocalDate): Int {
		if (from >= to) return 0
		var count = 0
		var curr = from
		while (curr < to) {
			val dow = curr.toJavaLocalDate().dayOfWeek
			if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY && freeDay(curr) == null) count++
			curr = curr.plus(1, DateTimeUnit.DAY)
		}
		return count
	}

	fun schoolYearProgress(today: LocalDate, from: LocalDate, to: LocalDate): Float {
		val total = schoolDaysBetween(from, to.plus(1, DateTimeUnit.DAY))
		if (total <= 0) return 0f
		val passed = when {
			today <= from -> 0
			today > to -> total
			else -> schoolDaysBetween(from, today)
		}
		return (passed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
	}

	companion object {
		val EMPTY = FreeCalendar(emptyMap(), emptyList())

		fun build(webUntis: List<HolidayEntity>, range: ClosedRange<LocalDate>): FreeCalendar {
			val dayMap = mutableMapOf<LocalDate, FreeDay>()
			val rangeStart = range.start.toJavaLocalDate()
			val rangeEnd = range.endInclusive.toJavaLocalDate()
			val rawByDate = mutableMapOf<java.time.LocalDate, MutableList<HolidayEntity>>()
			webUntis.forEach { h ->
				val start = h.startDate?.toJavaLocalDate() ?: return@forEach
				val end = h.endDate?.toJavaLocalDate() ?: return@forEach
				var d = if (start < rangeStart) rangeStart else start
				val last = if (end > rangeEnd) rangeEnd else end
				while (d <= last) {
					rawByDate.getOrPut(d) { mutableListOf() }.add(h)
					d = d.plusDays(1)
				}
			}

			fun isFeiertag(d: java.time.LocalDate): Boolean =
				rawByDate[d].orEmpty().any { entry ->
					val name = HolidayNames.cleanNamed(entry.longName.ifBlank { entry.name })
					!HolidayNames.isUnnamed(name) && HolidayNames.kindFor(name) == FreeKind.FEIERTAG
				}

			fun isWeekendOrFree(d: java.time.LocalDate): Boolean =
				d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY || rawByDate.containsKey(d)

			var curr = range.start
			while (curr <= range.endInclusive) {
				val java = curr.toJavaLocalDate()
				val matches = rawByDate[java].orEmpty()
				if (matches.isNotEmpty()) {
					val named = matches.map { HolidayNames.cleanNamed(it.longName.ifBlank { it.name }) }
					val chosen = named.firstOrNull { !HolidayNames.isUnnamed(it) && HolidayNames.kindFor(it) == FreeKind.FERIEN }
						?: named.firstOrNull { !HolidayNames.isUnnamed(it) && HolidayNames.kindFor(it) == FreeKind.FEIERTAG }
						?: named.firstOrNull { !HolidayNames.isUnnamed(it) && HolidayNames.kindFor(it) == FreeKind.BRUECKENTAG }
						?: named.firstOrNull { !HolidayNames.isUnnamed(it) }
					val (name, kind) = if (chosen != null) chosen to HolidayNames.kindFor(chosen)
						else HolidayNames.deriveUnnamed(curr, ::isFeiertag, ::isWeekendOrFree)
					dayMap[curr] = FreeDay(curr, kind, name)
				} else if (java.dayOfWeek == DayOfWeek.SATURDAY || java.dayOfWeek == DayOfWeek.SUNDAY) {
					dayMap[curr] = FreeDay(curr, FreeKind.WOCHENENDE, "Wochenende")
				}
				curr = curr.plus(1, DateTimeUnit.DAY)
			}

			val runs = mutableListOf<List<FreeDay>>()
			var current = mutableListOf<FreeDay>()
			var d = range.start
			while (d <= range.endInclusive) {
				val day = dayMap[d]
				if (day != null) current.add(day)
				else if (current.isNotEmpty()) {
					runs.add(current)
					current = mutableListOf()
				}
				d = d.plus(1, DateTimeUnit.DAY)
			}
			if (current.isNotEmpty()) runs.add(current)

			val stretches = runs.filter { run -> run.any { it.kind != FreeKind.WOCHENENDE } }
				.map { run ->
					val kind = when {
						run.any { it.kind == FreeKind.FERIEN } -> FreeKind.FERIEN
						run.any { it.kind == FreeKind.FEIERTAG } -> FreeKind.FEIERTAG
						run.any { it.kind == FreeKind.BRUECKENTAG } -> FreeKind.BRUECKENTAG
						else -> FreeKind.SCHULFREI
					}
					val title = if (kind == FreeKind.FERIEN) {
						run.filter { it.kind == FreeKind.FERIEN }
							.groupingBy { it.name }.eachCount().maxByOrNull { it.value }?.key
							?: run.first { it.kind != FreeKind.WOCHENENDE }.name
					} else {
						run.filter { it.kind != FreeKind.WOCHENENDE }.map { it.name }.distinct().take(2).joinToString(" + ")
					}
					FreeStretch(run.first().date, run.last().date, title, kind, run)
				}
				.sortedBy { it.start }

			return FreeCalendar(dayMap, stretches)
		}
	}
}
