package com.deelabs.untisplus.data.repository

import com.deelabs.untisplus.data.model.github.GitHubApi
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Provider recommended by the GitHub failover config for newly created accounts. */
enum class RecommendedApiProvider {
	OFFICIAL,
	UNTISPLUS,
	UNTISPLUS_BETA,
	CUSTOM;

	companion object {
		fun parse(value: String?): RecommendedApiProvider? = value?.trim()?.uppercase()
			?.replace('-', '_')?.let { runCatching { valueOf(it) }.getOrNull() }
	}
}

@Serializable
data class ApiRecommendationConfig(
	@SerialName("provider") val provider: String? = null,
	@SerialName("customUrl") val customUrl: String? = null,
)

data class ApiRecommendation(
	val provider: RecommendedApiProvider = RecommendedApiProvider.OFFICIAL,
	val customUrl: String? = null,
)

/**
 * Reads the emergency API-provider recommendation published in the GitHub repo.
 *
 * This is a single opt-in GET when creating/adding an account or opening the
 * advanced provider selector: no device identifiers, no credentials, no
 * periodic checks. On any failure the safe default is OFFICIAL.
 */
class ApiRecommendationRepository(
	private val httpClient: HttpClient,
) {
	suspend fun fetch(): ApiRecommendation = runCatching {
		// raw.githubusercontent.com serves text/plain, so decode the body text explicitly
		// instead of relying on Ktor ContentNegotiation's application/json matcher.
		val raw = httpClient.get(GitHubApi.URL_GITHUB_API_RECOMMENDATION).bodyAsText()
		val config = Json { ignoreUnknownKeys = true }.decodeFromString<ApiRecommendationConfig>(raw)
		val provider = RecommendedApiProvider.parse(config.provider) ?: return@runCatching ApiRecommendation()
		val url = config.customUrl?.trim()?.takeIf { it.isNotBlank() }
		if (provider == RecommendedApiProvider.CUSTOM && url == null) {
			return@runCatching ApiRecommendation()
		}
		ApiRecommendation(provider, url)
	}.getOrDefault(ApiRecommendation())
}
