package com.deelabs.untisplus.api.model.request

import com.deelabs.untisplus.api.model.untis.Auth
import kotlinx.serialization.Serializable

/** Official `JsonHomeWork` (Untis Mobile `submitHomeWork` JSON-RPC). */
@Serializable
data class JsonHomeWork(
	val id: Long = 0L,
	val lessonId: Long = 0L,
	val text: String,
	val remark: String = "",
	val startDate: String? = null,
	val endDate: String? = null,
	val completed: Boolean = false,
)

@Serializable
data class SubmitHomeWorkParams(
	val ttId: Long,
	val homeWork: JsonHomeWork,
	val auth: Auth,
) : BaseParams()

/** Official `JsonTypedElement` / `JsonClassRegEvent` (Untis Mobile `submitClassRegEvents` JSON-RPC). */
@Serializable
data class JsonTypedElement(
	val id: Long,
	val type: Long,
)

@Serializable
data class JsonClassRegEvent(
	val id: Long = 0L,
	val reasonId: Long,
	val element: JsonTypedElement? = null,
	val date: String,
	val startTime: String,
	val text: String = "",
)

@Serializable
data class SubmitClassRegEventsParams(
	val ttId: Long,
	val event: JsonClassRegEvent,
	val auth: Auth,
) : BaseParams()
