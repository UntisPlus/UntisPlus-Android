package com.deelabs.untisplus.ui.pages.classregister

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deelabs.untisplus.data.repository.ClassRegisterEntry
import com.deelabs.untisplus.data.repository.ClassRegisterRepository
import com.deelabs.untisplus.data.repository.MasterDataRepository
import com.deelabs.untisplus.data.repository.StudentAbsenceEntry
import com.deelabs.untisplus.data.repository.StudentRef
import com.deelabs.untisplus.ui.navigation.AppNavigator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** A school year offered as a ready-made date range. */
data class SchoolYearOption(
	val name: String,
	val from: LocalDate,
	val to: LocalDate,
)

data class TeacherListUiState<T>(
	val from: LocalDate = LocalDate.now().minusDays(7),
	val to: LocalDate = LocalDate.now().minusDays(1),
	val searchQuery: String = "",
	val filter: String? = null,
	val selectedYear: String? = null,
	val schoolYears: List<SchoolYearOption> = emptyList(),
	val loading: Boolean = true,
	val error: String? = null,
	val warning: String? = null,
	val entries: List<T> = emptyList(),
	val studentQueryFilter: String? = null,
)

private fun SchoolYearOption.contains(date: LocalDate): Boolean =
	!date.isBefore(from) && !date.isAfter(to)

private fun LocalDate.toApiDate() = kotlinx.datetime.LocalDate.parse(toString())

private fun invalidRange(from: LocalDate, to: LocalDate): Boolean = to.isBefore(from)

private suspend fun loadSchoolYears(
	masterDataRepository: MasterDataRepository,
): List<SchoolYearOption> = runCatching { masterDataRepository.schoolYears() }
	.getOrDefault(emptyList())
	.sortedBy { it.startDate }
	.takeLast(6)
	.map {
		SchoolYearOption(
			name = it.name,
			from = LocalDate.parse(it.startDate.toString()),
			to = LocalDate.parse(it.endDate.toString()),
		)
	}

data class AbsenceFilterOption(val label: String, val value: String?)

data class AbsenceEditorState(
	val original: StudentAbsenceEntry? = null,
	val studentName: String = "",
	val studentId: Long? = null,
	val date: LocalDate = LocalDate.now(),
	val startTime: String = "08:00",
	val endTime: String = "08:45",
	val reasonId: Long? = null,
	val excuseStatusId: Long? = null,
	val text: String = "",
	val excuseText: String = "",
	val studentOfAge: Boolean = false,
	val saving: Boolean = false,
	val error: String? = null,
)

