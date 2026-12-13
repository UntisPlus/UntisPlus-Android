package com.deelabs.untisplus.api.model.response

import kotlinx.serialization.Serializable

@Serializable
data class RequestPasswordResetResponse(
	val result: RequestPasswordResetResult? = null
) : BaseResponse()

@Serializable
data class RequestPasswordResetResult(
	val success: Boolean = false
)
