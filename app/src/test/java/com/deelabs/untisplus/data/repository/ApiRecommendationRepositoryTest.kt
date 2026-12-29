package com.deelabs.untisplus.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ApiRecommendationRepositoryTest {
	private fun repoWith(
		body: String,
		status: HttpStatusCode = HttpStatusCode.OK,
		contentType: String = ContentType.Text.Plain.toString(),
	): ApiRecommendationRepository {
		val client = HttpClient(MockEngine { respond(body, status, headersOf("Content-Type", contentType)) }) {
			install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
		}
		return ApiRecommendationRepository(client)
	}

	@Test
	fun parsesOfficialLowercase() = runBlocking {
		assertEquals(RecommendedApiProvider.OFFICIAL, repoWith("""{"provider":"official"}""").fetch().provider)
	}

	@Test
	fun parsesUntisPlusAndBeta() = runBlocking {
		assertEquals(RecommendedApiProvider.UNTISPLUS, repoWith("""{"provider":"untisplus"}""").fetch().provider)
		assertEquals(RecommendedApiProvider.UNTISPLUS_BETA, repoWith("""{"provider":"untisplus-beta"}""").fetch().provider)
	}

	@Test
	fun parsesCustomWithAddress() = runBlocking {
		val result = repoWith("""{"provider":"custom","customUrl":"https://api.example.com"}""").fetch()
		assertEquals(RecommendedApiProvider.CUSTOM, result.provider)
		assertEquals("https://api.example.com", result.customUrl)
	}

	@Test
	fun fallsBackToOfficialOnBadDataOrNetworkError() = runBlocking {
		assertEquals(RecommendedApiProvider.OFFICIAL, repoWith("""{"provider":"custom"}""").fetch().provider)
		assertEquals(RecommendedApiProvider.OFFICIAL, repoWith("""not json""").fetch().provider)
		assertEquals(RecommendedApiProvider.OFFICIAL, repoWith("""{}""", HttpStatusCode.NotFound).fetch().provider)
		assertEquals(RecommendedApiProvider.OFFICIAL, repoWith("""{"provider":"unknown"}""").fetch().provider)
	}

	@Test
	fun parsesTextPlainResponseLikeRawGithub() = runBlocking {
		assertEquals(
			RecommendedApiProvider.UNTISPLUS,
			repoWith("""{"provider":"untisplus","customUrl":null,"note":"failover"}""", contentType = "text/plain; charset=utf-8").fetch().provider,
		)
	}
}
