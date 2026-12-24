package com.deelabs.untisplus.rest

import com.deelabs.untisplus.model.rest.ErrorResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class RestErrorResponseTest {
	private val json = Json { ignoreUnknownKeys = true; isLenient = true }

	@Test
	fun unknownErrorCodeDoesNotThrow() {
		val body = """{"errorCode":"FORBIDDEN","errorMessage":"Access denied","requestId":"r1","traceId":"t1"}"""
		val parsed = json.decodeFromString<ErrorResponse>(body)
		assertEquals("FORBIDDEN", parsed.errorCode)
		assertEquals("Access denied", parsed.errorMessage)
		assertEquals("r1", parsed.requestId)
	}

	@Test
	fun knownErrorCodeParses() {
		val parsed = json.decodeFromString<ErrorResponse>("""{"errorCode":"INTERNAL_ERROR"}""")
		assertEquals("INTERNAL_ERROR", parsed.errorCode)
	}
}
