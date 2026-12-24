package com.deelabs.untisplus.api.client

import com.deelabs.untisplus.api.exception.UntisApiException
import com.deelabs.untisplus.api.model.request.CreateImmediateAbsenceParams
import com.deelabs.untisplus.api.model.request.JsonClassRegEvent
import com.deelabs.untisplus.api.model.request.JsonHomeWork
import com.deelabs.untisplus.api.model.request.JsonTypedElement
import com.deelabs.untisplus.api.model.request.SubmitClassRegEventsParams
import com.deelabs.untisplus.api.model.request.SubmitHomeWorkParams
import com.deelabs.untisplus.api.model.request.DeleteAbsenceParams
import com.deelabs.untisplus.api.model.request.PeriodDataParams
import com.deelabs.untisplus.api.model.request.RequestData
import com.deelabs.untisplus.api.model.request.SubmitAbsencesCheckedParams
import com.deelabs.untisplus.api.model.request.SubmitLessonTopicParams
import com.deelabs.untisplus.api.model.request.TimetableParams
import com.deelabs.untisplus.api.model.response.BaseResponse
import com.deelabs.untisplus.api.model.response.CreateImmediateAbsenceResponse
import com.deelabs.untisplus.api.model.response.DeleteAbsenceResponse
import com.deelabs.untisplus.api.model.response.PeriodDataResponse
import com.deelabs.untisplus.api.model.response.PeriodDataResult
import com.deelabs.untisplus.api.model.response.SubmitLessonTopicResponse
import com.deelabs.untisplus.api.model.response.TimetableResponse
import com.deelabs.untisplus.api.model.response.TimetableResult
import com.deelabs.untisplus.api.model.untis.Auth
import com.deelabs.untisplus.api.model.untis.absence.StudentAbsence
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.serializer.Time
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineFactory
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json

