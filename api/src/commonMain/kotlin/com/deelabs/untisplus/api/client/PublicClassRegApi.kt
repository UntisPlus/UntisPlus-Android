package com.deelabs.untisplus.api.client

import com.deelabs.untisplus.api.exception.UntisApiException
import com.deelabs.untisplus.api.model.request.PublicClassRegEventsParams
import com.deelabs.untisplus.api.model.request.RequestData
import com.deelabs.untisplus.api.model.response.PublicClassRegEventsResponse
import com.deelabs.untisplus.api.model.untis.publicapi.PublicClassRegEvent
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineFactory
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json

/**
 * Public JSON-RPC (`/WebUntis/jsonrpc.do`) class-register endpoints.
 * These are separate from the internal `jsonrpc_intern.do` API used by the rest of the app.
 */
open class PublicClassRegApi(
	engineFactory: HttpClientEngineFactory<*>,
	config: ((HttpClientConfig<*>) -> Unit)? = null,
	jsonBlock: Json = DEFAULT_JSON
) : ApiClient(
	httpClientEngineFactory = engineFactory,
	httpClientConfig = config,
	jsonBlock = jsonBlock
) {
	open suspend fun getClassregEvents(
		apiUrl: String,
		startDate: LocalDate,
		endDate: LocalDate,
	): List<PublicClassRegEvent> {
		val body = RequestData(
			method = METHOD_GET_CLASSREG_EVENTS,
			params = listOf(
				PublicClassRegEventsParams(startDate = startDate, endDate = endDate)
			)
		)
		val response: PublicClassRegEventsResponse = request(apiUrl, body).body()
		return response.result ?: throw UntisApiException(response.error)
	}

	companion object {
		const val METHOD_GET_CLASSREG_EVENTS = "getClassregEvents"
	}
}
