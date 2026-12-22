package com.deelabs.untisplus.api.model.untis.publicapi

import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Public JSON-RPC class-register responses encode missing numeric ids as `""`,
 * `null`, a number, or a numeric string depending on the server version.
 */
object LenientNullableLongSerializer : KSerializer<Long?> {
	override val descriptor: SerialDescriptor =
		PrimitiveSerialDescriptor("LenientNullableLong", PrimitiveKind.STRING)

	override fun deserialize(decoder: Decoder): Long? {
		if (decoder is JsonDecoder) {
			val element = decoder.decodeJsonElement()
			if (element is JsonNull) return null
			val primitive = element as? JsonPrimitive ?: return null
			if (primitive.isString) return primitive.content.trim().takeIf { it.isNotEmpty() }?.toLongOrNull()
			return primitive.longOrNull ?: primitive.content.trim().takeIf { it.isNotEmpty() }?.toLongOrNull()
		}
		return decoder.decodeString().trim().takeIf { it.isNotEmpty() }?.toLongOrNull()
	}

	override fun serialize(encoder: Encoder, value: Long?) {
		if (value == null) encoder.encodeNull() else encoder.encodeLong(value)
	}
}
