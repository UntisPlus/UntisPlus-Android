package com.deelabs.untisplus.api.client

import com.deelabs.untisplus.api.exception.UntisApiException
import com.deelabs.untisplus.api.model.request.BaseParams
import com.deelabs.untisplus.api.model.request.RequestData
import com.deelabs.untisplus.api.model.response.ParentDayAppointmentsResponse
import com.deelabs.untisplus.api.model.response.ParentDayAppointmentsResult
import com.deelabs.untisplus.api.model.untis.Auth
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineFactory
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Request params of the official parents' day appointment call. */
@Serializable
private data class ParentDayAppointmentsParams(
	val auth: Auth
) : BaseParams()

open class ParentDayApi(
	engineFactory: HttpClientEngineFactory<*>,
	config: ((HttpClientConfig<*>) -> Unit)? = null,
	jsonBlock: Json = DEFAULT_JSON
) : ApiClient(
	httpClientEngineFactory = engineFactory,
	httpClientConfig = config,
	jsonBlock = jsonBlock
) {
	/** Fetches all parents' day appointments of the logged-in user. */
	open suspend fun getParentDayAppointments(
		apiUrl: String,
		user: String?,
		key: String?
	): ParentDayAppointmentsResult {
		val body = RequestData(
			method = METHOD_GET_PDAY_APPOINTMENTS,
			params = listOf(ParentDayAppointmentsParams(auth = Auth(user, key)))
		)

		val response: ParentDayAppointmentsResponse = request(apiUrl, body).body()

		return response.result ?: throw UntisApiException(response.error)
	}
}
