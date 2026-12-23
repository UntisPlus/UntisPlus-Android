package com.deelabs.untisplus.modules

import com.deelabs.untisplus.data.database.entities.jsonRpcApiUrl
import com.deelabs.untisplus.data.database.entities.restApiUrl

import com.deelabs.untisplus.api.client.UserDataApi
import com.deelabs.untisplus.api.client.installCookieStorage
import com.deelabs.untisplus.api.rest.MessagesApi
import com.deelabs.untisplus.api.rest.UserApi
import com.deelabs.untisplus.data.repository.UserRepository
import com.deelabs.untisplus.exceptions.UntisRestApiException
import com.deelabs.untisplus.model.rest.DraftMessage
import com.deelabs.untisplus.model.rest.ErrorResponse
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.cookies.CookiesStorage
import io.ktor.client.request.forms.formData
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import org.koin.dsl.module
import org.openapitools.client.infrastructure.HttpResponse
import org.openapitools.client.infrastructure.RequestConfig
import org.openapitools.client.infrastructure.RequestMethod
import org.openapitools.client.infrastructure.wrap
import kotlin.reflect.KProperty

val restApiClientModule = module {
	single<MessagesApiFactory> {
		DefaultMessagesApiFactory(get(), get(), get(), get())
	}
	single<UserApiFactory> {
		DefaultUserApiFactory(get(), get(), get(), get())
	}
	single<SaaApiFactory> {
		DefaultSaaApiFactory(get(), get(), get(), get())
	}
	single<TimetableFilterApiFactory> {
		DefaultTimetableFilterApiFactory(get(), get(), get(), get())
	}
	single<StudentDirectoryApiFactory> {
		DefaultStudentDirectoryApiFactory(get(), get(), get(), get())
	}
	single<LessonContentApiFactory> {
		DefaultLessonContentApiFactory(get(), get(), get(), get())
	}
}

interface MessagesApiFactory {
	suspend fun create(): UntisMessagesApi
}

open class UntisMessagesApi(
	baseUrl: String,
	httpClientEngine: HttpClientEngine? = null,
	httpClientConfig: ((HttpClientConfig<*>) -> Unit)? = null,
) : MessagesApi(
	baseUrl,
	httpClientEngine,
	httpClientConfig,
) {
	@Suppress("UNCHECKED_CAST")
	override suspend fun saveDraftMessage(request: kotlin.String): HttpResponse<DraftMessage> {
		val localVariableAuthNames = listOf<String>("bearerAuth")

		val localVariableBody = formData {
			append(
				"request",
				request,
				Headers.build {
					append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
				}
			)
		}

		val localVariableQuery = mutableMapOf<String, List<String>>()
		val localVariableHeaders = mutableMapOf<String, String>()

		val localVariableConfig = RequestConfig<kotlin.Any?>(
			RequestMethod.POST,
			"/view/v2/messages/drafts",
			query = localVariableQuery,
			headers = localVariableHeaders,
			requiresAuthentication = true,
		)

		return multipartFormRequest(
			localVariableConfig,
			localVariableBody,
			localVariableAuthNames
		).wrap()
	}

	@Suppress("UNCHECKED_CAST")
	override suspend fun editDraftMessage(draftId: kotlin.String, request: kotlin.String): HttpResponse<DraftMessage> {
		val localVariableAuthNames = listOf<String>("bearerAuth")

		val localVariableBody = formData {
			append(
				"request",
				request,
				Headers.build {
					append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
				}
			)
		}

		val localVariableQuery = mutableMapOf<String, List<String>>()
		val localVariableHeaders = mutableMapOf<String, String>()

		val localVariableConfig = RequestConfig<kotlin.Any?>(
			RequestMethod.PUT,
			"/view/v2/messages/drafts/{draftId}".replace("{" + "draftId" + "}", "$draftId"),
			query = localVariableQuery,
			headers = localVariableHeaders,
			requiresAuthentication = true,
		)

		return multipartFormRequest(
			localVariableConfig,
			localVariableBody,
			localVariableAuthNames
		).wrap()
	}
}