open class TimetableApi(
	engineFactory: HttpClientEngineFactory<*>,
	config: ((HttpClientConfig<*>) -> Unit)? = null,
	jsonBlock: Json = DEFAULT_JSON
) : ApiClient(
	httpClientEngineFactory = engineFactory,
	httpClientConfig = config,
	jsonBlock = jsonBlock
) {
	open suspend fun getTimetable(
		apiUrl: String,
		id: Long,
		type: ElementType,
		startDate: LocalDate,
		endDate: LocalDate,
		masterDataTimestamp: Long,
		timetableTimestamp: Long = 0,
		timetableTimestamps: List<Long> = emptyList(),
		user: String?,
		key: String?
	): TimetableResult {
		val body = RequestData(
			method = METHOD_GET_TIMETABLE,
			params = listOf(
				TimetableParams(
					id = id,
					type = type.name,
					startDate = startDate,
					endDate = endDate,
					masterDataTimestamp = masterDataTimestamp,
					timetableTimestamp = timetableTimestamp,
					timetableTimestamps = timetableTimestamps,
					auth = Auth(user, key)
				)
			)
		)

		val response: TimetableResponse = request(apiUrl, body).body()

		return response.result ?: throw UntisApiException(response.error)
	}

	open suspend fun getPeriodData(
		apiUrl: String,
		periodIds: Set<Long>,
		user: String?,
		key: String?
	): PeriodDataResult {
		val body = RequestData(
			method = METHOD_GET_PERIOD_DATA,
			params = listOf(
				PeriodDataParams(
					ttIds = periodIds,
					auth = Auth(user, key)
				)
			)
		)

		val response: PeriodDataResponse = request(apiUrl, body).body()

		return response.result ?: throw UntisApiException(response.error)
	}

	/**
	 * This method is marked as "legacy" by Untis and might stop working in the future.
	 * Further investigation regarding a replacement method is needed.
	 */
	@Deprecated(message = "This is a \"legacy\" method and might stop working in the future")
	open suspend fun postLessonTopic(
		apiUrl: String,
		periodId: Long,
		lessonTopic: String,
		user: String?,
		key: String?
	): Boolean {
		val body = RequestData(
			method = METHOD_SUBMIT_LESSON_TOPIC,
			params = listOf(
				SubmitLessonTopicParams(
					ttId = periodId,
					lessonTopic = lessonTopic,
					auth = Auth(user, key)
				)
			)
		)

		val response: SubmitLessonTopicResponse = request(apiUrl, body).body()

		return response.result?.success ?: throw UntisApiException(response.error)
	}

	/** Official `submitHomeWork` JSON-RPC (Untis Mobile 6.9.0). */
	open suspend fun postHomework(
		apiUrl: String,
		periodId: Long,
		lessonId: Long,
		text: String,
		remark: String,
		startDate: String?,
		endDate: String?,
		user: String?,
		key: String?,
	) {
		val body = RequestData(
			method = "submitHomeWork",
			params = listOf(
				SubmitHomeWorkParams(
					ttId = periodId,
					homeWork = JsonHomeWork(
						lessonId = lessonId,
						text = text,
						remark = remark,
						startDate = startDate,
						endDate = endDate,
					),
					auth = Auth(user, key)
				)
			)
		)
		val response: BaseResponse = request(apiUrl, body).body()
		response.error?.let { throw UntisApiException(it) }
	}

	/** Official `submitClassRegEvents` JSON-RPC (Untis Mobile 6.9.0). */
	open suspend fun postClassRegEvent(
		apiUrl: String,
		periodId: Long,
		reasonId: Long,
		text: String,
		elementId: Long?,
		elementType: Long?,
		date: String,
		startTime: String,
		user: String?,
		key: String?,
	) {
		val body = RequestData(
			method = "submitClassRegEvents",
			params = listOf(
				SubmitClassRegEventsParams(
					ttId = periodId,
					event = JsonClassRegEvent(
						reasonId = reasonId,
						element = if (elementId != null && elementType != null) JsonTypedElement(elementId, elementType) else null,
						date = date,
						startTime = startTime,
						text = text,
					),
					auth = Auth(user, key)
				)
			)
		)
		val response: BaseResponse = request(apiUrl, body).body()
		response.error?.let { throw UntisApiException(it) }
	}

	open suspend fun postAbsence(
		apiUrl: String,
		periodId: Long,
		studentId: Long,
		startTime: Time,
		endTime: Time,
		user: String?,
		key: String?
	): List<StudentAbsence> {
		val body = RequestData(
			method = METHOD_CREATE_IMMEDIATE_ABSENCE,
			params = listOf(
				CreateImmediateAbsenceParams(
					periodId = periodId,
					studentId = studentId,
					startTime = startTime,
					endTime = endTime,
					auth = Auth(user, key)
				)
			)
		)

		val response: CreateImmediateAbsenceResponse = request(apiUrl, body).body()

		return response.result?.absences ?: throw UntisApiException(response.error)
	}

	open suspend fun deleteAbsence(
		apiUrl: String,
		absenceId: Long,
		user: String?,
		key: String?
	): Boolean {
		val body = RequestData(
			method = METHOD_DELETE_ABSENCE,
			params = listOf(
				DeleteAbsenceParams(
					absenceId = absenceId,
					auth = Auth(user, key)
				)
			)
		)

		val response: DeleteAbsenceResponse = request(apiUrl, body).body()

		return response.result?.success ?: throw UntisApiException(response.error)
	}

	open suspend fun postAbsencesChecked(
		apiUrl: String,
		periodIds: Set<Long>,
		user: String?,
		key: String?
	) {
		val body = RequestData(
			method = METHOD_SUBMIT_ABSENCES_CHECKED,
			params = listOf(
				SubmitAbsencesCheckedParams(
					periodIds = periodIds,
					auth = Auth(user, key)
				)
			)
		)

		// Nothing is returned in the response
		val response: BaseResponse = request(apiUrl, body).body()

		response.error?.let { throw UntisApiException(it) }
	}
}
