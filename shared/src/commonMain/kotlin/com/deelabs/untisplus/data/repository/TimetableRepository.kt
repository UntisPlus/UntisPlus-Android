package com.deelabs.untisplus.data.repository

import com.deelabs.untisplus.api.client.TimetableApi
import com.deelabs.untisplus.api.model.response.PeriodDataResult
import com.deelabs.untisplus.api.model.untis.absence.StudentAbsence
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.Period
import com.deelabs.untisplus.data.cache.DiskCache
import com.deelabs.untisplus.data.database.entities.User
import com.deelabs.untisplus.data.database.entities.UserDao
import com.deelabs.untisplus.data.database.entities.jsonRpcApiUrlString
import crocodile8.universal_cache.CachedSource
import crocodile8.universal_cache.time.TimeProvider
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.plus
import kotlinx.serialization.serializer
import okio.Path

interface TimetableRepository {
	/** Defaults to the active user. Pass a user explicitly for work that must not change the active profile. */
	fun timetableSource(user: User? = null): CachedSource<TimetableParams, List<Period>>
	fun periodDataSource(): CachedSource<Set<Period>, PeriodDataResult>

	suspend fun postLessonTopic(periodId: Long, lessonTopic: String): Result<Boolean>

	suspend fun postHomework(
		periodId: Long,
		lessonId: Long,
		text: String,
		remark: String,
		startDate: String?,
		endDate: String?,
	): Result<Unit>

	suspend fun postClassRegEvent(
		periodId: Long,
		reasonId: Long,
		text: String,
		elementId: Long?,
		elementTypeId: Long?,
		date: String,
		startTime: String,
	): Result<Unit>

	suspend fun postAbsence(
		periodId: Long, studentId: Long, startTime: LocalTime, endTime: LocalTime
	): Result<List<StudentAbsence>>

	suspend fun deleteAbsence(absenceId: Long): Result<Boolean>

	suspend fun postAbsencesChecked(periodIds: Set<Long>): Result<Unit>

	data class TimetableParams(
		val elementId: Long,
		val elementType: ElementType,
		val startDate: LocalDate,
		val endDate: LocalDate = startDate.plus(5, DateTimeUnit.DAY) /*TODO*/
	)
}

class UntisTimetableRepository constructor(
	private val currentUserProvider: CurrentUserProvider,
	private val api: TimetableApi,
	private val cacheDir: Path,
	private val timeProvider: TimeProvider,
	private val userDao: UserDao,
) : TimetableRepository {
	override fun timetableSource(user: User?): CachedSource<TimetableRepository.TimetableParams, List<Period>> {
		val user = user ?: currentUserProvider.currentUser!!
		return CachedSource(
			source = { params ->
				val timetableResponse = api.getTimetable(
					id = params.elementId,
					type = params.elementType,
					startDate = params.startDate,
					endDate = params.endDate,
					masterDataTimestamp = 0L, // refresh master data on timetable loads
					apiUrl = user.jsonRpcApiUrlString,
					user = user.user,
					key = user.key
				)
				userDao.upsertMasterData(user.id, timetableResponse.masterData)
				return@CachedSource timetableResponse.timetable.periods
			},
			cache = DiskCache(cacheDir.resolve("timetable").resolve(user.id.toString()), serializer()),
			timeProvider = timeProvider
		)
	}

	override fun periodDataSource(): CachedSource<Set<Period>, PeriodDataResult> {
		val user = currentUserProvider.currentUser!!
		return CachedSource(
			source = { params ->
				api.getPeriodData(
					periodIds = params.map { it.id }.toSet(),
					apiUrl = user.jsonRpcApiUrlString,
					user = user.user,
					key = user.key
				)
			},
			cache = DiskCache(cacheDir.resolve("periodData").resolve(user.id.toString()), serializer()),
			timeProvider = timeProvider
		)
	}

	override suspend fun postLessonTopic(periodId: Long, lessonTopic: String): Result<Boolean> {
		val user = currentUserProvider.currentUser!!
		return runCatching {
			api.postLessonTopic(
				periodId = periodId,
				lessonTopic = lessonTopic,
				apiUrl = user.jsonRpcApiUrlString,
				user = user.user,
				key = user.key
			)
		}
	}

	override suspend fun postHomework(
		periodId: Long,
		lessonId: Long,
		text: String,
		remark: String,
		startDate: String?,
		endDate: String?,
	): Result<Unit> {
		val user = currentUserProvider.currentUser!!
		return runCatching {
			api.postHomework(
				periodId = periodId,
				lessonId = lessonId,
				text = text,
				remark = remark,
				startDate = startDate,
				endDate = endDate,
				apiUrl = user.jsonRpcApiUrlString,
				user = user.user,
				key = user.key
			)
		}
	}

	override suspend fun postClassRegEvent(
		periodId: Long,
		reasonId: Long,
		text: String,
		elementId: Long?,
		elementTypeId: Long?,
		date: String,
		startTime: String,
	): Result<Unit> {
		val user = currentUserProvider.currentUser!!
		return runCatching {
			api.postClassRegEvent(
				periodId = periodId,
				reasonId = reasonId,
				text = text,
				elementId = elementId,
				elementType = elementTypeId,
				date = date,
				startTime = startTime,
				apiUrl = user.jsonRpcApiUrlString,
				user = user.user,
				key = user.key
			)
		}
	}

	override suspend fun postAbsence(periodId: Long, studentId: Long, startTime: LocalTime, endTime: LocalTime): Result<List<StudentAbsence>> {
		val user = currentUserProvider.currentUser!!
		return runCatching {
			api.postAbsence(
				periodId = periodId,
				studentId = studentId,
				startTime = startTime,
				endTime = endTime,
				apiUrl = user.jsonRpcApiUrlString,
				user = user.user,
				key = user.key
			)
		}
	}

	override suspend fun deleteAbsence(absenceId: Long): Result<Boolean> {
		val user = currentUserProvider.currentUser!!
		return runCatching {
			api.deleteAbsence(
				absenceId = absenceId, apiUrl = user.jsonRpcApiUrlString, user = user.user, key = user.key
			)
		}
	}

	override suspend fun postAbsencesChecked(periodIds: Set<Long>): Result<Unit> {
		val user = currentUserProvider.currentUser!!
		return runCatching {
			api.postAbsencesChecked(
				periodIds = periodIds, apiUrl = user.jsonRpcApiUrlString, user = user.user, key = user.key
			)
		}
	}
}
