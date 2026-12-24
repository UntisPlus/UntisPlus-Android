package com.deelabs.untisplus.api.client

import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

@Serializable
data class CalendarPeriodStudentDto(
	val id: Long = 0,
	val displayName: String? = null,
)

@Serializable
data class CalendarPeriodHomeworkDto(
	val id: Long = 0,
	val text: String? = null,
	val remark: String? = null,
	val dueDateTime: String? = null,
	val dateTime: String? = null,
	val completed: Boolean = false,
)

@Serializable
data class CalendarPlatformIntegrationDto(
	val id: Long = 0,
	val name: String? = null,
	val url: String? = null,
	val appId: String? = null,
	val type: String? = null,
)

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
	/** Official `CalendarPeriodPermission` keys (e.g. WRITE_HOMEWORK, READ_CLASSREGEVENT, WRITE_NOTES_ALL). */
	val permissions: List<String> = emptyList(),
	val students: List<CalendarPeriodStudentDto> = emptyList(),
	val homeworks: List<CalendarPeriodHomeworkDto> = emptyList(),
	val notesAll: String? = null,
	val notesStaff: String? = null,
	val lessonInfo: String? = null,
	val integrationsSection: List<CalendarPlatformIntegrationDto> = emptyList(),
)

@Serializable
data class CalendarEntryDetailResponse(
	val periods: List<CalendarEntryDetailPeriod> = emptyList(),
)

@Serializable
data class CalendarHomeworkFormDto(
	val homeworkDueDate: String? = null,
)

@Serializable
data class CalendarTeachingContentDto(
	val text: String? = null,
)

@Serializable
data class CalendarTeachingContentsResponse(
	val teachingContents: List<CalendarTeachingContentDto> = emptyList(),
)

@Serializable
data class CalendarPeriodUpdateTeachingContent(
	val value: String,
)

@Serializable
data class CalendarPeriodUpdateValue(
	val value: String,
)

@Serializable
data class CalendarPeriodUpdateVideoCall(
	val value: CalendarPeriodVideoCall,
)

@Serializable
data class CalendarPeriodVideoCall(
	val isActive: Boolean = true,
	val videoCallUrl: String? = null,
)

/** Official `CalendarPeriodUpdate` (Gson field names from Untis Mobile 6.9.0). */
@Serializable
data class CalendarPeriodUpdate(
	val teachingContent: CalendarPeriodUpdateTeachingContent? = null,
	@SerialName("isCancelled") val isCancelled: CalendarPeriodUpdateValue? = null,
	@SerialName("videoCall") val videoCall: CalendarPeriodUpdateVideoCall? = null,
	val notesAll: CalendarPeriodUpdateTeachingContent? = null,
	val notesStaff: CalendarPeriodUpdateTeachingContent? = null,
)

/**
 * Official lesson-content endpoints used by Untis Mobile's teaching content page.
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

	open suspend fun getCalendarEntry(
		restApiUrl: String,
		bearerToken: String,
		entryId: Long,
	): CalendarEntryDetailPeriod {
		return get(
			path = "$restApiUrl/view/v2/calendar-entry/$entryId/detail",
			headers = mapOf("Authorization" to "Bearer $bearerToken")
		).body()
	}

	/** Official `GET view/v4/calendar-entry/new/homework/form?periodId=...` default due date. */
	open suspend fun getNewHomeworkForm(
		restApiUrl: String,
		bearerToken: String,
		periodId: Long,
	): CalendarHomeworkFormDto {
		return get(
			path = "$restApiUrl/view/v4/calendar-entry/new/homework/form?periodId=$periodId",
			headers = mapOf("Authorization" to "Bearer $bearerToken")
		).body()
	}

	open suspend fun getRecentTeachingContents(
		restApiUrl: String,
		bearerToken: String,
		entryId: Long,
		cnt: Int = 10,
	): CalendarTeachingContentsResponse {
		return get(
			path = "$restApiUrl/view/v1/calendar-entry/$entryId/recent-teaching-contents?cnt=$cnt",
			headers = mapOf("Authorization" to "Bearer $bearerToken")
		).body()
	}

	open suspend fun saveTeachingContent(
		restApiUrl: String,
		bearerToken: String,
		entryId: Long,
		value: String,
	) = updateCalendarEntry(
		restApiUrl, bearerToken, entryId,
		CalendarPeriodUpdate(teachingContent = CalendarPeriodUpdateTeachingContent(value)),
	)

	open suspend fun updateCalendarEntry(
		restApiUrl: String,
		bearerToken: String,
		entryId: Long,
		update: CalendarPeriodUpdate,
	) {
		post(
			path = "$restApiUrl/view/v1/calendar-entry/$entryId",
			headers = mapOf("Authorization" to "Bearer $bearerToken"),
			body = update,
		)
	}
}
