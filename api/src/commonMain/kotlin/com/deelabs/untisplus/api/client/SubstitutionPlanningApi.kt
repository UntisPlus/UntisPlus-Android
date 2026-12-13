package com.deelabs.untisplus.api.client

import com.deelabs.untisplus.api.model.untis.substitutionplanning.AskTeacherViewDto
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngineFactory
import kotlinx.serialization.json.Json

/**
 * Direct school substitution-planning API (`.../api/v2/`). This is the same
 * module the official app uses for teacher substitution requests; it is not
 * proxied by UntisPlus.
 *
 * All calls need a Bearer token from `getAuthToken` and `X-TenantID` set to the
 * URL-encoded school login name.
 */
open class SubstitutionPlanningApi(
	engineFactory: HttpClientEngineFactory<*>,
	config: ((HttpClientConfig<*>) -> Unit)? = null,
	jsonBlock: Json = DEFAULT_JSON
) : ApiClient(
	httpClientEngineFactory = engineFactory,
	httpClientConfig = config,
	jsonBlock = jsonBlock
) {
	/** Fetches the substitution requests currently addressed to this teacher. */
	open suspend fun getAskTeacherRequests(
		baseUrl: String,
		token: String,
		tenantId: String
	): AskTeacherViewDto = get(
		path = "${baseUrl}view/ask-teacher-requests-view",
		headers = authHeaders(token, tenantId)
	).body()

	/** Accepts the substitution request with [periodId]. */
	open suspend fun acceptRequest(baseUrl: String, token: String, tenantId: String, periodId: Long) {
		post(
			path = "${baseUrl}periods/$periodId/changes/ask-teacher/teacher/accept",
			headers = authHeaders(token, tenantId)
		)
	}

	/** Declines the substitution request with [periodId]. */
	open suspend fun declineRequest(baseUrl: String, token: String, tenantId: String, periodId: Long) {
		post(
			path = "${baseUrl}periods/$periodId/changes/ask-teacher/teacher/decline",
			headers = authHeaders(token, tenantId)
		)
	}

	private fun authHeaders(token: String, tenantId: String): Map<String, String> = mapOf(
		"Authorization" to "Bearer $token",
		"X-TenantID" to tenantId,
	)
}
