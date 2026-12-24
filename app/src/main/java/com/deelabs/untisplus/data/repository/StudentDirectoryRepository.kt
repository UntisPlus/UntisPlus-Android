package com.deelabs.untisplus.data.repository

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
import kotlinx.coroutines.withContext

/** A student known from official WebUntis endpoints, with class name when provided. */
data class StudentDirectoryInfo(
	val name: String,
	val className: String? = null,
)

/**
 * Official-direct student directory for timetable element search and messenger recipients.
 *
 * Merges the official WebUntis messenger recipient sections/groups (which include class
 * names), `view/v2/messages/users`, and paged `recipients/STUDENTS/search` queries so every
 * student is found even when the sections response is capped. Guardian accounts also include
 * their own children from `getUserData`. No proxy or third-party service is used.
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
				if (child.id > 0 && name.isNotBlank()) names[child.id] = StudentDirectoryInfo(name)
			}

			val api = studentDirectoryApiFactory.create()
			val restBase = studentDirectoryApiFactory.restApiUrl()
			val token = studentDirectoryApiFactory.bearerToken()

			fun addRecipient(recipient: com.deelabs.untisplus.api.client.StudentDirectoryRecipient, groupClass: String? = null) {
				val personId = recipient.personId?.takeIf { it > 0 }
				val recipientId = recipient.id?.takeIf { it > 0 }
				val id = personId ?: recipientId ?: return
				val name = recipient.displayName?.takeIf { it.isNotBlank() }
					?: recipient.className?.takeIf { it.isNotBlank() }
					?: id.toString()
				val className = recipient.className?.takeIf { it.isNotBlank() }
					?: recipient.subtitle?.takeIf { it.isNotBlank() }
					?: groupClass
				val info = StudentDirectoryInfo(name, className)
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
								names.putIfAbsent(id, StudentDirectoryInfo("Student $id", groupClass))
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
						names.putIfAbsent(id, StudentDirectoryInfo(name.ifBlank { id.toString() }))
					}
					android.util.Log.i("StudentDirectory", "view/v2/messages/users -> ${users.size} users")
				}
				.onFailure {
					android.util.Log.w("StudentDirectory", "view/v2/messages/users failed: ${it.message}")
				}

			// Search endpoint is capped per query (recipientSearchMaxResult), so use
			// progressively longer prefixes to cover the whole school directory.
			val queries = buildList {
				add("")
				addAll(('a'..'z').map { it.toString() })
				addAll(('0'..'9').map { it.toString() })
				for (first in 'a'..'z') {
					for (second in 'a'..'z') add("$first$second")
				}
			}
			var requests = 0
			var emptyStreak = 0
			queries.chunked(BATCH_SIZE).forEach { batch ->
				if (requests >= MAX_SEARCH_REQUESTS || emptyStreak >= STOP_AFTER_EMPTY) return@forEach
				val newInBatch = coroutineScope {
					batch.map { query ->
						async {
							requests++
							runCatching { api.searchStudents(restBase, token, query) }
								.getOrElse { emptyList() }
						}
					}.awaitAll().sumOf { results ->
						val before = names.size
						results.forEach { addRecipient(it) }
						names.size - before
					}
				}
				emptyStreak = if (newInBatch == 0) emptyStreak + batch.size else 0
			}

			android.util.Log.i("StudentDirectory", "Loaded ${names.size} students total from official endpoints ($requests search requests)")
			if (cachedUserId != user.id) _students.value = emptyMap()
			_students.value = names.toSortedMap().toMap()
			cachedUserId = user.id
			cachedAtMillis = now
		}
	}

	private companion object {
		const val CACHE_TTL_MILLIS = 10 * 60 * 1000L
		const val MAX_STUDENTS = 5000
		const val MAX_SEARCH_REQUESTS = 750
		const val STOP_AFTER_EMPTY = 120
		const val BATCH_SIZE = 6
	}
}
