package com.deelabs.untisplus.ui.pages.infocenter.fragments

import com.deelabs.untisplus.api.model.untis.absence.StudentAbsence
import kotlinx.datetime.toJavaLocalDateTime
import java.time.temporal.ChronoUnit

data class AbsenceReasonTotal(
	val reason: String,
	val minutes: Long,
)

fun calculateAbsenceTotals(absences: List<StudentAbsence>): List<AbsenceReasonTotal> =
	absences
		.groupingBy { it.absenceReason.trim() }
		.fold(0L) { total, absence -> total + absence.durationMinutes() }
		.map { (reason, minutes) -> AbsenceReasonTotal(reason, minutes) }
		.sortedWith(compareByDescending<AbsenceReasonTotal> { it.minutes }.thenBy { it.reason })

fun StudentAbsence.durationMinutes(): Long =
	ChronoUnit.MINUTES.between(
		startDateTime.toJavaLocalDateTime(),
		endDateTime.toJavaLocalDateTime()
	).coerceAtLeast(0)
