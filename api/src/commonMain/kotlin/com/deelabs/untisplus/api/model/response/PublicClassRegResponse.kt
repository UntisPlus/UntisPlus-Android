package com.deelabs.untisplus.api.model.response

import com.deelabs.untisplus.api.model.untis.publicapi.PublicClassRegEvent
import kotlinx.serialization.Serializable

@Serializable
data class PublicClassRegEventsResponse(
	val result: List<PublicClassRegEvent>? = null
) : BaseResponse()
