package com.deelabs.untisplus.api.model.request

import kotlinx.serialization.Serializable

/** Requests a password reset email for [userName] (official: `requestPasswordReset`). */
@Serializable
data class RequestPasswordResetParams(
	val userName: String,
	val email: String,
) : BaseParams()
