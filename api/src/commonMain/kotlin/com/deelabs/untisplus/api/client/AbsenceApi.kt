package com.deelabs.untisplus.api.client

import com.deelabs.untisplus.api.exception.UntisApiException
import com.deelabs.untisplus.api.model.request.RequestData
import com.deelabs.untisplus.api.model.request.StudentAbsencesParams
import com.deelabs.untisplus.api.model.request.SubmitExcuseParams
import com.deelabs.untisplus.api.model.request.SubmitOwnAbsenceParams
import com.deelabs.untisplus.api.model.response.StudentAbsencesResponse
import com.deelabs.untisplus.api.model.response.StudentAbsencesResult
import com.deelabs.untisplus.api.model.response.SubmitExcuseResponse
import com.deelabs.untisplus.api.model.response.SubmitOwnAbsenceResponse
import com.deelabs.untisplus.api.model.untis.Auth
import com.deelabs.untisplus.api.model.untis.absence.StudentAbsence
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineFactory
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.Json

open class AbsenceApi(
	engineFactory: HttpClientEngineFactory<*>,
	config: ((HttpClientConfig<*>) -> Unit)? = null,
	jsonBlock: Json = DEFAULT_JSON
) : ApiClient(
	httpClientEngineFactory = engineFactory,
	httpClientConfig = config,
	jsonBlock = jsonBlock
) {
	open suspend fun getStudentAbsences(
		apiUrl: String,
		startDate: LocalDate,
		endDate: LocalDate,
		includeExcused: Boolean,
		includeUnExcused: Boolean,
		user: String?,
		key: String?
	): StudentAbsencesResult {
		val body = RequestData(
			method = METHOD_GET_ABSENCES,
			params = listOf(
				StudentAbsencesParams(
					startDate = startDate,
					endDate = endDate,
					includeExcused = includeExcused,
					includeUnExcused = includeUnExcused,
					auth = Auth(user, key)
				)
			)
		)

		val response: StudentAbsencesResponse = request(apiUrl, body).body()

		return response.result ?: throw UntisApiException(response.error)
	}

	/**
	 * Creates (`absenceId = 0`) or updates an own absence of the logged-in student.
	 * Official method: `submitOwnAbsence2017`.
	 */
	open suspend fun submitOwnAbsence(
		apiUrl: String,
		absenceId: Long,
		studentId: Long,
		startDateTime: LocalDateTime,
		endDateTime: LocalDateTime,
		text: String,
		absenceReasonId: Long,
		user: String?,
		key: String?
	): StudentAbsence {
		val body = RequestData(
			method = METHOD_SUBMIT_OWN_ABSENCE,
			params = listOf(
				SubmitOwnAbsenceParams(
					absenceId = absenceId,
					studentId = studentId,
					startDateTime = startDateTime,
					endDateTime = endDateTime,
					text = text,
					absenceReasonId = absenceReasonId,
					auth = Auth(user, key)
				)
			)
		)

		val response: SubmitOwnAbsenceResponse = request(apiUrl, body).body()

		return response.result?.absence ?: throw UntisApiException(response.error)
	}

	/**
	 * Updates the excuse status (and optional excuse text) of an existing absence.
	 * Official method: `submitExcuse2017`.
	 */
	open suspend fun submitExcuse(
		apiUrl: String,
		absenceId: Long,
		excuseStatusId: Long,
		text: String,
		user: String?,
		key: String?
	): StudentAbsence {
		val body = RequestData(
			method = METHOD_SUBMIT_EXCUSE,
			params = listOf(
				SubmitExcuseParams(
					absenceId = absenceId,
					excuseStatusId = excuseStatusId,
					text = text,
					auth = Auth(user, key)
				)
			)
		)

		val response: SubmitExcuseResponse = request(apiUrl, body).body()

		return response.result?.absence ?: throw UntisApiException(response.error)
	}
}
