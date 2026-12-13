package com.deelabs.untisplus.domain

import com.deelabs.untisplus.api.model.untis.absence.StudentAbsence
import com.deelabs.untisplus.data.repository.InfoCenterRepository
import com.deelabs.untisplus.data.repository.UserRepository
import com.deelabs.untisplus.data.repository.UserSettingsRepository
import com.deelabs.untisplus.data.settings.model.AbsencesTimeRange
import crocodile8.universal_cache.FromCache
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn

class GetAbsencesUseCase constructor(
	private val userRepository: UserRepository,
	private val infoCenterRepository: InfoCenterRepository,
	private val userSettingsRepository: UserSettingsRepository,
	private val getCurrentSchoolYear: GetCurrentSchoolYearUseCase
) {
	companion object {
		private const val ONE_HOUR: Long = 60 * 60 * 1000
	}

	/** Creates (`absenceId = 0`) or updates an own absence. */
	suspend fun submitOwnAbsence(
		absenceId: Long,
		studentId: Long,
		startDateTime: LocalDateTime,
		endDateTime: LocalDateTime,
		text: String,
		absenceReasonId: Long
	): Result<StudentAbsence> = runCatching {
		infoCenterRepository.submitOwnAbsence(
			absenceId = absenceId,
			studentId = studentId,
			startDateTime = startDateTime,
			endDateTime = endDateTime,
			text = text,
			absenceReasonId = absenceReasonId
		)
	}

	suspend fun submitExcuse(
		absenceId: Long,
		excuseStatusId: Long,
		text: String
	): Result<StudentAbsence> = runCatching {
		infoCenterRepository.submitExcuse(
			absenceId = absenceId,
			excuseStatusId = excuseStatusId,
			text = text
		)
	}

	@OptIn(ExperimentalCoroutinesApi::class)
	operator fun invoke(): Flow<Result<List<StudentAbsence>>> =
		userSettingsRepository.getSettings().flatMapLatest { settings ->
			val daysAgo: Long = when (settings.infocenterAbsencesTimeRange) {
				AbsencesTimeRange.SEVEN_DAYS -> 7
				AbsencesTimeRange.FOURTEEN_DAYS -> 14
				AbsencesTimeRange.THIRTY_DAYS -> 30
				AbsencesTimeRange.NINETY_DAYS -> 90
				else -> 0
			}

			val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
			val schoolYear = getCurrentSchoolYear(today)
			val timeRange = if (daysAgo > 0) {
				today.minus(daysAgo.toInt(), DateTimeUnit.DAY) to today
			} else {
				(schoolYear?.startDate ?: today) to (schoolYear?.endDate ?: today)
			}

			infoCenterRepository.absencesSource()
				.get(
					InfoCenterRepository.AbsencesParams(
						timeRange.first,
						timeRange.second,
						includeExcused = !settings.infocenterAbsencesOnlyUnexcused,
					),
					FromCache.CACHED_THEN_LOAD, maxAge = ONE_HOUR, additionalKey = userRepository.currentUser!!.id
				)
				.map {
					if (settings.infocenterAbsencesSortReverse)
						it.sortedBy { absence -> absence.startDateTime } // oldest first
					else
						it.sortedByDescending { absence -> absence.startDateTime } // newest first
				}
				.map(Result.Companion::success)
				.catch { emit(Result.failure(it)) }
		}
}
