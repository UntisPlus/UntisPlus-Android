package com.deelabs.untisplus.api.model.response

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class GetClassregDataResponse(
	val result: GetClassregDataResult? = null,
) : BaseResponse()

/** Official JSON-RPC `getClassregData2017` result (Untis Mobile `GetClassregDataResponse`). */
@Serializable
data class GetClassregDataResult(
	val absences: List<ClassRegDataAbsence> = emptyList(),
	val classRegEvents: List<ClassRegDataEvent> = emptyList(),
	val referencedStudents: List<ClassRegDataStudent> = emptyList(),
)

/** Official `UMStudentAbsence`. */
@Serializable
data class ClassRegDataAbsence(
	val id: Long = 0,
	val studentId: Long = 0,
	val klasseId: Long = 0,
	val absenceReason: String? = null,
	val absenceReasonId: Long = 0,
	val startDateTime: String? = null,
	val endDateTime: String? = null,
	val text: String? = null,
	val excused: Boolean = false,
	val excuse: ClassRegDataExcuse? = null,
	val owner: Boolean = false,
	val studentOfAge: Boolean = false,
)

/** Official `UMExcuse`. */
@Serializable
data class ClassRegDataExcuse(
	val id: Long = 0,
	val excuseStatusId: Long = 0,
	val date: String? = null,
	val text: String? = null,
	val number: Long = 0,
)

/** Official `UMClassRegEvent`. `elementType` may be an enum name or a WebUntis type id. */
@Serializable
data class ClassRegDataEvent(
	val id: Long = 0,
	val dateTime: String? = null,
	val delete: Boolean = false,
	val elementId: Long = 0,
	val elementType: JsonElement? = null,
	val eventReasonId: Long = 0,
	val text: String? = null,
	val write: Boolean = false,
)

/** Official `UMStudent` (extends `UMPerson`). */
@Serializable
data class ClassRegDataStudent(
	val id: Long = 0,
	val firstName: String? = null,
	val lastName: String? = null,
	val klasseId: Long = 0,
	val studentOfAge: Boolean = false,
)
