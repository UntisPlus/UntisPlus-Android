package com.deelabs.untisplus.api.model.untis.substitutionplanning

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Response of the direct school substitution-planning API
 * (`GET /api/v2/view/ask-teacher-requests-view`), the endpoint used by the
 * official app's "substitution requests" screen.
 *
 * Field names mirror the official Gson DTOs. Unknown fields are ignored by the
 * shared [com.deelabs.untisplus.api.client.ApiClient.DEFAULT_JSON] config.
 */
@Serializable
data class AskTeacherViewDto(
	val substitutionRequests: List<SubstitutionRequestDto> = emptyList()
)

@Serializable
data class SubstitutionRequestDto(
	val period: SubstitutionPeriodDto? = null,
	val periodConflict: SubstitutionPeriodConflictDto? = null,
	val state: SubstitutionRequestState = SubstitutionRequestState.UNKNOWN
) {
	/**
	 * Id the accept/decline endpoints expect. The official app prefers the
	 * conflict id and falls back to the period's `wuId`.
	 */
	val requestId: Long?
		get() = periodConflict?.id ?: period?.wuId?.takeIf { it > 0 }
}

/** Request state; new server-side values decode to [UNKNOWN] instead of failing. */
@Serializable(with = SubstitutionRequestStateSerializer::class)
enum class SubstitutionRequestState {
	ACCEPTED,
	ABORTED,
	DECLINED,
	PENDING,
	EXPIRED,
	TAKEN,
	UNKNOWN
}

object SubstitutionRequestStateSerializer : KSerializer<SubstitutionRequestState> {
	override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(
		"com.deelabs.untisplus.api.model.untis.substitutionplanning.SubstitutionRequestState",
		PrimitiveKind.STRING
	)

	override fun serialize(encoder: Encoder, value: SubstitutionRequestState) {
		encoder.encodeString(value.name)
	}

	override fun deserialize(decoder: Decoder): SubstitutionRequestState {
		val value = decoder.decodeString()
		return SubstitutionRequestState.entries.firstOrNull { it.name == value }
			?: SubstitutionRequestState.UNKNOWN
	}
}

@Serializable
data class SubstitutionPeriodDto(
	val startDateTime: String? = null,
	val endDateTime: String? = null,
	val subject: SubstitutionSubjectRef? = null,
	val klassen: List<SubstitutionPeriodKlasse> = emptyList(),
	val rooms: List<SubstitutionPeriodRoom> = emptyList(),
	val teachers: List<SubstitutionPeriodTeacher> = emptyList(),
	val unitOfDay: Int = 0,
	val wuId: Long = 0,
	val isCanceled: Boolean = false
)

@Serializable
data class SubstitutionPeriodConflictDto(
	val id: Long? = null,
	val startDateTime: String? = null,
	val endDateTime: String? = null,
	val subject: SubstitutionSubjectRef? = null,
	val klassen: List<SubstitutionKlasseRef> = emptyList(),
	val rooms: List<SubstitutionRoomRef> = emptyList(),
	val originalTeacher: SubstitutionTeacherRef? = null,
	val askTeacherStats: SubstitutionAskTeacherStats? = null,
	val unitOfDay: Int? = null
)

@Serializable
data class SubstitutionPeriodKlasse(
	val hasOpenConflicts: Boolean = false,
	val klasse: SubstitutionKlasseRef? = null
)

@Serializable
data class SubstitutionPeriodRoom(
	val hasOpenConflicts: Boolean? = null,
	val currentRoom: SubstitutionRoomRef? = null,
	val removedRoom: SubstitutionRoomRef? = null
)

@Serializable
data class SubstitutionPeriodTeacher(
	val isPublished: Boolean = false,
	val currentTeacher: SubstitutionTeacherRef? = null,
	val removedTeacher: SubstitutionTeacherRef? = null
)

@Serializable
data class SubstitutionSubjectRef(
	val displayName: String? = null
)

@Serializable
data class SubstitutionKlasseRef(
	val displayName: String? = null
)

@Serializable
data class SubstitutionRoomRef(
	val id: Long = 0,
	val displayName: String? = null
)

@Serializable
data class SubstitutionTeacherRef(
	val id: Long = 0,
	val displayName: String? = null,
	val imageUrl: String? = null
)

@Serializable
data class SubstitutionAskTeacherStats(
	val asked: Int? = null,
	val declined: Int? = null
)

/** Classes offered by the request's conflict (or period) for display. */
fun SubstitutionRequestDto.displayableClasses(): List<String> {
	periodConflict?.klassen?.mapNotNull { it.displayName?.takeIf(String::isNotBlank) }
		?.takeIf { it.isNotEmpty() }
		?.let { return it }
	return period?.klassen?.mapNotNull { it.klasse?.displayName?.takeIf(String::isNotBlank) }.orEmpty()
}

/** Rooms offered by the request's conflict (or period) for display. */
fun SubstitutionRequestDto.displayableRooms(): List<String> {
	periodConflict?.rooms?.mapNotNull { it.displayName?.takeIf(String::isNotBlank) }
		?.takeIf { it.isNotEmpty() }
		?.let { return it }
	return period?.rooms?.mapNotNull { it.currentRoom?.displayName?.takeIf(String::isNotBlank) }.orEmpty()
}

/** Teacher for the request; the conflict keeps the original teacher. */
fun SubstitutionRequestDto.displayableTeacher(): String? =
	periodConflict?.originalTeacher?.displayName?.takeIf(String::isNotBlank)
		?: period?.teachers?.firstOrNull()?.currentTeacher?.displayName?.takeIf(String::isNotBlank)

/** Subject of the request, preferring the conflict data. */
fun SubstitutionRequestDto.displayableSubject(): String? =
	periodConflict?.subject?.displayName?.takeIf(String::isNotBlank)
		?: period?.subject?.displayName?.takeIf(String::isNotBlank)

/** Start of the request, preferring the conflict data. */
fun SubstitutionRequestDto.displayableStart(): String? =
	periodConflict?.startDateTime?.takeIf(String::isNotBlank)
		?: period?.startDateTime?.takeIf(String::isNotBlank)

/** End of the request, preferring the conflict data. */
fun SubstitutionRequestDto.displayableEnd(): String? =
	periodConflict?.endDateTime?.takeIf(String::isNotBlank)
		?: period?.endDateTime?.takeIf(String::isNotBlank)
