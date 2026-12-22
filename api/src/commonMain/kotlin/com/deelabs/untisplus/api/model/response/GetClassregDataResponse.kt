package com.deelabs.untisplus.api.model.response

import kotlinx.serialization.Serializable

@Serializable
data class GetClassregDataResponse(
	val result: GetClassregDataResult? = null,
) : BaseResponse()

/** Official JSON-RPC `getClassregData2017` result (Untis Mobile `GetClassregDataResponse`). */
@Serializable
data class GetClassregDataResult(
	val classRegEvents: List<ClassRegDataEvent> = emptyList(),
	val referencedStudents: List<ClassRegDataStudent> = emptyList(),
)

@Serializable
data class ClassRegDataEvent(
	val id: Long = 0,
	val date: String = "",
	val startTime: String? = null,
	val text: String? = null,
	val reasonId: Long = 0,
	val element: ClassRegDataElement? = null,
)

@Serializable
data class ClassRegDataElement(
	val id: Long = 0,
	val type: Long = 0,
)

@Serializable
data class ClassRegDataStudent(
	val id: Long = 0,
	val firstName: String? = null,
	val lastName: String? = null,
)
