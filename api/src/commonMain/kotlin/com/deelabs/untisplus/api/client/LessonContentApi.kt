package com.deelabs.untisplus.api.client

import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineFactory
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** Official `GET view/v2/calendar-entry/detail` period (Untis Mobile `CalendarPeriod`). */
@Serializable
data class CalendarEntryDetailPeriod(
	val id: Long = 0,
	val start: String? = null,
	val end: String? = null,
	val teachingContent: String? = null,
	val subject: JsonElement? = null,
	val klassen: JsonElement? = null,
	val teachers: JsonElement? = null,
	val permissions: JsonElement? = null,
)

@Serializable
data class CalendarEntryDetailResponse(
	val periods: List<CalendarEntryDetailPeriod> = emptyList(),
)

/**
 * Official lesson-content endpoint used by Untis Mobile's teaching content page.
 * Returns teaching contents for a whole element and date range in one request.
 */
open class LessonContentApi(
	engineFactory: HttpClientEngineFactory<*>,
	config: ((HttpClientConfig<*>) -> Unit)? = null,
	jsonBlock: Json = Json(DEFAULT_JSON) { explicitNulls = false }
) : ApiClient(
	httpClientEngineFactory = engineFactory,
	httpClientConfig = config,
	jsonBlock = jsonBlock
) {
	open suspend fun getCalendarEntryDetail(
		restApiUrl: String,
		bearerToken: String,
		elementType: Int,
		elementId: Long,
		startDateTime: String,
		endDateTime: String,
	): CalendarEntryDetailResponse {
		return get(
			path = "$restApiUrl/view/v2/calendar-entry/detail?elementType=$elementType&elementId=$elementId" +
				"&startDateTime=$startDateTime&endDateTime=$endDateTime",
			headers = mapOf("Authorization" to "Bearer $bearerToken")
		).body()
	}
}
