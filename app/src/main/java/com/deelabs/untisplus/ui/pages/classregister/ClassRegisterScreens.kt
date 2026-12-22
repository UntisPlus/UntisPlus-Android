package com.deelabs.untisplus.ui.pages.classregister

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deelabs.untisplus.R
import com.deelabs.untisplus.data.repository.ClassRegisterEntry
import com.deelabs.untisplus.data.repository.StudentAbsenceEntry
import com.deelabs.untisplus.data.repository.StudentRef
import com.deelabs.untisplus.ui.common.AppScaffold
import com.deelabs.untisplus.ui.dialogs.DatePickerDialog
import com.deelabs.untisplus.ui.functional.bottomInsets
import org.koin.androidx.compose.koinViewModel
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentAbsences(
	viewModel: StudentAbsencesViewModel = koinViewModel()
) {
	val state by viewModel.state.collectAsStateWithLifecycle()
	val meta by viewModel.meta.collectAsStateWithLifecycle()
	val classFilter by viewModel.classFilter.collectAsStateWithLifecycle()
	val excuseFilter by viewModel.excuseFilter.collectAsStateWithLifecycle()
	val editor by viewModel.editor.collectAsStateWithLifecycle()
	val students by viewModel.students.collectAsStateWithLifecycle()
	val visibleEntries = remember(state.entries, state.studentQueryFilter) {
		val filter = state.studentQueryFilter
		if (filter == null) state.entries else state.entries.filter { it.studentName.contains(filter, ignoreCase = true) }
	}

	val allLabel = stringResource(R.string.class_register_all)
	val classOptions = remember(meta, allLabel) {
		buildList {
			add(null as Long? to allLabel)
			meta?.classes.orEmpty().forEach { add(it.id to it.name.ifBlank { it.id.toString() }) }
		}
	}
	val excuseOptions = remember(allLabel) {
		listOf(
			null to allLabel,
			"OPEN" to "Open",
			"NOT_EXCUSED" to "Not excused",
			"EXCUSED" to "Excused",
		)
	}

	AppScaffold(
		modifier = Modifier.bottomInsets(),
		topBar = {
			CenterAlignedTopAppBar(
				title = { Text(stringResource(R.string.activity_title_student_absences)) },
				navigationIcon = {
					IconButton(onClick = viewModel::goBack) {
						Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.all_back))
					}
				},
				actions = {
					IconButton(onClick = viewModel::startCreate) {
						Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.saa_add_absence))
					}
				}
			)
		},
	) { innerPadding ->
		Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
			RangeAndYearRow(
				state = state,
				onFrom = viewModel::setFrom,
				onTo = viewModel::setTo,
				onSelectYear = viewModel::selectYear,
			)

			Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				OutlinedTextField(
					value = state.searchQuery,
					onValueChange = viewModel::setSearchQuery,
					label = { Text(stringResource(R.string.saa_search_student)) },
					singleLine = true,
					modifier = Modifier.weight(1f),
				)
				Button(onClick = viewModel::applySearch, modifier = Modifier.align(Alignment.CenterVertically)) {
					Text(stringResource(R.string.class_register_search))
				}
			}

			Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				excuseOptions.forEach { (value, label) ->
					FilterChip(selected = excuseFilter == value, onClick = { viewModel.setExcuseFilter(value) }, label = { Text(label) })
				}
			}
			if (classOptions.size > 1) {
				Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					classOptions.forEach { (id, label) ->
						FilterChip(selected = classFilter == id, onClick = { viewModel.setClassFilter(id) }, label = { Text(label) })
					}
				}
			}

			state.warning?.takeIf { it.isNotBlank() }?.let {
				Text(it, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
			}

			when {
				state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
				state.error != null -> Column(Modifier.padding(16.dp)) {
					Text(stringResource(R.string.class_register_error, state.error.orEmpty()))
					Button(onClick = viewModel::reload) { Text(stringResource(R.string.class_register_retry)) }
				}
				visibleEntries.isEmpty() -> Text(stringResource(R.string.class_register_no_entries), modifier = Modifier.padding(16.dp))
				else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
					items(visibleEntries, key = { it.id }) { absence ->
						AbsenceRow(
							entry = absence,
							highlight = state.studentQueryFilter,
							onEdit = { viewModel.startEdit(absence) },
							onDelete = { viewModel.delete(absence) },
						)
					}
				}
			}
		}
	}

	val editorState = editor
	if (editorState != null) {
		AbsenceEditorDialog(
			state = editorState,
			meta = meta,
			students = students,
			onDismiss = viewModel::dismissEditor,
			onSave = viewModel::saveEditor,
			onUpdate = viewModel::updateEditor,
			onSelectStudent = viewModel::selectEditorStudent,
		)
	}
}

