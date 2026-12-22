package com.deelabs.untisplus.api.client

import com.deelabs.untisplus.api.model.untis.saa.SaaDataRequestDto
import com.deelabs.untisplus.api.model.untis.saa.SaaDataResponseDto
import com.deelabs.untisplus.api.model.untis.saa.SaaMetaDataDto
import com.deelabs.untisplus.api.model.untis.saa.SubmitSaaAbsenceRequestDto
import com.deelabs.untisplus.api.model.untis.saa.SubmitSaaAbsenceResponseDto
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.statement.HttpResponse
import kotlinx.serialization.json.Json

/** Official REST view API used by Untis Mobile "Absences" / Student Absence Administration (SAA). */
open class StudentAbsenceAdminApi(
	engineFactory: HttpClientEngineFactory<*>,
	config: ((HttpClientConfig<*>) -> Unit)? = null,
	jsonBlock: Json = Json(DEFAULT_JSON) { explicitNulls = false }
) : ApiClient(
	httpClientEngineFactory = engineFactory,
	httpClientConfig = config,
	jsonBlock = jsonBlock
) {
	open suspend fun getMeta(restApiUrl: String, bearerToken: String): SaaMetaDataDto {
		return get(
			path = "$restApiUrl/view/v1/classreg/absences/meta",
			headers = mapOf("Authorization" to "Bearer $bearerToken")
		).body()
	}

	open suspend fun getAbsences(restApiUrl: String, bearerToken: String, request: SaaDataRequestDto): SaaDataResponseDto {
		return post(
			path = "$restApiUrl/view/v4/classreg/absences",
			headers = mapOf("Authorization" to "Bearer $bearerToken"),
			body = request
		).body()
	}

	open suspend fun submitAbsence(
		restApiUrl: String,
		bearerToken: String,
		request: SubmitSaaAbsenceRequestDto,
	): SubmitSaaAbsenceResponseDto {
		return put(
			path = "$restApiUrl/view/v3/classreg/absences",
			headers = mapOf("Authorization" to "Bearer $bearerToken"),
			body = request
		).body()
	}

	open suspend fun deleteAbsence(restApiUrl: String, bearerToken: String, absenceId: Long): HttpResponse {
		return delete(
			path = "$restApiUrl/view/v1/classreg/absences/$absenceId",
			headers = mapOf("Authorization" to "Bearer $bearerToken")
		)
	}
}