class DefaultMessagesApiFactory constructor(
	private val userRepository: UserRepository,
	private val userDataApi: UserDataApi,
	private val httpClientEngineFactory: HttpClientEngineFactory<*>,
	private val cookiesStorage: CookiesStorage
) : MessagesApiFactory {
	val messagesApi by keyedLazy({ userRepository.currentUser!!.id }) {
		UntisMessagesApi(
			baseUrl = userRepository.currentUser!!.restApiUrl.toString(),
			httpClientEngine = httpClientEngineFactory.create()
		) {
			it.expectSuccess = true
			it.installCookieStorage(cookiesStorage)
			it.install(ContentNegotiation) {
				json(REST_JSON)
			}
			it.install(HttpRequestRetry) {
				retryOnServerErrors(maxRetries = 3)
				retryOnException(maxRetries = 3)
				exponentialDelay()
			}
			it.HttpResponseValidator {
				handleResponseExceptionWithRequest { exception, request ->
					val clientException = exception as? ClientRequestException ?: return@handleResponseExceptionWithRequest
					val exceptionResponse = clientException.response
					val errorResponse = exceptionResponse.body<ErrorResponse>()
					throw UntisRestApiException(errorResponse)
				}
			}
		}
	}

	override suspend fun create(): UntisMessagesApi = messagesApi.apply {
		val user = userRepository.currentUser!!
		// TODO: Only fetch token if missing or expired
		val token = userDataApi.getAuthToken(user.jsonRpcApiUrl.toString(), user.user, user.key)
		setBearerToken(token)
	}
}

interface UserApiFactory {
	suspend fun create(): UserApi
}

/** REST client for the official app's home/integration links. */
class DefaultUserApiFactory constructor(
	private val userRepository: UserRepository,
	private val userDataApi: UserDataApi,
	private val httpClientEngineFactory: HttpClientEngineFactory<*>,
	private val cookiesStorage: CookiesStorage
) : UserApiFactory {
	val userApi by keyedLazy({ userRepository.currentUser!!.id }) {
		UserApi(
			baseUrl = userRepository.currentUser!!.restApiUrl.toString(),
			httpClientEngine = httpClientEngineFactory.create()
		) {
			it.expectSuccess = true
			it.installCookieStorage(cookiesStorage)
			it.install(ContentNegotiation) {
				json(REST_JSON)
			}
			it.install(HttpRequestRetry) {
				retryOnServerErrors(maxRetries = 3)
				retryOnException(maxRetries = 3)
				exponentialDelay()
			}
			it.HttpResponseValidator {
				handleResponseExceptionWithRequest { exception, request ->
					val clientException = exception as? ClientRequestException ?: return@handleResponseExceptionWithRequest
					throw UntisRestApiException(clientException.response.body<ErrorResponse>())
				}
			}
		}
	}

	override suspend fun create(): UserApi = userApi.apply {
		val user = userRepository.currentUser!!
		val token = userDataApi.getAuthToken(user.jsonRpcApiUrl.toString(), user.user, user.key)
		setBearerToken(token)
	}
}

interface SaaApiFactory {
	suspend fun create(): com.deelabs.untisplus.api.client.StudentAbsenceAdminApi
	suspend fun bearerToken(): String
	suspend fun restApiUrl(): String
}

class DefaultSaaApiFactory constructor(
	private val userRepository: UserRepository,
	private val userDataApi: UserDataApi,
	private val httpClientEngineFactory: HttpClientEngineFactory<*>,
	private val cookiesStorage: CookiesStorage
) : SaaApiFactory {
	val saaApi by keyedLazy({ userRepository.currentUser!!.id }) {
		com.deelabs.untisplus.api.client.StudentAbsenceAdminApi(
			engineFactory = httpClientEngineFactory,
			config = {
				it.expectSuccess = true
				it.installCookieStorage(cookiesStorage)
				it.install(HttpRequestRetry) {
					retryOnServerErrors(maxRetries = 2)
					retryOnException(maxRetries = 2)
					exponentialDelay()
				}
			}
		)
	}

	override suspend fun create(): com.deelabs.untisplus.api.client.StudentAbsenceAdminApi = saaApi
	override suspend fun bearerToken(): String {
		val user = userRepository.currentUser!!
		return userDataApi.getAuthToken(user.jsonRpcApiUrl.toString(), user.user, user.key)
	}
	override suspend fun restApiUrl(): String = userRepository.currentUser!!.restApiUrl.toString()
}

interface TimetableFilterApiFactory {
	suspend fun create(): com.deelabs.untisplus.api.client.TimetableFilterApi
	suspend fun bearerToken(): String
	suspend fun restApiUrl(): String
}

