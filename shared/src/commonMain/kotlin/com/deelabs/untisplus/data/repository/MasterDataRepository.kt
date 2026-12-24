package com.deelabs.untisplus.data.repository

import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.data.database.entities.SchoolYearEntity
import com.deelabs.untisplus.data.database.entities.User
import com.deelabs.untisplus.data.database.entities.UserWithData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A responsible class teacher (Klassenlehrer) from official timetable filter data. */
data class ClassTeacherRef(val id: Long, val name: String)

interface MasterDataRepository {
	val user: User?
	val userData: UserWithData?

	/** Reads the active user's school years directly, without waiting for the cached snapshot. */
	suspend fun schoolYears(): List<SchoolYearEntity>

	/** Reads the active user's holidays directly from official master data. */
	suspend fun holidays(): List<com.deelabs.untisplus.data.database.entities.HolidayEntity> = emptyList()

	/** Reads the active user's full master-data snapshot directly, without waiting for the cached flow. */
	suspend fun currentUserData(): UserWithData? = userData

	/** Waits briefly for the cached master-data flows to be populated on a fresh instance. */
	suspend fun awaitMasterData() = Unit

	val allClasses: StateFlow<List<PeriodElement>>
	val allTeachers: StateFlow<List<PeriodElement>>
	val allSubjects: StateFlow<List<PeriodElement>>
	val allRooms: StateFlow<List<PeriodElement>>
	val allStudents: StateFlow<List<PeriodElement>>
	val studentNames: StateFlow<Map<Long, String>>
		get() = MutableStateFlow(emptyMap())

	/** Class and subject ids observed in the user's personal timetable. */
	val personalClassIds: StateFlow<Set<Long>> get() = MutableStateFlow(emptySet())
	val personalSubjectIds: StateFlow<Set<Long>> get() = MutableStateFlow(emptySet())
	fun setPersonalTimetableElements(classIds: Set<Long>, subjectIds: Set<Long>) = Unit

	/** Responsible class teacher names by class id, from official `view/v1/timetable/filter`. */
	val classTeachers: StateFlow<Map<Long, List<ClassTeacherRef>>>
		get() = MutableStateFlow(emptyMap())

	/** Class id of a student, when available from official data. */
	fun classOfStudent(id: Long): Long? = null

	/** Loads official-direct student names for element search (no proxy data). */
	suspend fun loadStudents(): Result<Unit> = Result.success(Unit)

	/** On-demand official student search: id -> (shortName, fullName, className?). */
	suspend fun searchStudents(query: String): Map<Long, Triple<String, String, String?>> = emptyMap()

	/** Record students from official `getPeriodData2017.referencedStudents`. */
	suspend fun recordReferencedStudents(people: List<com.deelabs.untisplus.api.model.untis.Person>) = Unit

	/** Loads responsible class teachers from official `view/v1/timetable/filter`. */
	suspend fun loadClassTeachers(): Result<Unit> = Result.success(Unit)

	fun getShortName(id: Long, type: ElementType? = null, default: String = ELEMENT_NAME_UNKNOWN): String
	fun getShortName(periodElement: PeriodElement, default: String = ELEMENT_NAME_UNKNOWN): String

	fun getLongName(id: Long, type: ElementType, default: String = ELEMENT_NAME_UNKNOWN): String
	fun getLongName(periodElement: PeriodElement, default: String = ELEMENT_NAME_UNKNOWN): String

	fun isAllowed(id: Long, type: ElementType? = null): Boolean
	fun isAllowed(periodElement: PeriodElement): Boolean

	fun getAbsenceReasonName(id: Long): String? = null
	fun getEventReasonName(id: Long): String? = null

	companion object {
		const val ELEMENT_NAME_UNKNOWN = "?"
	}
}

class DefaultMasterDataRepository : MasterDataRepository {
	override val user: User? = null
	override val userData: UserWithData? = null

	override suspend fun schoolYears(): List<SchoolYearEntity> = emptyList()

	override val allClasses: StateFlow<List<PeriodElement>> = MutableStateFlow(emptyList())
	override val allTeachers: StateFlow<List<PeriodElement>> = MutableStateFlow(emptyList())
	override val allSubjects: StateFlow<List<PeriodElement>> = MutableStateFlow(emptyList())
	override val allRooms: StateFlow<List<PeriodElement>> = MutableStateFlow(emptyList())
	override val allStudents: StateFlow<List<PeriodElement>> = MutableStateFlow(emptyList())
	override val studentNames: StateFlow<Map<Long, String>> = MutableStateFlow(emptyMap())
	override val classTeachers: StateFlow<Map<Long, List<ClassTeacherRef>>> = MutableStateFlow(emptyMap())

	override fun getShortName(id: Long, type: ElementType?, default: String): String = "$type:$id"
	override fun getShortName(periodElement: PeriodElement, default: String) = getShortName(periodElement.id, periodElement.type, default)

	override fun getLongName(id: Long, type: ElementType, default: String): String = "$type:$id"
	override fun getLongName(periodElement: PeriodElement, default: String) = getLongName(periodElement.id, periodElement.type)

	override fun isAllowed(id: Long, type: ElementType?): Boolean = true
	override fun isAllowed(periodElement: PeriodElement): Boolean = true
}
