package com.deelabs.untisplus.api.model.response

import kotlinx.serialization.Serializable

/** Official `GET view/v1/timetable/filter` response (Untis Mobile `TimetableFilterDto`). */
@Serializable
data class TimetableFilterResponse(
	val resourceType: String? = null,
	val classes: List<TimetableClassFilterDto> = emptyList(),
)

/** Official `ClassFilterDto` carrying the responsible class teachers. */
@Serializable
data class TimetableClassFilterDto(
	val `class`: TimetableMasterDataRefDto? = null,
	val classTeacher1: TimetableMasterDataRefDto? = null,
	val classTeacher2: TimetableMasterDataRefDto? = null,
)

/** Official `MasterDataRefDto`. */
@Serializable
data class TimetableMasterDataRefDto(
	val id: Long = 0,
	val shortName: String? = null,
	val longName: String? = null,
	val displayName: String? = null,
)
