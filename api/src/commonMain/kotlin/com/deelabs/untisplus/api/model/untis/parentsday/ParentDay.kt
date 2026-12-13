package com.deelabs.untisplus.api.model.untis.parentsday

import com.deelabs.untisplus.api.serializer.DateTime
import kotlinx.serialization.Serializable

/** A parents' day (official: `UMPDay`). */
@Serializable
data class ParentDay(
	val id: Long,
	val name: String = "",
	val startDateTime: DateTime,
	val endDateTime: DateTime,
)

/** A single appointment slot of a parents' day (official: `UMPDayAppointment`). */
@Serializable
data class ParentDayAppointment(
	val id: Long,
	val teacherId: Long = 0,
	val roomId: Long = 0,
	val startDateTime: DateTime,
	val endDateTime: DateTime,
	val cancelled: Boolean = false,
	val studentSubjects: List<ParentDayStudentSubjects> = emptyList(),
)

@Serializable
data class ParentDayStudentSubjects(
	val studentId: Long,
	val subjectIds: List<Long> = emptyList(),
)
