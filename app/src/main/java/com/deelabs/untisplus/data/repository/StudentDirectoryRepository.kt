package com.deelabs.untisplus.data.repository

import com.deelabs.untisplus.api.client.StudentDirectoryRecipient
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.modules.StudentDirectoryApiFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** A student known from official WebUntis endpoints, with class name when provided. */
data class StudentDirectoryInfo(
	val id: Long,
	val name: String,
	val className: String? = null,
)

/**
 * Official-direct student directory for timetable element search and messenger recipients.
 *
 * Bootstrap is intentionally cheap (3 official requests) so pickers never hang on slow
 * mobile connections. When the user types a query, [searchStudents] calls the official
 * `GET view/v1/messages/recipients/STUDENTS/search` endpoint on demand and only expands
 * into progressive two-letter prefixes if the server caps the result count.
 */
class StudentDirectoryRepository(
	private val userRepository: UserRepository,
	private val studentDirectoryApiFactory: StudentDirectoryApiFactory,
) {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
	private val _students = MutableStateFlow<Map<Long, StudentDirectoryInfo>>(emptyMap())
	val studentInfo: StateFlow<Map<Long, StudentDirectoryInfo>> = _students
	val allStudents: StateFlow<List<PeriodElement>> = _students
		.map { names -> names.keys.sorted().map { PeriodElement(ElementType.STUDENT, it) } }
		.stateIn(scope, SharingStarted.Eagerly, emptyList())
	val studentNames: StateFlow<Map<Long, String>> = _students
		.map { names -> names.mapValues { it.value.name } }
		.stateIn(scope, SharingStarted.Eagerly, emptyMap())

	fun nameOf(id: Long): String? = _students.value[id]?.name
	fun classOf(id: Long): String? = _students.value[id]?.className

	private var cachedUserId: Long? = null
	private var cachedAtMillis: Long = 0L

	/** Fast bootstrap (no bulk crawling) so UI never shows endless loading. */
	suspend fun loadStudents(force: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
		runCatching {
			val user = userRepository.currentUser ?: return@runCatching
			val now = System.currentTimeMillis()
			if (!force && cachedUserId == user.id && now - cachedAtMillis < CACHE_TTL_MILLIS && _students.value.isNotEmpty()) {
				return@runCatching
			}

			val names = linkedMapOf<Long, StudentDirectoryInfo>()
			user.userData.children.filterNotNull().forEach { child ->
				val name = listOfNotNull(child.firstName, child.lastName).filter { it.isNotBlank() }.joinToString(" ")
				if (child.id > 0 && name.isNotBlank()) names[child.id] = StudentDirectoryInfo(child.id, name)
			}

			val api = studentDirectoryApiFactory.create()
			val restBase = studentDirectoryApiFactory.restApiUrl()
			val token = studentDirectoryApiFactory.bearerToken()

			fun addRecipient(recipient: StudentDirectoryRecipient, groupClass: String? = null) {
				val personId = recipient.personId?.takeIf { it > 0 }
				val recipientId = recipient.id?.takeIf { it > 0 }
				val id = personId ?: recipientId ?: return
				val name = recipient.displayName?.takeIf { it.isNotBlank() }
					?: recipient.className?.takeIf { it.isNotBlank() }
					?: id.toString()
				val className = recipient.className?.takeIf { it.isNotBlank() }
					?: recipient.subtitle?.takeIf { it.isNotBlank() }
					?: groupClass
				val info = StudentDirectoryInfo(id, name, className)
				names.putIfAbsent(id, info)
				if (recipientId != null && recipientId != id) names.putIfAbsent(recipientId, info)
			}

			runCatching { api.getStudentRecipients(restBase, token) }
				.onSuccess { response ->
					response.persons.forEach { addRecipient(it) }
					response.sections.forEach { section ->
						section.groups.forEach { group ->
							val groupClass = group.title?.takeIf { it.isNotBlank() }
							group.personIds.filter { it > 0 }.forEach { id ->
								names.putIfAbsent(id, StudentDirectoryInfo(id, "Student $id", groupClass))
							}
							group.recipients.forEach { addRecipient(it, groupClass) }
						}
					}
					android.util.Log.i(
						"StudentDirectory",
						"recipients/STUDENTS -> ${response.persons.size} persons, " +
							"${response.sections.sumOf { it.groups.size }} groups, ${names.size} unique so far"
					)
				}
				.onFailure {
					android.util.Log.w("StudentDirectory", "view/v1/messages/recipients/STUDENTS failed: ${it.message}")
				}

			runCatching { api.getUsers(restBase, token) }
				.onSuccess { users ->
					users.forEach { u ->
						val id = u.id?.takeIf { it > 0 } ?: return@forEach
						if (u.type.equals("TEACHER", ignoreCase = true) || u.role.equals("TEACHER", ignoreCase = true)) return@forEach
						val name = u.displayName?.takeIf { it.isNotBlank() }
							?: listOfNotNull(u.firstName, u.lastName).filter { it.isNotBlank() }.joinToString(" ")
						names.putIfAbsent(id, StudentDirectoryInfo(id, name.ifBlank { id.toString() }))
					}
					android.util.Log.i("StudentDirectory", "view/v2/messages/users -> ${users.size} users")
				}
				.onFailure {
					android.util.Log.w("StudentDirectory", "view/v2/messages/users failed: ${it.message}")
				}

			runCatching { api.searchStudents(restBase, token, "") }
				.onSuccess { results -> results.forEach { addRecipient(it) } }

			android.util.Log.i("StudentDirectory", "Bootstrap loaded ${names.size} students")
			if (cachedUserId != user.id) _students.value = emptyMap()
			_students.value = names.toSortedMap().toMap()
			cachedUserId = user.id
			cachedAtMillis = now
		}
	}

	/**
	 * On-demand search using the official endpoint. If the response hits the server cap,
	 * progressively refines with appended letters so no students are hidden behind the cap.
	 */
	suspend fun searchStudents(query: String): List<StudentDirectoryInfo> = withContext(Dispatchers.IO) {
		val user = userRepository.currentUser ?: return@withContext emptyList()
		val api = studentDirectoryApiFactory.create()
		val restBase = studentDirectoryApiFactory.restApiUrl()
		val token = studentDirectoryApiFactory.bearerToken()
		val q = query.trim()
		val found = linkedMapOf<Long, StudentDirectoryInfo>()

		fun add(recipient: StudentDirectoryRecipient) {
			val id = recipient.personId?.takeIf { it > 0 }
				?: recipient.id?.takeIf { it > 0 }
				?: return
			val name = recipient.displayName?.takeIf { it.isNotBlank() } ?: id.toString()
			val className = recipient.className?.takeIf { it.isNotBlank() }
				?: recipient.subtitle?.takeIf { it.isNotBlank() }
			found[id] = StudentDirectoryInfo(id, name, className)
		}

		val first = runCatching { api.searchStudents(restBase, token, q) }.getOrDefault(emptyList())
		first.forEach(::add)

		// Full names ("Eskil Stockman") may not match a short-name index; also search
		// individual words so the local short/full-name filter can find the person.
		val wordQueries = q.split(Regex("\\s+")).filter { it.length >= 2 && !it.equals(q, ignoreCase = true) }.distinct()
		if (wordQueries.isNotEmpty()) {
			coroutineScope {
				wordQueries.map { word -> async { runCatching { api.searchStudents(restBase, token, word) }.getOrDefault(emptyList()) } }
					.awaitAll()
			}.flatten().forEach(::add)
		}

		// Only refine when a short query is capped (recipientSearchMaxResult, typically 100).
		if (first.size >= SEARCH_CAP && q.length < 3) {
			val prefixes = ('a'..'z').map { "$q$it" } + ('0'..'9').map { "$q$it" }
			prefixes.chunked(BATCH_SIZE).forEach { batch ->
				coroutineScope {
					batch.map { prefix -> async { runCatching { api.searchStudents(restBase, token, prefix) }.getOrDefault(emptyList()) } }
						.awaitAll()
				}.flatten().forEach(::add)
			}
		}

		// Cache discovered names/classes for other screens (timetable titles, absences, ...).
		_students.update { current -> current + found }
		cachedUserId = user.id
		cachedAtMillis = System.currentTimeMillis()
		android.util.Log.i("StudentDirectory", "search '$q' -> ${found.size} students (total cached ${_students.value.size})")
		found.values.toList()
	}

	private companion object {
		const val CACHE_TTL_MILLIS = 10 * 60 * 1000L
		const val SEARCH_CAP = 100
		const val BATCH_SIZE = 6
	}
}
