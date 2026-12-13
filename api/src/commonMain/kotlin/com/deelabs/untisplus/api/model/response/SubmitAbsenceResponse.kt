package com.deelabs.untisplus.api.model.response

import com.deelabs.untisplus.api.model.untis.absence.StudentAbsence
import kotlinx.serialization.Serializable

@Serializable
data class SubmitOwnAbsenceResponse(
	val result: SubmitOwnAbsenceResult? = null
) : BaseResponse()

@Serializable
data class SubmitOwnAbsenceResult(
	val absence: StudentAbsence? = null
)

@Serializable
data class SubmitExcuseResponse(
	val result: SubmitExcuseResult? = null
) : BaseResponse()

@Serializable
data class SubmitExcuseResult(
	val absence: StudentAbsence? = null
)
