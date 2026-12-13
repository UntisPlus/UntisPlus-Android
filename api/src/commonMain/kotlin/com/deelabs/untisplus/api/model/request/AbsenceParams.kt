package com.deelabs.untisplus.api.model.request

import com.deelabs.untisplus.api.model.untis.Auth
import com.deelabs.untisplus.api.serializer.DateTime
import com.deelabs.untisplus.api.serializer.Time
import kotlinx.serialization.Serializable

@Serializable
data class CreateImmediateAbsenceParams(
	val periodId: Long,
	val studentId: Long,
	val startTime: Time,
	val endTime: Time,
	val auth: Auth
) : BaseParams()

@Serializable
data class DeleteAbsenceParams(
	val absenceId: Long,
	val auth: Auth
) : BaseParams()

@Serializable
data class SubmitAbsencesCheckedParams(
	val periodIds: Set<Long>,
	val auth: Auth
) : BaseParams()

/** Creates (absenceId = 0) or updates an own absence of the logged-in student. */
@Serializable
data class SubmitOwnAbsenceParams(
	val absenceId: Long,
	val studentId: Long,
	val startDateTime: DateTime,
	val endDateTime: DateTime,
	val text: String,
	val absenceReasonId: Long = 0,
	val auth: Auth
) : BaseParams()

/** Sets the excuse status of an existing absence. */
@Serializable
data class SubmitExcuseParams(
	val absenceId: Long,
	val excuseStatusId: Long,
	val date: String? = null,
	val text: String,
	val auth: Auth
) : BaseParams()