class DefaultTimetableFilterApiFactory constructor(
	private val userRepository: UserRepository,
	private val userDataApi: UserDataApi,
	private val httpClientEngineFactory: HttpClientEngineFactory<*>,
	private val cookiesStorage: CookiesStorage
) : TimetableFilterApiFactory {
	val timetableFilterApi by keyedLazy({ userRepository.currentUser!!.id }) {
		com.deelabs.untisplus.api.client.TimetableFilterApi(
			engineFactory = httpClientEngineFactory,
			config = {
				it.expectSuccess = true
				it.installCookieStorage(cookiesStorage)
				it.install(HttpRequestRetry) {
					retryOnServerErrors(maxRetries = 2)
					retryOnException(maxRetries = 2)
					exponentialDelay()
				}
			}
		)
	}

	override suspend fun create(): com.deelabs.untisplus.api.client.TimetableFilterApi = timetableFilterApi
	override suspend fun bearerToken(): String {
		val user = userRepository.currentUser!!
		return userDataApi.getAuthToken(user.jsonRpcApiUrl.toString(), user.user, user.key)
	}
	override suspend fun restApiUrl(): String = userRepository.currentUser!!.restApiUrl.toString()
}

interface StudentDirectoryApiFactory {
	suspend fun create(): com.deelabs.untisplus.api.client.StudentDirectoryApi
	suspend fun bearerToken(): String
	suspend fun restApiUrl(): String
}

class DefaultStudentDirectoryApiFactory constructor(
	private val userRepository: UserRepository,
	private val userDataApi: UserDataApi,
	private val httpClientEngineFactory: HttpClientEngineFactory<*>,
	private val cookiesStorage: CookiesStorage
) : StudentDirectoryApiFactory {
	val studentDirectoryApi by keyedLazy({ userRepository.currentUser!!.id }) {
		com.deelabs.untisplus.api.client.StudentDirectoryApi(
			engineFactory = httpClientEngineFactory,
			config = {
				it.expectSuccess = true
				it.installCookieStorage(cookiesStorage)
				it.install(HttpRequestRetry) {
					retryOnServerErrors(maxRetries = 2)
					retryOnException(maxRetries = 2)
					exponentialDelay()
				}
			}
		)
	}

	override suspend fun create(): com.deelabs.untisplus.api.client.StudentDirectoryApi = studentDirectoryApi
	override suspend fun bearerToken(): String {
		val user = userRepository.currentUser!!
		return userDataApi.getAuthToken(user.jsonRpcApiUrl.toString(), user.user, user.key)
	}
	override suspend fun restApiUrl(): String = userRepository.currentUser!!.restApiUrl.toString()
}

interface LessonContentApiFactory {
	suspend fun create(): com.deelabs.untisplus.api.client.LessonContentApi
	suspend fun bearerToken(): String
	suspend fun restApiUrl(): String
}

class DefaultLessonContentApiFactory constructor(
	private val userRepository: UserRepository,
	private val userDataApi: UserDataApi,
	private val httpClientEngineFactory: HttpClientEngineFactory<*>,
	private val cookiesStorage: CookiesStorage
) : LessonContentApiFactory {
	val lessonContentApi by keyedLazy({ userRepository.currentUser!!.id }) {
		com.deelabs.untisplus.api.client.LessonContentApi(
			engineFactory = httpClientEngineFactory,
			config = {
				it.expectSuccess = true
				it.installCookieStorage(cookiesStorage)
				it.install(HttpRequestRetry) {
					retryOnServerErrors(maxRetries = 2)
					retryOnException(maxRetries = 2)
					exponentialDelay()
				}
			}
		)
	}

	override suspend fun create(): com.deelabs.untisplus.api.client.LessonContentApi = lessonContentApi
	override suspend fun bearerToken(): String {
		val user = userRepository.currentUser!!
		return userDataApi.getAuthToken(user.jsonRpcApiUrl.toString(), user.user, user.key)
	}
	override suspend fun restApiUrl(): String = userRepository.currentUser!!.restApiUrl.toString()
}

/** Untis REST responses carry extra fields not declared in our generated models. */
private val REST_JSON = Json {
	ignoreUnknownKeys = true
	isLenient = true
	encodeDefaults = true
}

class KeyedLazy<K, V>(
	private val keyProvider: () -> K,
	private val initializer: (K) -> V
) {
	private var cachedKey: K? = null
	private var cachedValue: V? = null

	operator fun getValue(thisRef: Any?, property: KProperty<*>): V = synchronized(this) {
		val key = keyProvider()
		if (cachedKey != key) {
			cachedValue = initializer(key)
			cachedKey = key
		}
		return cachedValue!!
	}
}

fun <K, V> keyedLazy(keyProvider: () -> K, initializer: (K) -> V): KeyedLazy<K, V> =
	KeyedLazy(keyProvider, initializer)