@Composable
fun ClassRegister(
	viewModel: ClassRegisterViewModel = koinViewModel()
) {
	val state by viewModel.state.collectAsStateWithLifecycle()
	val allLabel = stringResource(R.string.class_register_all)
	val lessonFilters = remember(state.entries, allLabel) {
		buildList {
			add(allLabel to null)
			state.entries.map { it.lesson }.filter { it.isNotBlank() }.distinct().take(10).forEach { add(it to it) }
		}
	}
	TeacherListScreen(
		title = stringResource(R.string.activity_title_class_register),
		state = state,
		onBack = viewModel::goBack,
		onFrom = viewModel::setFrom,
		onTo = viewModel::setTo,
		onReload = viewModel::reload,
		onSearchQueryChange = viewModel::setSearchQuery,
		onFilterChange = viewModel::setFilter,
		onSelectYear = viewModel::selectYear,
		filterOptions = lessonFilters,
		matches = { event, query, filter ->
			val matchesQuery = query.isBlank() || listOf(event.lesson, event.reason, event.text).any { it.contains(query, ignoreCase = true) }
			val matchesFilter = filter == null || event.lesson == filter
			matchesQuery && matchesFilter
		},
	) { event -> ClassRegisterRow(event) }
}

@Composable
private fun AbsenceRow(
	entry: StudentAbsenceEntry,
	highlight: String? = null,
	onEdit: () -> Unit,
	onDelete: () -> Unit,
) {
	val headline = stringResource(R.string.class_register_student_absence, entry.studentName, entry.date, entry.time)
	ListItem(
		headlineContent = {
			Text(highlightSearchMatches(headline, highlight))
		},
		supportingContent = {
			Text(
				listOfNotNull(
					entry.reason.takeIf { it.isNotBlank() },
					entry.excuseStatusName.takeIf { it.isNotBlank() },
					entry.text.takeIf { it.isNotBlank() },
					stringResource(if (entry.excused) R.string.class_register_excused else R.string.class_register_unexcused),
				).joinToString(" · ")
			)
		},
		trailingContent = {
			Row {
				if (entry.editable) {
					IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.saa_edit_absence)) }
				}
				if (entry.deletable) {
					IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.saa_delete_absence)) }
				}
			}
		}
	)
}

/** Bolds every case-insensitive occurrence of the applied search text. */
private fun highlightSearchMatches(text: String, query: String?): AnnotatedString {
	if (query.isNullOrBlank()) return AnnotatedString(text)
	return buildAnnotatedString {
		var index = 0
		while (index < text.length) {
			val found = text.indexOf(query, index, ignoreCase = true)
			if (found < 0) {
				append(text, index, text.length)
				break
			}
			append(text, index, found)
			withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
				append(text, found, found + query.length)
			}
			index = found + query.length
		}
	}
}

