package com.deelabs.untisplus.api.model.request

import com.deelabs.untisplus.api.model.untis.Auth
import kotlinx.serialization.Serializable

/** Official JSON-RPC `getClassregData2017` params (Untis Mobile `GetClassregDataRequest`). */
@Serializable
data class GetClassregDataParams(
	val klasseId: Long,
	val startDate: String,
	val endDate: String,
	val auth: Auth,
) : BaseParams()
