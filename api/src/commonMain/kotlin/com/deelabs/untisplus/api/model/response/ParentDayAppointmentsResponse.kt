package com.deelabs.untisplus.api.model.response

import com.deelabs.untisplus.api.model.untis.Person
import com.deelabs.untisplus.api.model.untis.parentsday.ParentDay
import com.deelabs.untisplus.api.model.untis.parentsday.ParentDayAppointment
import kotlinx.serialization.Serializable

@Serializable
data class ParentDayAppointmentsResponse(
	val result: ParentDayAppointmentsResult? = null
) : BaseResponse()

@Serializable
data class ParentDayAppointmentsResult(
	/**
	 * Appointments keyed by parents' day id. JSON object keys are strings, so the
	 * map is decoded as such and grouped by [ParentDay] in the UI layer.
	 */
	val appointments: Map<String, List<ParentDayAppointment>> = emptyMap(),
	val referencedPDays: List<ParentDay> = emptyList(),
	val referencedStudents: List<Person> = emptyList(),
)
