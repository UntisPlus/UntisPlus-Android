package com.deelabs.untisplus.ui.pages.infocenter.fragments

import com.deelabs.untisplus.api.model.untis.absence.StudentAbsence
import org.junit.jupiter.api.Assertions.assertEquals
import kotlinx.datetime.LocalDateTime
import org.junit.jupiter.api.Test

class AbsenceTotalsTest {
	@Test
	fun `totals are grouped by reason and sorted by duration`() {
		val absences = listOf(
			absence(1, "Illness", "08:00", "10:30"),
			absence(2, "Illness", "11:00", "12:00"),
			absence(3, "Doctor", "09:00", "10:00"),
		)

		assertEquals(
			listOf(
				AbsenceReasonTotal("Illness", 210),
				AbsenceReasonTotal("Doctor", 60),
			),
			calculateAbsenceTotals(absences)
		)
	}

	@Test
	fun `reason whitespace is ignored and blank reasons remain grouped`() {
		val absences = listOf(
			absence(1, " Illness ", "08:00", "09:00"),
			absence(2, "Illness", "09:00", "10:00"),
			absence(3, " ", "10:00", "10:30"),
			absence(4, "", "10:30", "11:00"),
		)

		assertEquals(
			listOf(
				AbsenceReasonTotal("Illness", 120),
				AbsenceReasonTotal("", 60),
			),
			calculateAbsenceTotals(absences)
		)
	}

	@Test
	fun `negative and empty ranges do not reduce a total`() {
		val absences = listOf(
			absence(1, "Illness", "08:00", "10:00"),
			absence(2, "Illness", "12:00", "11:00"),
			absence(3, "Illness", "13:00", "13:00"),
		)

		assertEquals(listOf(AbsenceReasonTotal("Illness", 120)), calculateAbsenceTotals(absences))
	}

	@Test
	fun `empty input has no totals`() {
		assertEquals(emptyList<AbsenceReasonTotal>(), calculateAbsenceTotals(emptyList()))
	}

	private fun absence(
		id: Long,
		reason: String,
		startTime: String,
		endTime: String,
	): StudentAbsence = StudentAbsence(
		id = id,
		studentId = 1,
		klasseId = 1,
		startDateTime = LocalDateTime.parse("2026-01-05T$startTime"),
		endDateTime = LocalDateTime.parse("2026-01-05T$endTime"),
		owner = true,
		excused = false,
		excuse = null,
		absenceReasonId = 1,
		absenceReason = reason,
		text = "",
	)
}