class StudentAbsencesViewModel constructor(
	private val repository: ClassRegisterRepository,
	private val masterDataRepository: MasterDataRepository,
	private val navigator: AppNavigator,
) : ViewModel() {
	private val _state = MutableStateFlow(TeacherListUiState<StudentAbsenceEntry>())
	val state: StateFlow<TeacherListUiState<StudentAbsenceEntry>> = _state

	private val _meta = MutableStateFlow<com.deelabs.untisplus.api.model.untis.saa.SaaMetaDataDto?>(null)
	val meta: StateFlow<com.deelabs.untisplus.api.model.untis.saa.SaaMetaDataDto?> = _meta

	private val _classFilter = MutableStateFlow<Long?>(null)
	val classFilter: StateFlow<Long?> = _classFilter
	private val _excuseFilter = MutableStateFlow<String?>(null)
	val excuseFilter: StateFlow<String?> = _excuseFilter

	private val _editor = MutableStateFlow<AbsenceEditorState?>(null)
	val editor: StateFlow<AbsenceEditorState?> = _editor

	private val _students = MutableStateFlow<List<StudentRef>>(emptyList())
	val students: StateFlow<List<StudentRef>> = _students

	init {
		viewModelScope.launch {
			val years = loadSchoolYears(masterDataRepository)
			val current = years.firstOrNull { it.contains(LocalDate.now()) }
			_state.update { state ->
				if (current != null) {
					state.copy(
						schoolYears = years,
						selectedYear = current.name,
						from = current.from,
						to = current.to,
					)
				} else state.copy(schoolYears = years)
			}
			reload()
		}
	}

	fun reload() = viewModelScope.launch {
		val current = _state.value
		if (invalidRange(current.from, current.to)) {
			_state.update { it.copy(loading = false, entries = emptyList(), error = INVALID_RANGE) }
			return@launch
		}
		_state.update { it.copy(loading = true, error = null, warning = null, studentQueryFilter = null) }
		val query = current.searchQuery.trim()
		val selectedStudentId = resolveStudentId(query, current.entries, _students.value)
		repository.loadAbsences(
			from = current.from.toApiDate(),
			to = current.to.toApiDate(),
			dateRangeType = current.selectedYear?.let { "SCHOOL_YEAR" },
			studentId = selectedStudentId,
			classId = _classFilter.value,
			excuseStatusType = _excuseFilter.value,
		)
			.onSuccess { result ->
				_meta.value = result.meta ?: _meta.value
				_students.value = (result.students + _students.value + result.entries.mapNotNull { entry ->
					entry.studentId?.let { StudentRef(it, entry.studentName.ifBlank { it.toString() }) }
				}).distinctBy { it.id }.sortedBy { it.name }
				val resolved = if (selectedStudentId != null) selectedStudentId else resolveStudentId(query, result.entries, _students.value)
				_state.update {
					it.copy(
						loading = false,
						entries = result.entries,
						warning = result.warning,
						studentQueryFilter = query.takeIf { q -> q.isNotBlank() && resolved == null },
					)
				}
			}
			.onFailure { error -> _state.update { it.copy(loading = false, error = error.message ?: UNKNOWN) } }
	}

	private fun resolveStudentId(query: String, entries: List<StudentAbsenceEntry>, students: List<StudentRef>): Long? {
		if (query.isBlank()) return null
		val exact = students.firstOrNull { it.name.equals(query, ignoreCase = true) }?.id
			?: entries.firstOrNull { it.studentName.equals(query, ignoreCase = true) }?.studentId
		if (exact != null) return exact
		val matches = (students.map { it.id to it.name } + entries.mapNotNull { e -> e.studentId?.let { it to e.studentName } })
			.filter { (_, name) -> name.contains(query, ignoreCase = true) }
			.map { (id, _) -> id }.distinct()
		return matches.singleOrNull()
	}

	fun selectEditorStudent(student: StudentRef) {
		_editor.update { it?.copy(studentId = student.id, studentName = student.name) }
	}

	fun setSearchQuery(query: String) = _state.update { it.copy(searchQuery = query) }
	fun applySearch() = reload()

	fun setExcuseFilter(filter: String?) {
		_excuseFilter.value = filter
		reload()
	}

	fun setClassFilter(classId: Long?) {
		_classFilter.value = classId
		reload()
	}

	fun selectYear(name: String?) {
		val year = _state.value.schoolYears.firstOrNull { it.name == name }
		_state.update {
			it.copy(
				selectedYear = if (year != null) name else null,
				from = year?.from ?: it.from,
				to = year?.to ?: it.to,
			)
		}
		reload()
	}

	fun setFrom(date: LocalDate) { _state.update { it.copy(from = date, selectedYear = null) }; reload() }
	fun setTo(date: LocalDate) { _state.update { it.copy(to = date, selectedYear = null) }; reload() }

	fun startCreate() {
		val m = _meta.value
		_editor.value = AbsenceEditorState(
			reasonId = m?.defaultReasonId,
			excuseStatusId = m?.defaultExcuseStatusId,
			startTime = "08:00",
			endTime = "08:45",
		)
	}

	fun startEdit(entry: StudentAbsenceEntry) {
		_editor.value = AbsenceEditorState(
			original = entry,
			studentName = entry.studentName,
			studentId = entry.studentId,
			date = runCatching { LocalDate.parse(entry.date) }.getOrDefault(LocalDate.now()),
			startTime = entry.startDateTime?.substringAfter('T', "08:00")?.take(5) ?: "08:00",
			endTime = entry.endDateTime?.substringAfter('T', "08:45")?.take(5) ?: "08:45",
			reasonId = entry.reasonId,
			excuseStatusId = entry.excuseStatusId,
			text = entry.text.substringBefore(" · ").ifBlank { "" },
			excuseText = if (entry.text.contains(" · ")) entry.text.substringAfter(" · ") else "",
			studentOfAge = entry.studentOfAge,
		)
	}

	fun dismissEditor() { if (_editor.value?.saving != true) _editor.value = null }

	fun updateEditor(transform: (AbsenceEditorState) -> AbsenceEditorState) {
		_editor.update { it?.let(transform) }
	}

	fun saveEditor() = viewModelScope.launch {
		val e = _editor.value ?: return@launch
		val studentId = e.studentId
			?: _students.value.firstOrNull { it.name.equals(e.studentName.trim(), ignoreCase = true) }?.id
			?: return@launch _editor.update { it?.copy(error = "Select a student from the list") }
		val excuseStatusId = e.excuseStatusId ?: _meta.value?.defaultExcuseStatusId ?: return@launch _editor.update { it?.copy(error = "Select an excuse status") }
		val start = "${e.date}T${e.startTime}:00"
		val end = "${e.date}T${e.endTime}:00"
		_editor.update { it?.copy(saving = true, error = null) }
		val request = com.deelabs.untisplus.api.model.untis.saa.SubmitSaaAbsenceRequestDto(
			itemToSave = com.deelabs.untisplus.api.model.untis.saa.SubmitSaaAbsenceDto(
				id = e.original?.id ?: 0L,
				duration = com.deelabs.untisplus.api.model.untis.saa.SaaDateRangeDto(start = start, end = end),
				excuseText = e.excuseText,
				reasonId = e.reasonId,
				excuseStatusId = excuseStatusId,
				studentId = studentId,
				text = e.text,
				studentOfAge = e.studentOfAge,
			)
		)
		repository.createOrUpdateAbsence(request)
			.onSuccess { _editor.value = null; reload() }
			.onFailure { err -> _editor.update { it?.copy(saving = false, error = err.message ?: UNKNOWN) } }
	}

	fun delete(entry: StudentAbsenceEntry) = viewModelScope.launch {
		_state.update { it.copy(error = null) }
		repository.deleteAbsence(entry.id)
			.onSuccess { reload() }
			.onFailure { err -> _state.update { it.copy(error = err.message ?: UNKNOWN) } }
	}

	fun goBack() = navigator.popBackStack()

	private companion object {
		const val INVALID_RANGE = "End date must be on or after the start date."
		const val UNKNOWN = "Unknown error"
	}
}

