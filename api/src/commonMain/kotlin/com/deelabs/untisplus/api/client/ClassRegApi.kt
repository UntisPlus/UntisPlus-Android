package com.deelabs.untisplus.api.client

import com.deelabs.untisplus.api.exception.UntisApiException
import com.deelabs.untisplus.api.model.request.ExamsParams
import com.deelabs.untisplus.api.model.request.GetClassregDataParams
import com.deelabs.untisplus.api.model.request.HomeworkParams
import com.deelabs.untisplus.api.model.request.RequestData
import com.deelabs.untisplus.api.model.response.ExamsResponse
import com.deelabs.untisplus.api.model.response.GetClassregDataResponse
import com.deelabs.untisplus.api.model.response.GetClassregDataResult
import com.deelabs.untisplus.api.model.response.ExamsResult
import com.deelabs.untisplus.api.model.response.HomeworkResponse
import com.deelabs.untisplus.api.model.response.HomeworkResult
import com.deelabs.untisplus.api.model.untis.Auth
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineFactory
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json

open class ClassRegApi(
	engineFactory: HttpClientEngineFactory<*>,
	config: ((HttpClientConfig<*>) -> Unit)? = null,
	jsonBlock: Json = DEFAULT_JSON
) : ApiClient(
	httpClientEngineFactory = engineFactory,
	httpClientConfig = config,
	jsonBlock = jsonBlock
) {
	open suspend fun getExams(
		apiUrl: String,
		id: Long,
		type: ElementType,
		startDate: LocalDate,
		endDate: LocalDate,
		user: String?,
		key: String?
	): ExamsResult {
		val body = RequestData(
			method = METHOD_GET_EXAMS,
			params = listOf(
				ExamsParams(
					id = id,
					type = type,
					startDate = startDate,
					endDate = endDate,
					auth = Auth(user, key)
				)
			)
		)

		val response: ExamsResponse = request(apiUrl, body).body()

		return response.result ?: throw UntisApiException(response.error)
	}

	open suspend fun getHomework(
		apiUrl: String,
		id: Long,
		type: ElementType,
		startDate: LocalDate,
		endDate: LocalDate,
		user: String?,
		key: String?
	): HomeworkResult {
		val body = RequestData(
			method = METHOD_GET_HOMEWORK,
			params = listOf(
				HomeworkParams(
					id = id,
					type = type,
					startDate = startDate,
					endDate = endDate,
					auth = Auth(user, key)
				)
			)
		)

		val response: HomeworkResponse = request(apiUrl, body).body()

		return response.result ?: throw UntisApiException(response.error)
	}

	/** Official `getClassregData2017` (Untis Mobile classbook/events + absences by class and date range). */
	open suspend fun getClassregData(
		apiUrl: String,
		klasseId: Long,
		startDate: LocalDate,
		endDate: LocalDate,
		user: String?,
		key: String?
	): GetClassregDataResult {
		val body = RequestData(
			method = METHOD_GET_CLASSREG_DATA,
			params = listOf(
				GetClassregDataParams(
					klasseId = klasseId,
					startDate = startDate.toString(),
					endDate = endDate.toString(),
					auth = Auth(user, key)
				)
			)
		)
		val response: GetClassregDataResponse = request(apiUrl, body).body()
		return response.result ?: throw UntisApiException(response.error)
	}
}