@Composable
private fun ClassRegisterRow(entry: ClassRegisterEntry) {
	ListItem(
		headlineContent = { Text(stringResource(R.string.class_register_event, entry.date, entry.time, entry.lesson)) },
		supportingContent = {
			Text(listOfNotNull(entry.reason.takeIf { it.isNotBlank() }, entry.text.takeIf { it.isNotBlank() }).joinToString(" · "))
		},
	)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AbsenceEditorDialog(
	state: AbsenceEditorState,
	meta: com.deelabs.untisplus.api.model.untis.saa.SaaMetaDataDto?,
	students: List<StudentRef>,
	onDismiss: () -> Unit,
	onSave: () -> Unit,
	onUpdate: ((AbsenceEditorState) -> AbsenceEditorState) -> Unit,
	onSelectStudent: (StudentRef) -> Unit,
) {
	val studentMatches = remember(state.studentName, students) {
		val query = state.studentName.trim()
		students.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }.take(12)
	}
	AlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(if (state.original == null) R.string.saa_add_absence else R.string.saa_edit_absence)) },
		text = {
			Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
				OutlinedTextField(
					value = state.studentName,
					onValueChange = { v -> onUpdate { s -> s.copy(studentName = v, studentId = s.studentId.takeIf { v == s.studentName }) } },
					label = { Text(stringResource(R.string.saa_student)) },
					supportingText = { Text(stringResource(R.string.saa_student_hint)) },
					singleLine = true,
					modifier = Modifier.fillMaxWidth(),
				)
				if (studentMatches.isNotEmpty()) {
					Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
						studentMatches.forEach { student ->
							FilterChip(
								selected = state.studentId == student.id,
								onClick = { onSelectStudent(student) },
								label = { Text(student.name) },
							)
						}
					}
				}
				OutlinedTextField(value = state.date.toString(), onValueChange = { runCatching { LocalDate.parse(it) }.onSuccess { d -> onUpdate { s -> s.copy(date = d) } } }, label = { Text(stringResource(R.string.saa_date)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
				Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					OutlinedTextField(value = state.startTime, onValueChange = { v -> onUpdate { it.copy(startTime = v) } }, label = { Text(stringResource(R.string.saa_start_time)) }, singleLine = true, modifier = Modifier.weight(1f))
					OutlinedTextField(value = state.endTime, onValueChange = { v -> onUpdate { it.copy(endTime = v) } }, label = { Text(stringResource(R.string.saa_end_time)) }, singleLine = true, modifier = Modifier.weight(1f))
				}

				MetaDropdown(
					label = stringResource(R.string.saa_reason),
					selected = meta?.reasons?.firstOrNull { it.id == state.reasonId }?.name ?: stringResource(R.string.saa_none),
					options = listOf(null to stringResource(R.string.saa_none)) + meta?.reasons.orEmpty().map { it.id to it.name.ifBlank { it.id.toString() } },
					onSelect = { id -> onUpdate { it.copy(reasonId = id) } },
				)
				MetaDropdown(
					label = stringResource(R.string.saa_excuse_status),
					selected = meta?.excuseStatuses?.firstOrNull { it.id == state.excuseStatusId }?.name ?: stringResource(R.string.saa_select),
					options = meta?.excuseStatuses.orEmpty().map { it.id to it.name.ifBlank { it.id.toString() } },
					onSelect = { id -> onUpdate { it.copy(excuseStatusId = id) } },
				)
				OutlinedTextField(value = state.text, onValueChange = { v -> onUpdate { it.copy(text = v) } }, label = { Text(stringResource(R.string.saa_text)) }, modifier = Modifier.fillMaxWidth())
				OutlinedTextField(value = state.excuseText, onValueChange = { v -> onUpdate { it.copy(excuseText = v) } }, label = { Text(stringResource(R.string.saa_excuse_text)) }, modifier = Modifier.fillMaxWidth())
				state.error?.let { Text(it) }
				if (state.saving) CircularProgressIndicator()
			}
		},
		confirmButton = { TextButton(onClick = onSave, enabled = !state.saving) { Text(stringResource(R.string.saa_save)) } },
		dismissButton = { TextButton(onClick = onDismiss, enabled = !state.saving) { Text(stringResource(R.string.all_cancel)) } },
	)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MetaDropdown(
	label: String,
	selected: String,
	options: List<Pair<Long?, String>>,
	onSelect: (Long?) -> Unit,
) {
	var expanded by remember { mutableStateOf(false) }
	ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
		OutlinedTextField(
			value = selected,
			onValueChange = {},
			readOnly = true,
			label = { Text(label) },
			trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
			modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
		)
		ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
			options.forEach { (id, name) ->
				DropdownMenuItem(text = { Text(name) }, onClick = { onSelect(id); expanded = false })
			}
		}
	}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> TeacherListScreen(
	title: String,
	state: TeacherListUiState<T>,
	onBack: () -> Unit,
	onFrom: (LocalDate) -> Unit,
	onTo: (LocalDate) -> Unit,
	onReload: () -> Unit,
	onSearchQueryChange: (String) -> Unit,
	onFilterChange: (String?) -> Unit,
	onSelectYear: (String?) -> Unit,
	filterOptions: List<Pair<String, String?>>,
	matches: (T, String, String?) -> Boolean,
	entryContent: @Composable (T) -> Unit,
) {
	val query = state.searchQuery.trim()
	val visibleEntries = remember(state.entries, query, state.filter) {
		state.entries.filter { matches(it, query, state.filter) }
	}

	AppScaffold(
		modifier = Modifier.bottomInsets(),
		topBar = {
			CenterAlignedTopAppBar(
				title = { Text(title) },
				navigationIcon = {
					IconButton(onClick = onBack) {
						Icon(imageVector = Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.all_back))
					}
				},
			)
		},
	) { innerPadding ->
		Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
			RangeAndYearRow(state = state, onFrom = onFrom, onTo = onTo, onSelectYear = onSelectYear)
			OutlinedTextField(
				value = state.searchQuery,
				onValueChange = onSearchQueryChange,
				label = { Text(stringResource(R.string.class_register_search)) },
				singleLine = true,
				modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
			)
			Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
				filterOptions.forEach { (label, value) ->
					FilterChip(selected = state.filter == value, onClick = { onFilterChange(value) }, label = { Text(label) })
				}
			}
			state.warning?.takeIf { it.isNotBlank() }?.let { Text(it, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
			when {
				state.loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
				state.error != null -> Column(modifier = Modifier.padding(16.dp)) {
					Text(stringResource(R.string.class_register_error, state.error.orEmpty()))
					Button(onClick = onReload) { Text(stringResource(R.string.class_register_retry)) }
				}
				visibleEntries.isEmpty() -> Text(text = stringResource(R.string.class_register_no_entries), modifier = Modifier.padding(16.dp))
				else -> LazyColumn(modifier = Modifier.fillMaxSize()) { items(visibleEntries) { entry -> entryContent(entry) } }
			}
		}
	}

}

