package com.deelabs.untisplus.data.repository

import com.deelabs.untisplus.api.client.SubstitutionPlanningApi
import com.deelabs.untisplus.api.client.UserDataApi
import com.deelabs.untisplus.api.model.untis.substitutionplanning.SubstitutionRequestDto
import com.deelabs.untisplus.data.database.entities.User
import com.deelabs.untisplus.data.database.entities.jsonRpcApiUrlString
import com.deelabs.untisplus.data.database.entities.normalizeApiEndpoint
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Substitution requests addressed to the logged-in teacher, read from the
 * school's direct substitution-planning API (the official app's module).
 * This is not the UntisPlus proxy; it needs the school origin, an auth token
 * and the school login as `X-TenantID`.
 */
interface SubstitutionPlanningRepository {
	/** Whether this account could plausibly use the module (teacher/staff). */
	val isSupportedForCurrentUser: Boolean

	suspend fun requests(): Result<List<SubstitutionRequestDto>>

	suspend fun accept(requestId: Long): Result<Unit>

	suspend fun decline(requestId: Long): Result<Unit>
}

class DefaultSubstitutionPlanningRepository constructor(
	private val userRepository: UserRepository,
	private val userDataApi: UserDataApi,
	private val substitutionPlanningApi: SubstitutionPlanningApi,
) : SubstitutionPlanningRepository {
	override val isSupportedForCurrentUser: Boolean
		get() = userRepository.currentUser?.let { it.schoolInfo != null && !it.anonymous } == true

	override suspend fun requests(): Result<List<SubstitutionRequestDto>> = runCatching {
		val context = context()
		substitutionPlanningApi.getAskTeacherRequests(
			baseUrl = context.baseUrl,
			token = context.token,
			tenantId = context.tenantId
		).substitutionRequests
	}

	override suspend fun accept(requestId: Long): Result<Unit> = runCatching {
		val context = context()
		substitutionPlanningApi.acceptRequest(
			baseUrl = context.baseUrl,
			token = context.token,
			tenantId = context.tenantId,
			periodId = requestId
		)
	}

	override suspend fun decline(requestId: Long): Result<Unit> = runCatching {
		val context = context()
		substitutionPlanningApi.declineRequest(
			baseUrl = context.baseUrl,
			token = context.token,
			tenantId = context.tenantId,
			periodId = requestId
		)
	}

	private suspend fun context(): PlanningContext {
		val user = userRepository.currentUser ?: error("No active account")
		val loginName = user.schoolInfo?.loginName?.takeIf { it.isNotBlank() }
			?: error("School login name is missing")
		val baseUrl = user.substitutionPlanningBaseUrl()
			?: error("School server is missing")
		val token = userDataApi.getAuthToken(user.jsonRpcApiUrlString, user.user, user.key)
		val tenantId = URLEncoder.encode(loginName, StandardCharsets.UTF_8.name())
		return PlanningContext(baseUrl = baseUrl, token = token, tenantId = tenantId)
	}

	private data class PlanningContext(
		val baseUrl: String,
		val token: String,
		val tenantId: String
	)
}

/**
 * `{schoolOrigin}/api/v2/`. Derived from the school's own server URL, not from
 * the (possibly proxied) API host, because the planning module is direct.
 */
internal fun User.substitutionPlanningBaseUrl(): String? {
	val raw = schoolInfo?.serverUrl?.takeIf { it.isNotBlank() }
		?: return null
	val (scheme, authority) = normalizeApiEndpoint(raw) ?: return null
	return "$scheme://$authority/api/v2/"
}
