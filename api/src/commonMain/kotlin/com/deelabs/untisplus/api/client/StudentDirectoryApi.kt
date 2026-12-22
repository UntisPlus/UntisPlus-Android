package com.deelabs.untisplus.api.client

import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineFactory
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Official `GET view/v1/messages/recipients/STUDENTS/search` recipient (Untis Mobile `Recipient`). */
@Serializable
data class StudentDirectoryRecipient(
	val id: Long? = null,
	val personId: Long? = null,
	val displayName: String? = null,
	val className: String? = null,
	val subtitle: String? = null,
	val imageUrl: String? = null,
)

/**
 * Official student directory via the messenger recipient search endpoint.
 * No proxy or third-party service is involved.
 */
open class StudentDirectoryApi(
	engineFactory: HttpClientEngineFactory<*>,
	config: ((HttpClientConfig<*>) -> Unit)? = null,
	jsonBlock: Json = Json(DEFAULT_JSON) { explicitNulls = false }
) : ApiClient(
	httpClientEngineFactory = engineFactory,
	httpClientConfig = config,
	jsonBlock = jsonBlock
) {
	open suspend fun searchStudents(
		restApiUrl: String,
		bearerToken: String,
		searchText: String = "",
	): List<StudentDirectoryRecipient> {
		return get(
			path = "$restApiUrl/view/v1/messages/recipients/STUDENTS/search?searchText=$searchText",
			headers = mapOf("Authorization" to "Bearer $bearerToken")
		).body()
	}
}