@Composable
private fun <T> RangeAndYearRow(
	state: TeacherListUiState<T>,
	onFrom: (LocalDate) -> Unit,
	onTo: (LocalDate) -> Unit,
	onSelectYear: (String?) -> Unit,
) {
	var pickingFrom by remember { mutableStateOf(false) }
	var pickingTo by remember { mutableStateOf(false) }
	Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
		TextButton(onClick = { pickingFrom = true }) { Text(stringResource(R.string.teacher_absences_from, state.from.toString())) }
		TextButton(onClick = { pickingTo = true }) { Text(stringResource(R.string.teacher_absences_to, state.to.toString())) }
	}
	if (state.schoolYears.isNotEmpty()) {
		Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
			FilterChip(selected = state.selectedYear == null, onClick = { onSelectYear(null) }, label = { Text(stringResource(R.string.class_register_custom_range)) })
			state.schoolYears.forEach { year ->
				FilterChip(selected = state.selectedYear == year.name, onClick = { onSelectYear(year.name) }, label = { Text(year.name) })
			}
		}
	}
	if (pickingFrom) DatePickerDialog(initialSelection = state.from, onDismiss = { pickingFrom = false }, onDateSelected = { onFrom(it); pickingFrom = false })
	if (pickingTo) DatePickerDialog(initialSelection = state.to, onDismiss = { pickingTo = false }, onDateSelected = { onTo(it); pickingTo = false })
}
