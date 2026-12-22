package com.deelabs.untisplus.data.repository

import com.deelabs.untisplus.api.client.ClassRegApi
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.saa.SaaDataRequestDto
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.data.database.entities.UserDao
import com.deelabs.untisplus.data.database.entities.jsonRpcApiUrlString
import com.deelabs.untisplus.modules.SaaApiFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

/**
 * Official-direct student directory for timetable element search.
 *
 * The official JSON-RPC master data contains no student list, so students are
 * derived from official `getClassregData2017` referencedStudents, official SAA
 * absences, and the user's own children (guardian accounts). Nothing is fetched
 * from the UntisPlus proxy or any third-party service.
 */
class StudentDirectoryRepository(
	private val userRepository: UserRepository,
	private val userDao: UserDao,
	private val classRegApi: ClassRegApi,
	private val saaApiFactory: SaaApiFactory,
) {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
	private val _students = MutableStateFlow<Map<Long, String>>(emptyMap())
	private val _studentClasses = MutableStateFlow<Map<Long, Long>>(emptyMap())
	val allStudents: StateFlow<List<PeriodElement>> = _students
		.map { names -> names.keys.sorted().map { PeriodElement(ElementType.STUDENT, it) } }
		.stateIn(scope, SharingStarted.Eagerly, emptyList())

	fun nameOf(id: Long): String? = _students.value[id]

	/** Class id of a student, from official `getClassregData2017.referencedStudents`. */
	fun classOf(id: Long): Long? = _studentClasses.value[id]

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
			val classes = linkedMapOf<Long, Long>()
			user.userData.children.filterNotNull().forEach { child ->
				val name = listOfNotNull(child.firstName, child.lastName).filter { it.isNotBlank() }.joinToString(" ")
				if (child.id > 0 && name.isNotBlank()) names[child.id] = name
			}

			val userWithData = userDao.getByIdWithData(user.id)
			val classIds = buildList {
				addAll(user.userData.klassenIds)
				runCatching { saaApiFactory.create().getMeta(saaApiFactory.restApiUrl(), saaApiFactory.bearerToken()).classes }
					.getOrDefault(emptyList()).forEach { add(it.id) }
				userWithData?.klassen?.forEach { add(it.id) }
			}.filter { it > 0 }.distinct().take(MAX_CLASSES)

			val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
			val schoolYear = userWithData?.schoolYears?.firstOrNull { today in it.startDate..it.endDate }
			val from = schoolYear?.startDate ?: today.minus(180, DateTimeUnit.DAY)
			val to = schoolYear?.endDate ?: today

			var calls = 0
			var cursor = from
			while (cursor <= to && calls < MAX_CALLS) {
				val end = minOf(cursor.plus(CHUNK_DAYS, DateTimeUnit.DAY).minus(1, DateTimeUnit.DAY), to)
				for (classId in classIds) {
					if (calls >= MAX_CALLS) break
					calls++
					runCatching {
						classRegApi.getClassregData(
							apiUrl = user.jsonRpcApiUrlString,
							klasseId = classId,
							startDate = cursor,
							endDate = end,
							user = user.user,
							key = user.key,
						)
					}.getOrNull()?.referencedStudents?.forEach { student ->
						if (student.id > 0) {
							val name = listOfNotNull(student.firstName, student.lastName).filter { it.isNotBlank() }.joinToString(" ")
							names.putIfAbsent(student.id, name.ifBlank { student.id.toString() })
							if (student.klasseId > 0) classes.putIfAbsent(student.id, student.klasseId)
						}
					}
				}
				cursor = end.plus(1, DateTimeUnit.DAY)
			}

			runCatching {
				val api = saaApiFactory.create()
				api.getAbsences(
					restApiUrl = saaApiFactory.restApiUrl(),
					bearerToken = saaApiFactory.bearerToken(),
					request = SaaDataRequestDto(
						dateRangeType = "SCHOOL_YEAR",
					),
				)
			}.getOrNull()?.absences?.forEach { absence ->
				val id = absence.student?.id?.takeIf { it > 0 } ?: return@forEach
				val name = absence.student?.name?.takeIf { it.isNotBlank() } ?: id.toString()
				names.putIfAbsent(id, name)
			}

			if (cachedUserId != user.id) {
				_students.value = emptyMap()
				_studentClasses.value = emptyMap()
			}
			_students.value = names.toSortedMap().toMap()
			_studentClasses.value = classes.toMap()
			cachedUserId = user.id
			cachedAtMillis = now
		}
	}

	private companion object {
		const val CACHE_TTL_MILLIS = 10 * 60 * 1000L
		const val CHUNK_DAYS = 180
		const val MAX_CLASSES = 12
		const val MAX_CALLS = 48
	}
}
