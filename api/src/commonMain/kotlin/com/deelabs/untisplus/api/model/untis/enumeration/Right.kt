package com.deelabs.untisplus.api.model.untis.enumeration

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Server-granted permissions. Schools can add rights that this client does not
 * know yet, so unknown values decode to [UNKNOWN] instead of failing the whole
 * user data response.
 */
@Serializable(with = RightSerializer::class)
enum class Right {
	R_MY_ABSENCES,
	R_OFFICEHOURS,
	W_OWN_ABSENCE,
	W_OWN_ABSENCEREASON,
	R_EXCUSE,
	W_EXCUSE,
	R_PARENTSDAY,
	CLASSREGISTER,
	MESSENGER,
	UNKNOWN
}

object RightSerializer : KSerializer<Right> {
	override val descriptor: SerialDescriptor =
		PrimitiveSerialDescriptor("com.deelabs.untisplus.api.model.untis.enumeration.Right", PrimitiveKind.STRING)

	override fun serialize(encoder: Encoder, value: Right) {
		encoder.encodeString(value.name)
	}

	override fun deserialize(decoder: Decoder): Right {
		val value = decoder.decodeString()
		return Right.entries.firstOrNull { it.name == value } ?: Right.UNKNOWN
	}
}
