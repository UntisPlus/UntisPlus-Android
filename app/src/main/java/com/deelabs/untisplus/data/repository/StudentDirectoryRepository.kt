package com.deelabs.untisplus.data.repository

import com.deelabs.untisplus.api.client.StudentDirectoryRecipient
import com.deelabs.untisplus.api.model.untis.Person
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.data.database.entities.jsonRpcApiUrlString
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

/** A student known from official WebUntis endpoints, with short name, full name and class. */
data class StudentDirectoryInfo(
	val id: Long,
	val shortName: String,
	val fullName: String,
	val className: String? = null,
	/** School-configured abbreviation (Kürzel) accepted by the official search endpoint. */
	val shortCode: String? = null,
)

/**
 * Official-direct student directory for timetable element search and messenger recipients.
 *
 * Uses official `getStudents2017` JSON-RPC (short + full names and class ids for every
 * student), messenger recipient sections/groups (class names), `view/v2/messages/users`,
 * and on-demand `recipients/STUDENTS/search` queries. No proxy or third-party service.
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
		.map { names -> names.mapValues { it.value.fullName } }
		.stateIn(scope, SharingStarted.Eagerly, emptyMap())

	fun nameOf(id: Long): String? = _students.value[id]?.fullName
	fun fullNameOf(id: Long): String? = _students.value[id]?.fullName
	fun shortNameOf(id: Long): String? = _students.value[id]?.let { it.shortCode ?: it.shortName }
	fun classOf(id: Long): String? = _students.value[id]?.className

	/** Set by MasterDataRepository to resolve student class ids to class names. */
	var classNamesProvider: (() -> Map<Long, String>)? = null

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
			val classNames = classNamesProvider?.invoke().orEmpty()

			fun isPlaceholder(value: String?): Boolean =
				value.isNullOrBlank() || value.matches(Regex("Student \\d+"))

			fun putInfo(id: Long, short: String?, full: String?, className: String?, overwriteNames: Boolean = false) {
				if (id <= 0) return
				val existing = names[id]
				val resolvedFull = when {
					overwriteNames && !isPlaceholder(full) -> full!!
					!isPlaceholder(existing?.fullName) -> existing!!.fullName
					!isPlaceholder(full) -> full!!
					else -> existing?.fullName ?: short ?: id.toString()
				}
				val hasShort = !isPlaceholder(short)
				val hasExistingShort = !isPlaceholder(existing?.shortName)
				val resolvedShort = when {
					overwriteNames && hasShort -> short!!
					hasExistingShort -> existing!!.shortName
					hasShort -> short!!
					else -> resolvedFull
				}
				names[id] = StudentDirectoryInfo(
					id = id,
					shortName = resolvedShort,
					fullName = resolvedFull,
					className = className ?: existing?.className,
					shortCode = existing?.shortCode,
				)
			}

			user.userData.children.filterNotNull().forEach { child ->
				val name = listOfNotNull(child.firstName, child.lastName).filter { it.isNotBlank() }.joinToString(" ")
				if (name.isNotBlank()) putInfo(child.id, name, name, null)
			}

			val api = studentDirectoryApiFactory.create()
			val restBase = studentDirectoryApiFactory.restApiUrl()
			val token = studentDirectoryApiFactory.bearerToken()

			// Primary source: official JSON-RPC returns the entire student body with
			// official short names, first/last names and class ids.
			runCatching { api.getStudents2017(user.jsonRpcApiUrlString, user.user, user.key) }
				.onSuccess { response ->
					response.result?.students.orEmpty().forEach { student ->
						// Official Student.getDisplayTitleInverted(): lastName + " " + firstName.
						val full = listOfNotNull(student.lastName, student.firstName)
							.filter { it.isNotBlank() }.joinToString(" ")
						val short = student.name?.takeIf { it.isNotBlank() } ?: full
						val className = student.klassenIds.firstNotNullOfOrNull { classNames[it] }
						putInfo(student.id, short, full, className, overwriteNames = true)
					}
					// Publish authoritative names immediately so on-demand short-name
					// search works even while the remaining REST enrichment is running.
					_students.value = names.toSortedMap().toMap()
					val sample = response.result?.students.orEmpty().take(3)
						.joinToString("; ") { "${it.id}: short=${it.name} full=${it.lastName} ${it.firstName}" }
					android.util.Log.i("StudentDirectory", "getStudents2017 -> ${response.result?.students?.size ?: 0} students; sample: $sample")
				}
				.onFailure {
					android.util.Log.w("StudentDirectory", "getStudents2017 failed: ${it.message}")
				}

			fun addRecipient(recipient: StudentDirectoryRecipient, groupClass: String? = null) {
				val personId = recipient.personId?.takeIf { it > 0 }
				val recipientId = recipient.id?.takeIf { it > 0 }
				val id = personId ?: recipientId ?: return
				val name = recipient.displayName?.takeIf { it.isNotBlank() } ?: id.toString()
				val className = recipient.className?.takeIf { it.isNotBlank() }
					?: recipient.subtitle?.takeIf { it.isNotBlank() }
					?: groupClass
				// REST displayName is already lastName + firstName (official inverted full name);
				// the short form is firstName + lastName (Student.getDisplayName()).
				putInfo(id, invertFullName(name), name, className)
			}

			runCatching { api.getStudentRecipients(restBase, token) }
				.onSuccess { response ->
					response.persons.forEach { addRecipient(it) }
					response.sections.forEach { section ->
						section.groups.forEach { group ->
							val groupClass = group.title?.takeIf { it.isNotBlank() }
							group.personIds.filter { it > 0 }.forEach { id ->
								putInfo(id, null, null, groupClass)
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
						if (name.isNotBlank()) putInfo(id, name, name, null)
					}
				}
				.onFailure {
					android.util.Log.w("StudentDirectory", "view/v2/messages/users failed: ${it.message}")
				}

			runCatching { api.searchStudents(restBase, token, "") }
				.onSuccess { results -> results.forEach(::addRecipient) }

			android.util.Log.i("StudentDirectory", "Bootstrap loaded ${names.size} students")
			if (cachedUserId != user.id) _students.value = emptyMap()
			_students.value = names.toSortedMap().toMap()
			cachedUserId = user.id
			cachedAtMillis = now
		}
	}

	/** On-demand search with progressive refinement if the server caps a short query. */
	suspend fun searchStudents(query: String): List<StudentDirectoryInfo> = withContext(Dispatchers.IO) {
		val user = userRepository.currentUser ?: return@withContext emptyList()
		val api = studentDirectoryApiFactory.create()
		val restBase = studentDirectoryApiFactory.restApiUrl()
		val token = studentDirectoryApiFactory.bearerToken()
		val q = query.trim()
		val found = linkedMapOf<Long, StudentDirectoryInfo>()

		val first = runCatching { api.searchStudents(restBase, token, q) }.getOrDefault(emptyList())
		// A short, space-free query with few exact matches is the school's Kürzel (e.g. "esksto", "evadee").
		val kuerzel = q.takeIf { it.isNotBlank() && !it.contains(' ') && it.length <= 8 && first.size <= 3 }

		fun add(recipient: StudentDirectoryRecipient) {
			val id = recipient.personId?.takeIf { it > 0 }
				?: recipient.id?.takeIf { it > 0 }
				?: return
			val name = recipient.displayName?.takeIf { it.isNotBlank() } ?: id.toString()
			val className = recipient.className?.takeIf { it.isNotBlank() }
				?: recipient.subtitle?.takeIf { it.isNotBlank() }
			val existing = _students.value[id]
			found[id] = existing?.copy(
				className = className ?: existing.className,
				shortCode = kuerzel ?: existing.shortCode,
			) ?: StudentDirectoryInfo(id, invertFullName(name), name, className, kuerzel)
		}

		first.forEach(::add)

		val wordQueries = q.split(Regex("\\s+")).filter { it.length >= 2 && !it.equals(q, ignoreCase = true) }.distinct()
		if (wordQueries.isNotEmpty()) {
			coroutineScope {
				wordQueries.map { word -> async { runCatching { api.searchStudents(restBase, token, word) }.getOrDefault(emptyList()) } }
					.awaitAll()
			}.flatten().forEach(::add)
		}

		// Official search matches school-configured short names (e.g. "evadee", "linoth")
		// but often returns nothing for prefixes ("eva", "lin"). Refine by appending
		// letters/digits whenever a short query is capped or returns few/no results.
		if ((first.size >= SEARCH_CAP || first.size <= 5) && q.length < 4) {
			val prefixes = ('a'..'z').map { "$q$it" } + ('0'..'9').map { "$q$it" }
			var emptyBatches = 0
			prefixes.chunked(BATCH_SIZE).forEach { batch ->
				if (emptyBatches >= 4) return@forEach
				val results = coroutineScope {
					batch.map { prefix -> async { runCatching { api.searchStudents(restBase, token, prefix) }.getOrDefault(emptyList()) } }
						.awaitAll()
				}.flatten()
				results.forEach(::add)
				emptyBatches = if (results.isEmpty()) emptyBatches + 1 else 0
			}
		}

		_students.update { current -> current + found }
		cachedUserId = user.id
		cachedAtMillis = System.currentTimeMillis()
		android.util.Log.i("StudentDirectory", "search '$q' -> ${found.size} students (total cached ${_students.value.size})")
		found.values.toList()
	}

	/** Official `Student.getDisplayTitleInverted()`: lastName + " " + firstName. */
	private fun invertFullName(name: String): String {
		val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
		return if (parts.size >= 2) "${parts.last()} ${parts.dropLast(1).joinToString(" ")}" else name
	}

	/** Record official first/last names from `getPeriodData2017.referencedStudents`. */
	suspend fun addKnownStudents(people: Collection<Person>) = withContext(Dispatchers.IO) {
		if (people.isEmpty()) return@withContext
		_students.update { current ->
			val updated = current.toMutableMap()
			people.forEach { person ->
				if (person.id <= 0) return@forEach
				val short = listOfNotNull(person.firstName, person.lastName).filter { it.isNotBlank() }.joinToString(" ")
				val full = listOfNotNull(person.lastName, person.firstName).filter { it.isNotBlank() }.joinToString(" ")
				if (short.isBlank()) return@forEach
				val existing = updated[person.id]
				updated[person.id] = StudentDirectoryInfo(person.id, short, full, existing?.className, existing?.shortCode)
			}
			updated.toSortedMap().toMap()
		}
	}

	/** Local case- and whitespace-insensitive matching over official short/full names and class. */
	fun localMatches(query: String): List<StudentDirectoryInfo> {
		val q = query.trim().lowercase()
		if (q.isBlank()) return emptyList()
		val compact = q.replace(" ", "")
		return _students.value.values.filter { info ->
			info.shortName.lowercase().contains(q) || info.fullName.lowercase().contains(q) ||
				info.shortName.lowercase().replace(" ", "").contains(compact) ||
				info.fullName.lowercase().replace(" ", "").contains(compact) ||
				info.shortCode?.lowercase()?.contains(compact) == true ||
				info.className?.lowercase()?.contains(q) == true
		}
	}

	private companion object {
		const val CACHE_TTL_MILLIS = 10 * 60 * 1000L
		const val SEARCH_CAP = 100
		const val BATCH_SIZE = 6
	}
}