class ClassRegisterViewModel constructor(
	private val repository: ClassRegisterRepository,
	private val masterDataRepository: MasterDataRepository,
	private val navigator: AppNavigator,
) : ViewModel() {
	private val _state = MutableStateFlow(TeacherListUiState<ClassRegisterEntry>())
	val state: StateFlow<TeacherListUiState<ClassRegisterEntry>> = _state

	init {
		viewModelScope.launch {
			val years = loadSchoolYears(masterDataRepository)
			val current = years.firstOrNull { it.contains(LocalDate.now()) }
			_state.update { state ->
				if (current != null) {
					state.copy(
						schoolYears = years,
						selectedYear = current.name,
						from = current.from,
						to = current.to,
					)
				} else state.copy(schoolYears = years)
			}
			reload()
		}
	}

	fun reload() = viewModelScope.launch {
		val current = _state.value
		if (invalidRange(current.from, current.to)) {
			_state.update { it.copy(loading = false, entries = emptyList(), error = INVALID_RANGE) }
			return@launch
		}
		_state.update { it.copy(loading = true, error = null, warning = null) }
		repository.loadEvents(current.from.toApiDate(), current.to.toApiDate())
			.onSuccess { result -> _state.update { it.copy(loading = false, entries = result.entries, warning = result.warning) } }
			.onFailure { error -> _state.update { it.copy(loading = false, error = error.message ?: UNKNOWN) } }
	}

	fun setSearchQuery(query: String) = _state.update { it.copy(searchQuery = query) }

	fun setFilter(filter: String?) = _state.update { it.copy(filter = filter) }

	fun selectYear(name: String?) {
		val year = _state.value.schoolYears.firstOrNull { it.name == name }
		_state.update {
			it.copy(
				selectedYear = if (year != null) name else null,
				from = year?.from ?: it.from,
				to = year?.to ?: it.to,
			)
		}
		reload()
	}

	fun setFrom(date: LocalDate) {
		_state.update { it.copy(from = date, selectedYear = null) }
		reload()
	}

	fun setTo(date: LocalDate) {
		_state.update { it.copy(to = date, selectedYear = null) }
		reload()
	}

	fun goBack() = navigator.popBackStack()

	private companion object {
		const val INVALID_RANGE = "End date must be on or after the start date."
		const val UNKNOWN = "Unknown error"
	}
}
