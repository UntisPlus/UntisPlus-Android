package com.deelabs.untisplus.api.client

import com.deelabs.untisplus.api.model.request.RequestData
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

open class ApiClient() {
	private lateinit var client: HttpClient

	constructor(
		httpClientEngine: HttpClientEngine?,
		httpClientConfig: ((HttpClientConfig<*>) -> Unit)? = null,
		jsonBlock: Json,
	) : this() {
		val clientConfig: (HttpClientConfig<*>) -> Unit by lazy {
			{
				it.install(ContentNegotiation) {
					json(jsonBlock, contentType = ContentType.Application.Json)
					json(jsonBlock, contentType = ContentType.Application.JsonRpc)
				}
				httpClientConfig?.invoke(it)
			}
		}

		client = httpClientEngine?.let { HttpClient(it, clientConfig) } ?: HttpClient(clientConfig)
	}

	constructor(
		httpClientEngineFactory: HttpClientEngineFactory<*>?,
		httpClientConfig: ((HttpClientConfig<*>) -> Unit)? = null,
		jsonBlock: Json,
	) : this(
		httpClientEngineFactory?.create(), httpClientConfig, jsonBlock
	)

	constructor(
		httpClient: HttpClient
	) : this() {
		this.client = httpClient
	}

	protected suspend fun request(
		path: String, body: RequestData? = null
	): HttpResponse = withContext(Dispatchers.IO) {
		return@withContext client.post(path) {
			contentType(ContentType.Application.Json)
			setBody(body)
		}
	}

	/**
	 * Plain REST GET with an absolute [path]. Used by the proxy endpoints
	 * (`/status`, `/healthz`, `/me`, ...), which are not JSON-RPC.
	 */
	protected suspend fun get(path: String): HttpResponse = withContext(Dispatchers.IO) {
		return@withContext client.get(path)
	}

	/**
	 * Plain REST POST of [body] as JSON to an absolute [path]. Unlike [request]
	 * this accepts an arbitrary body type, for the proxy's write endpoints.
	 */
	protected suspend fun post(path: String, body: Any?): HttpResponse = withContext(Dispatchers.IO) {
		return@withContext client.post(path) {
			contentType(ContentType.Application.Json)
			setBody(body)
		}
	}

	/**
	 * Plain REST GET with explicit [headers] (`Authorization`, `X-TenantID`, ...).
	 * Used for the direct school APIs that are not JSON-RPC.
	 */
	protected suspend fun get(
		path: String,
		headers: Map<String, String>
	): HttpResponse = withContext(Dispatchers.IO) {
		return@withContext client.get(path) {
			headers.forEach { (name, value) -> header(name, value) }
		}
	}

	/** Plain REST POST with explicit [headers] and an optional JSON [body]. */
	protected suspend fun post(
		path: String,
		headers: Map<String, String>,
		body: Any? = null
	): HttpResponse = withContext(Dispatchers.IO) {
		return@withContext client.post(path) {
			headers.forEach { (name, value) -> header(name, value) }
			if (body != null) {
				contentType(ContentType.Application.Json)
				setBody(body)
			}
		}
	}

	/** Plain REST DELETE of an absolute [path]. */
	protected suspend fun delete(path: String): HttpResponse = withContext(Dispatchers.IO) {
		return@withContext client.delete(path)
	}

	/** Plain REST DELETE with explicit [headers]. */
	protected suspend fun delete(
		path: String,
		headers: Map<String, String>
	): HttpResponse = withContext(Dispatchers.IO) {
		return@withContext client.delete(path) {
			headers.forEach { (name, value) -> header(name, value) }
		}
	}

	/** Plain REST PUT with explicit [headers] and a JSON [body]. */
	protected suspend fun put(
		path: String,
		headers: Map<String, String>,
		body: Any? = null
	): HttpResponse = withContext(Dispatchers.IO) {
		return@withContext client.put(path) {
			headers.forEach { (name, value) -> header(name, value) }
			if (body != null) {
				contentType(ContentType.Application.Json)
				setBody(body)
			}
		}
	}

	/** Plain REST PATCH of [body] as JSON to an absolute [path]. */
	protected suspend fun patch(path: String, body: Any?): HttpResponse = withContext(Dispatchers.IO) {
		return@withContext client.patch(path) {
			contentType(ContentType.Application.Json)
			setBody(body)
		}
	}

	/** Exposes the underlying client for streaming (SSE). */
	protected val httpClient: HttpClient
		get() = client

	private val ContentType.Application.JsonRpc: ContentType
		get() = ContentType("application", "json-rpc")

	companion object {
		const val DEFAULT_SCHOOLSEARCH_URL = "https://schoolsearch.webuntis.com/schoolquery2"
		val DEFAULT_JSON = Json {
			ignoreUnknownKeys = true
			isLenient = true
			encodeDefaults = true
			prettyPrint = true // TODO only for DEV
		}

		/**
		 * Analytics request bodies omit unset optional fields: the proxy's
		 * `ReportRequest` sets `additionalProperties: false`, so a sent `null`
		 * would be rejected as an unknown property.
		 */
		val ANALYTICS_JSON = Json(DEFAULT_JSON) {
			explicitNulls = false
		}

		const val METHOD_CREATE_IMMEDIATE_ABSENCE = "createImmediateAbsence2017"
		const val METHOD_CREATE_ABSENCES = "createAbsences2017"
		const val METHOD_DELETE_ABSENCE = "deleteAbsence2017"
		const val METHOD_EDIT_ABSENCE = "editAbsence2017"
		const val METHOD_GET_ABSENCES = "getStudentAbsences2017"
		const val METHOD_SUBMIT_EXCUSE = "submitExcuse2017"
		const val METHOD_SUBMIT_OWN_ABSENCE = "submitOwnAbsence2017"
		const val METHOD_GET_PDAY_APPOINTMENTS = "getPDayAppointments"
		const val METHOD_REQUEST_PASSWORD_RESET = "requestPasswordReset"
		const val METHOD_GET_APP_SHARED_SECRET = "getAppSharedSecret"
		const val METHOD_GET_AUTH_TOKEN = "getAuthToken"
		const val METHOD_GET_EXAMS = "getExams2017"
		const val METHOD_GET_HOMEWORK = "getHomeWork2017"
		const val METHOD_GET_CLASSREG_DATA = "getClassregData2017"
		const val METHOD_GET_MESSAGES = "getMessagesOfDay2017"
		const val METHOD_GET_OFFICEHOURS = "getOfficeHours2017"
		const val METHOD_GET_OFFICE_HOUR_REGISTRATIONS = "getOfficeHourRegistrations2017"
		const val METHOD_GET_PERIOD_DATA = "getPeriodData2017"
		const val METHOD_GET_TIMETABLE = "getTimetable2017"
		const val METHOD_GET_USER_DATA = "getUserData2017"
		const val METHOD_SEARCH_SCHOOLS = "searchSchool"
		const val METHOD_SUBMIT_ABSENCES_CHECKED = "submitAbsencesChecked2017"
		const val METHOD_GET_LESSON_TOPIC = "getLessonTopic2017"
		const val METHOD_SUBMIT_LESSON_TOPIC = "submitLessonTopic"
	}
}
