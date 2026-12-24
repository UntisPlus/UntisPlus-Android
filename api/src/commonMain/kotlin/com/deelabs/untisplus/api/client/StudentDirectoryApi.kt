package com.deelabs.untisplus.api.client

import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineFactory
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Official `Recipient` from `view/v1/messages/recipients/STUDENTS` and `/search`. */
@Serializable
data class StudentDirectoryRecipient(
	val id: Long? = null,
	val personId: Long? = null,
	val displayName: String? = null,
	val className: String? = null,
	val subtitle: String? = null,
	val imageUrl: String? = null,
)

/** Official `Section` -> `Group` tree from `RecipientSectionsResponse`. */
@Serializable
data class StudentRecipientsGroup(
	val groupId: String? = null,
	val title: String? = null,
	val subtitle: String? = null,
	val details: String? = null,
	val personIds: List<Long> = emptyList(),
	val recipients: List<StudentDirectoryRecipient> = emptyList(),
)

@Serializable
data class StudentRecipientsSection(
	val sectionType: String? = null,
	val groups: List<StudentRecipientsGroup> = emptyList(),
)

/** Official `RecipientSectionsResponse` from `view/v1/messages/recipients/{option}`. */
@Serializable
data class StudentRecipientsResponse(
	val persons: List<StudentDirectoryRecipient> = emptyList(),
	val sections: List<StudentRecipientsSection> = emptyList(),
)

/** Official user entry from `view/v2/messages/users`. */
@Serializable
data class MessagesUser(
	val id: Long? = null,
	val displayName: String? = null,
	val firstName: String? = null,
	val lastName: String? = null,
	val type: String? = null,
	val role: String? = null,
)

/**
 * Official student directory via the WebUntis messenger recipient endpoints.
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
	open suspend fun getStudentRecipients(
		restApiUrl: String,
		bearerToken: String,
	): StudentRecipientsResponse {
		return get(
			path = "$restApiUrl/view/v1/messages/recipients/STUDENTS",
			headers = mapOf("Authorization" to "Bearer $bearerToken")
		).body()
	}

	open suspend fun getUsers(
		restApiUrl: String,
		bearerToken: String,
	): List<MessagesUser> {
		return get(
			path = "$restApiUrl/view/v2/messages/users",
			headers = mapOf("Authorization" to "Bearer $bearerToken")
		).body()
	}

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
