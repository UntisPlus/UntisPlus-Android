package com.deelabs.untisplus.data.repository

import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.modules.StudentDirectoryApiFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/**
 * Official-direct student directory for timetable element search.
 *
 * Uses the official WebUntis messenger recipient search
 * `GET view/v1/messages/recipients/STUDENTS/search?searchText=...`, which is
 * the same endpoint Untis Mobile uses to list/search students. Guardian accounts
 * also include their own children from `getUserData`. No class-register or
 * absence records are mined, and no proxy/third-party service is used.
 */
class StudentDirectoryRepository(
	private val userRepository: UserRepository,
	private val studentDirectoryApiFactory: StudentDirectoryApiFactory,
) {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
	private val _students = MutableStateFlow<Map<Long, String>>(emptyMap())
	val allStudents: StateFlow<List<PeriodElement>> = _students
		.map { names -> names.keys.sorted().map { PeriodElement(ElementType.STUDENT, it) } }
		.stateIn(scope, SharingStarted.Eagerly, emptyList())
	val studentNames: StateFlow<Map<Long, String>> = _students

	fun nameOf(id: Long): String? = _students.value[id]

	private var cachedUserId: Long? = null
	private var cachedAtMillis: Long = 0L

	suspend fun loadStudents(force: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
		runCatching {
			val user = userRepository.currentUser ?: return@runCatching
			val now = System.currentTimeMillis()
			if (!force && cachedUserId == user.id && now - cachedAtMillis < CACHE_TTL_MILLIS && _students.value.isNotEmpty()) {
				return@runCatching
			}

			val names = linkedMapOf<Long, String>()
			user.userData.children.filterNotNull().forEach { child ->
				val name = listOfNotNull(child.firstName, child.lastName).filter { it.isNotBlank() }.joinToString(" ")
				if (child.id > 0 && name.isNotBlank()) names[child.id] = name
			}

			val api = studentDirectoryApiFactory.create()
			val restBase = studentDirectoryApiFactory.restApiUrl()
			val token = studentDirectoryApiFactory.bearerToken()

			fun addRecipients(recipients: List<com.deelabs.untisplus.api.client.StudentDirectoryRecipient>) {
				recipients.forEach { recipient ->
					val personId = recipient.personId?.takeIf { it > 0 }
					val recipientId = recipient.id?.takeIf { it > 0 }
					val id = personId ?: recipientId ?: return@forEach
					val name = recipient.displayName?.takeIf { it.isNotBlank() }
						?: recipient.className?.takeIf { it.isNotBlank() }
						?: id.toString()
					names.putIfAbsent(id, name)
					if (recipientId != null && recipientId != id) names.putIfAbsent(recipientId, name)
				}
			}

			runCatching { api.getStudentRecipients(restBase, token) }
				.onSuccess { addRecipients(it.persons) }
				.onFailure {
					android.util.Log.w("StudentDirectory", "view/v1/messages/recipients/STUDENTS failed: ${it.message}")
				}

			// Supplements the full list with search results where permitted; single
			// letters cover servers that require a minimum search length.
			if (names.isEmpty()) {
				val queries = listOf("") + ('a'..'z').map { it.toString() }
				for (query in queries) {
					runCatching { api.searchStudents(restBase, token, query) }
						.onSuccess { addRecipients(it) }
						.onFailure {
							android.util.Log.w("StudentDirectory", "recipients/STUDENTS/search '$query' failed: ${it.message}")
						}
					if (names.size >= MAX_STUDENTS) break
				}
			}

			android.util.Log.i("StudentDirectory", "Loaded ${names.size} students from official messenger recipients")
			if (cachedUserId != user.id) _students.value = emptyMap()
			_students.value = names.toSortedMap().toMap()
			cachedUserId = user.id
			cachedAtMillis = now
		}
	}

	private companion object {
		const val CACHE_TTL_MILLIS = 10 * 60 * 1000L
		const val MAX_STUDENTS = 3000
	}
}
