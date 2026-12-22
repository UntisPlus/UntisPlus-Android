package com.deelabs.untisplus.api.client

import com.deelabs.untisplus.api.model.response.TimetableFilterResponse
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineFactory
import kotlinx.serialization.json.Json

/** Official REST timetable filter endpoint (provides responsible class teachers). */
open class TimetableFilterApi(
	engineFactory: HttpClientEngineFactory<*>,
	config: ((io.ktor.client.HttpClientConfig<*>) -> Unit)? = null,
	jsonBlock: Json = Json(DEFAULT_JSON) { explicitNulls = false }
) : ApiClient(
	httpClientEngineFactory = engineFactory,
	httpClientConfig = config,
	jsonBlock = jsonBlock
) {
	open suspend fun getTimetableFilter(
		restApiUrl: String,
		bearerToken: String,
		resourceType: String = "CLASS",
	): TimetableFilterResponse {
		return get(
			path = "$restApiUrl/view/v1/timetable/filter?resourceType=$resourceType",
			headers = mapOf("Authorization" to "Bearer $bearerToken")
		).body()
	}
}
