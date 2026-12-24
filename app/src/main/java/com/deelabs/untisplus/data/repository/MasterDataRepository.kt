package com.deelabs.untisplus.data.repository

import androidx.compose.runtime.compositionLocalOf
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.data.database.entities.ElementEntity
import com.deelabs.untisplus.data.database.entities.KlasseEntity
import com.deelabs.untisplus.data.database.entities.RoomEntity
import com.deelabs.untisplus.data.database.entities.SchoolYearEntity
import com.deelabs.untisplus.data.database.entities.SubjectEntity
import com.deelabs.untisplus.data.database.entities.TeacherEntity
import com.deelabs.untisplus.data.database.entities.User
import com.deelabs.untisplus.data.database.entities.UserDao
import com.deelabs.untisplus.data.database.entities.UserWithData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class UntisMasterDataRepository constructor(
	private val userDao: UserDao,
	private val userRepository: UserRepository,
	private val studentDirectoryRepository: StudentDirectoryRepository? = null,
	private val timetableFilterApiFactory: com.deelabs.untisplus.modules.TimetableFilterApiFactory? = null,
) : MasterDataRepository {
	private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO);
	init {
		studentDirectoryRepository?.classNamesProvider = {
			_userData.value?.klassen.orEmpty().associate { it.id to it.name }
		}
	}
	private val classTeachersMutex = kotlinx.coroutines.sync.Mutex()
	private var classTeachersLoadedFor: Long? = null

	override val user: User?
		get() = (userRepository.userState.value as? UserRepository.UserState.User)?.user

	private val _userData = MutableStateFlow<UserWithData?>(null)
	override val userData: UserWithData?
		get() = _userData.value

	override suspend fun schoolYears(): List<SchoolYearEntity> = withContext(Dispatchers.IO) {
		val userId = (userRepository.userState.value as? UserRepository.UserState.User)?.user?.id
			?: return@withContext emptyList()
		userDao.getByIdWithData(userId)?.schoolYears.orEmpty()
	}

	override suspend fun holidays(): List<com.deelabs.untisplus.data.database.entities.HolidayEntity> = withContext(Dispatchers.IO) {
		currentUserData()?.holidays.orEmpty()
	}

	override suspend fun currentUserData(): UserWithData? = withContext(Dispatchers.IO) {
		val userId = (userRepository.userState.value as? UserRepository.UserState.User)?.user?.id
			?: return@withContext null
		userDao.getByIdWithData(userId)
	}

	override suspend fun awaitMasterData() {
		for (attempt in 0..20) {
			if (_userData.value != null) return
			kotlinx.coroutines.delay(50)
		}
	}

	private val _personalClassIds = MutableStateFlow<Set<Long>>(emptySet())
	private val _personalSubjectIds = MutableStateFlow<Set<Long>>(emptySet())
	override val personalClassIds: StateFlow<Set<Long>> = _personalClassIds
	override val personalSubjectIds: StateFlow<Set<Long>> = _personalSubjectIds

	override fun setPersonalTimetableElements(classIds: Set<Long>, subjectIds: Set<Long>) {
		_personalClassIds.update { it + classIds }
		_personalSubjectIds.update { it + subjectIds }
	}

	private val _allClasses = MutableStateFlow<Map<Long, KlasseEntity>>(emptyMap())
	override val allClasses: StateFlow<List<PeriodElement>> = _allClasses.mapToPeriodElements(scope, ElementType.CLASS)

	private val _allTeachers = MutableStateFlow<Map<Long, TeacherEntity>>(emptyMap())
	override val allTeachers: StateFlow<List<PeriodElement>> = _allTeachers.mapToPeriodElements(scope, ElementType.TEACHER)

	private val _allSubjects = MutableStateFlow<Map<Long, SubjectEntity>>(emptyMap())
	override val allSubjects: StateFlow<List<PeriodElement>> = _allSubjects.mapToPeriodElements(scope, ElementType.SUBJECT)

	private val _allRooms = MutableStateFlow<Map<Long, RoomEntity>>(emptyMap())
	override val allRooms: StateFlow<List<PeriodElement>> = _allRooms.mapToPeriodElements(scope, ElementType.ROOM)

	override val allStudents: StateFlow<List<PeriodElement>>
		get() = if (isStudentLike) MutableStateFlow(emptyList())
		else studentDirectoryRepository?.allStudents ?: MutableStateFlow(emptyList())

	override val studentNames: StateFlow<Map<Long, String>>
		get() = if (isStudentLike) MutableStateFlow(emptyMap())
		else studentDirectoryRepository?.studentNames ?: MutableStateFlow(emptyMap())

	override fun classOfStudent(id: Long): Long? =
		userData?.user?.userData?.klassenIds?.firstOrNull { it > 0 }
			?.takeIf { userData?.user?.userData?.elemId == id }

	private val _classTeachers = MutableStateFlow<Map<Long, List<ClassTeacherRef>>>(emptyMap())
	override val classTeachers: StateFlow<Map<Long, List<ClassTeacherRef>>> = _classTeachers

	private val isStudentLike: Boolean
		get() = when (_userData.value?.user?.userData?.elemType) {
			ElementType.STUDENT, ElementType.PARENT, ElementType.LEGAL_GUARDIAN, ElementType.APPRENTICE_REPRESENTATIVE -> true
			else -> false
		}

	override suspend fun loadStudents(): Result<Unit> =
		if (isStudentLike) Result.success(Unit)
		else studentDirectoryRepository?.loadStudents() ?: Result.success(Unit)

	override suspend fun recordReferencedStudents(people: List<com.deelabs.untisplus.api.model.untis.Person>) {
		studentDirectoryRepository?.addKnownStudents(people)
	}

	override suspend fun searchStudents(query: String): Map<Long, Triple<String, String, String?>> {
		if (isStudentLike || query.isBlank()) return emptyMap()
		val repo = studentDirectoryRepository ?: return emptyMap()
		val local = repo.localMatches(query)
		val remote = runCatching { repo.searchStudents(query) }.getOrDefault(emptyList())
		return (local + remote).associate { it.id to Triple(it.shortName, it.fullName, it.className) }
	}

	override suspend fun loadClassTeachers(): Result<Unit> {
		val factory = timetableFilterApiFactory ?: return Result.success(Unit)
		val currentUserId = user?.id ?: return Result.success(Unit)
		return classTeachersMutex.withLock {
			if (classTeachersLoadedFor == currentUserId) return@withLock Result.success(Unit)
			runCatching {
				val response = factory.create().getTimetableFilter(factory.restApiUrl(), factory.bearerToken())
				fun toRef(ref: com.deelabs.untisplus.api.model.response.TimetableMasterDataRefDto?): ClassTeacherRef? {
					val id = ref?.id?.takeIf { it > 0 } ?: return null
					val name = ref.displayName?.takeIf { it.isNotBlank() }
						?: ref.longName?.takeIf { it.isNotBlank() }
						?: ref.shortName?.takeIf { it.isNotBlank() }
						?: getShortName(id, ElementType.TEACHER, "").takeIf { it.isNotBlank() }
						?: id.toString()
					return ClassTeacherRef(id, name)
				}
				val mapped = response.classes.mapNotNull { entry ->
					val classId = entry.`class`?.id?.takeIf { it > 0 } ?: return@mapNotNull null
					val teachers = listOfNotNull(toRef(entry.classTeacher1), toRef(entry.classTeacher2))
						.distinctBy { it.id }
					classId to teachers
				}.toMap()
				_classTeachers.value = mapped
				classTeachersLoadedFor = currentUserId
				android.util.Log.i("MasterDataRepository", "Loaded ${mapped.size} class-teacher entries from view/v1/timetable/filter")
				Unit
			}.onFailure {
				android.util.Log.w("MasterDataRepository", "Failed to load class teachers from view/v1/timetable/filter", it)
			}
		}
	}

	init {
		scope.launch {
			userRepository.userState.collectLatest { userState ->
				_classTeachers.value = emptyMap()
				classTeachersLoadedFor = null
				(userState as? UserRepository.UserState.User)?.user?.let { user ->
					userDao.getByIdWithDataFlow(user.id).collectLatest { userData ->
						_userData.value = userData
						_allClasses.value = userData?.let { prepareElements(it.klassen) } ?: emptyMap()
						_allTeachers.value = userData?.let { prepareElements(it.teachers) } ?: emptyMap()
						_allSubjects.value = userData?.let { prepareElements(it.subjects) } ?: emptyMap()
						_allRooms.value = userData?.let { prepareElements(it.rooms) } ?: emptyMap()
					}
				} ?: run {
					_userData.value = null
					_allClasses.value = emptyMap()
					_allTeachers.value = emptyMap()
					_allSubjects.value = emptyMap()
					_allRooms.value = emptyMap()
				}
			}
		}
	}

	private fun <T : ElementEntity> prepareElements(elements: List<T>) =
		elements.filter { it.active }.sortedBy { it.name }.associateBy { it.id }

	override fun getShortName(id: Long, type: ElementType?, default: String): String =
		(type?.takeIf { it == ElementType.STUDENT }?.let { studentDirectoryRepository?.shortNameOf(id) })
			?: ElementDisplayName.shortName(id, type, _userData.value)
			?: default

	override fun getShortName(periodElement: PeriodElement, default: String) =
		getShortName(periodElement.id, periodElement.type, default)

	override fun getLongName(id: Long, type: ElementType, default: String): String =
		ElementDisplayName.longName(id, type, _userData.value)
			?: (type.takeIf { it == ElementType.STUDENT }?.let { studentDirectoryRepository?.fullNameOf(id) })
			?: default

	override fun getLongName(periodElement: PeriodElement, default: String) =
		getLongName(periodElement.id, periodElement.type, default)

	override fun isAllowed(id: Long, type: ElementType?): Boolean {
		return when (type) {
			ElementType.CLASS -> _allClasses.value[id]?.displayable
			ElementType.TEACHER -> _allTeachers.value[id]?.displayAllowed
			ElementType.SUBJECT -> _allSubjects.value[id]?.displayAllowed
			ElementType.ROOM -> _allRooms.value[id]?.displayAllowed
			ElementType.STUDENT -> !isStudentLike && (studentDirectoryRepository?.nameOf(id) != null
				|| _userData.value?.user?.userData?.children?.any { it?.id == id } == true)
			else -> null
		} ?: false
	}

	override fun isAllowed(periodElement: PeriodElement) = isAllowed(periodElement.id, periodElement.type)

	override fun getAbsenceReasonName(id: Long): String? =
		userData?.absenceReasons?.firstOrNull { it.id == id }?.longName?.takeIf { it.isNotBlank() }
			?: userData?.absenceReasons?.firstOrNull { it.id == id }?.name?.takeIf { it.isNotBlank() }

	override fun getEventReasonName(id: Long): String? =
		userData?.eventReasons?.firstOrNull { it.id == id }?.longName?.takeIf { it.isNotBlank() }
			?: userData?.eventReasons?.firstOrNull { it.id == id }?.name?.takeIf { it.isNotBlank() }
}

private fun <T : ElementEntity> StateFlow<Map<Long, T>>.mapToPeriodElements(scope: CoroutineScope, type: ElementType): StateFlow<List<PeriodElement>> {
	return this.map { it.values.map { PeriodElement(type, it.id) }}.stateIn(
		scope = scope,
		started = SharingStarted.Eagerly,
		initialValue = emptyList()
	)
}

val LocalMasterDataRepository = compositionLocalOf<MasterDataRepository> { DefaultMasterDataRepository() }
