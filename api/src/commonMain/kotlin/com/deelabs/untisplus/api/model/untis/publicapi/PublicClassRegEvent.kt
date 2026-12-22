package com.deelabs.untisplus.api.model.untis.publicapi

import kotlinx.serialization.Serializable

/**
 * Public JSON-RPC `getClassregEvents` item (best-effort schema; servers vary).
 */
@Serializable
data class PublicClassRegEvent(
	val id: Long = 0,
	val date: Int = 0,
	@Serializable(with = LenientNullableLongSerializer::class)
	val studentId: Long? = null,
	@Serializable(with = LenientNullableLongSerializer::class)
	val studentid: Long? = null,
	val surName: String? = null,
	val surname: String? = null,
	val foreName: String? = null,
	val forename: String? = null,
	val longname: String? = null,
	val name: String? = null,
	val subject: String? = null,
	@Serializable(with = LenientNullableLongSerializer::class)
	val subjectId: Long? = null,
	@Serializable(with = LenientNullableLongSerializer::class)
	val reasonId: Long? = null,
	@Serializable(with = LenientNullableLongSerializer::class)
	val categoryId: Long? = null,
	val reason: String? = null,
	val text: String? = null,
	val `class`: String? = null,
	@Serializable(with = LenientNullableLongSerializer::class)
	val klasseId: Long? = null,
)
