package com.deelabs.untisplus.ui.dialogs

import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.deelabs.untisplus.R
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.data.repository.MasterDataRepository
import com.deelabs.untisplus.data.repository.UserSettingsRepository
import org.koin.compose.koinInject
import com.deelabs.untisplus.ui.common.AbbreviatedText
import com.deelabs.untisplus.ui.common.AppScaffold
import com.deelabs.untisplus.ui.common.NavigationBarInset
import com.deelabs.untisplus.ui.common.disabled
import com.deelabs.untisplus.ui.functional.insetsPaddingValues

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElementPickerDialogFullscreen(
	title: @Composable () -> Unit,
	masterDataRepository: MasterDataRepository,
	initialType: ElementType? = null,
	multiSelect: Boolean = false,
	hideTypeSelection: Boolean = false,
	hideTypeSelectionPersonal: Boolean = false,
	showStudentTimetableOptions: Boolean = true,
	onDismiss: (success: Boolean) -> Unit = {},
	onSelect: (selectedItem: PeriodElement?) -> Unit = {},
	onMultiSelect: (selectedItems: List<PeriodElement>) -> Unit = {},
	additionalActions: (@Composable () -> Unit) = {}
) {
	var selectedType by remember { mutableStateOf(initialType) }
	var showSearch by remember { mutableStateOf(false) }
	var search by remember { mutableStateOf("") }
	var studentsLoading by remember { mutableStateOf(false) }
	val studentElements by masterDataRepository.allStudents.collectAsStateWithLifecycle()
	val personalClassIds by masterDataRepository.personalClassIds.collectAsStateWithLifecycle()
	val isStudentLike = masterDataRepository.userData?.user?.userData?.elemType?.let {
		it == com.deelabs.untisplus.api.model.untis.enumeration.ElementType.STUDENT ||
			it == com.deelabs.untisplus.api.model.untis.enumeration.ElementType.PARENT ||
			it == com.deelabs.untisplus.api.model.untis.enumeration.ElementType.LEGAL_GUARDIAN
	} == true
	val userSettingsRepository: UserSettingsRepository = koinInject()
	val userSettings by remember(userSettingsRepository) { userSettingsRepository.getSettings() }
		.collectAsStateWithLifecycle(com.deelabs.untisplus.data.settings.model.UserSettings.getDefaultInstance())
	val showFullTeacherNames = userSettings.timetableShowFullNamesTeachers

	val items = remember { mutableStateMapOf<PeriodElement, Boolean>() }
	LaunchedEffect(selectedType) {
		items.clear()
		when (selectedType) {
			ElementType.CLASS -> {
				val classes = masterDataRepository.allClasses.value
				val studentClassIds = personalClassIds + masterDataRepository.userData?.user?.userData?.klassenIds.orEmpty()
				val allowed = if (isStudentLike)
					classes.filter { it.id in studentClassIds }
				else classes
				items.putAll(allowed.associateWith { false })
			}
			ElementType.TEACHER -> masterDataRepository.allTeachers.value.associateWith { false }.let { items.putAll(it) }
			ElementType.SUBJECT -> masterDataRepository.allSubjects.value.associateWith { false }.let { items.putAll(it) }
			ElementType.ROOM -> masterDataRepository.allRooms.value.associateWith { false }.let { items.putAll(it) }
			ElementType.STUDENT -> {
				if (showStudentTimetableOptions) {
					studentsLoading = true
					masterDataRepository.loadStudents()
					studentsLoading = false
					items.putAll(masterDataRepository.allStudents.value.associateWith { false })
				}
			}
			else -> {}
		}
	}
	LaunchedEffect(selectedType, studentElements) {
		if (selectedType == ElementType.STUDENT) {
			studentElements.forEach { items.putIfAbsent(it, false) }
		}
	}
	LaunchedEffect(selectedType, search, showStudentTimetableOptions) {
		if (selectedType == ElementType.STUDENT && showStudentTimetableOptions && search.isNotBlank()) {
			kotlinx.coroutines.delay(250)
			studentsLoading = true
			runCatching { masterDataRepository.loadStudents() }
			val found = runCatching { masterDataRepository.searchStudents(search.trim()) }.getOrDefault(emptyMap())
			studentsLoading = false
			found.keys.forEach { id ->
				items.putIfAbsent(PeriodElement(ElementType.STUDENT, id), false)
			}
		}
	}

	BackHandler {
		onDismiss(false)
	}

	AppScaffold(
		topBar = {
			TopAppBar(
				title = {
					if (!showSearch)
						title()
					else {
						val focusRequester = remember { FocusRequester() }

						BasicTextField(
							value = search,
							onValueChange = { search = it },
							singleLine = true,
							decorationBox = { innerTextField ->
								TextFieldDefaults.DecorationBox(
									value = search,
									innerTextField = innerTextField,
									enabled = true,
									singleLine = true,
									visualTransformation = VisualTransformation.None,
									interactionSource = remember { MutableInteractionSource() },
									placeholder = { Text("Search") },
									contentPadding = PaddingValues(horizontal = 0.dp),
									colors = TextFieldDefaults.colors(
										focusedContainerColor = Color.Transparent,
										unfocusedContainerColor = Color.Transparent,
										errorContainerColor = Color.Transparent,
										disabledContainerColor = Color.Transparent,
										unfocusedIndicatorColor = Color.Transparent,
										disabledIndicatorColor = Color.Transparent
									)
								)
							},
							textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
							cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
							modifier = Modifier
								.fillMaxWidth()
								.padding(20.dp)
								.focusRequester(focusRequester)
						)

						LaunchedEffect(Unit) {
							focusRequester.requestFocus()
						}
					}
				},
				navigationIcon = {
					if (showSearch)
						IconButton(onClick = {
							showSearch = false
							search = ""
						}) {
							Icon(
								imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
								contentDescription = stringResource(id = R.string.all_back)
							)
						}
					else
						IconButton(onClick = { onDismiss(false) }) {
							Icon(
								imageVector = Icons.Outlined.Close,
								contentDescription = "TODO"
							)
						}
				},
				actions = {
					if (!showSearch) {
						IconButton(onClick = { showSearch = true }) {
							Icon(
								imageVector = Icons.Outlined.Search,
								contentDescription = "TODO"
							)
						}
					}

					additionalActions()

					if (multiSelect) {
						IconButton(onClick = {
							onMultiSelect(items.filter { it.value }.keys.toList())
							onDismiss(true)
						}) {
							Icon(
								imageVector = Icons.Outlined.Check,
								contentDescription = "TODO"
							)
						}
					}
				}
			)
		}
	) { innerPadding ->
		Column(
			modifier = Modifier
				.padding(innerPadding)
				.fillMaxSize()
		) {
			ElementPickerElements(
				selectedType = selectedType,
				masterDataRepository = masterDataRepository,
				multiSelect = multiSelect,
				onDismiss = onDismiss,
				onSelect = onSelect,
				items = items,
				filter = search,
				showFullTeacherNames = showFullTeacherNames,
				loading = studentsLoading && selectedType == ElementType.STUDENT,
				emptyMessage = stringResource(R.string.student_directory_empty).takeIf { selectedType == ElementType.STUDENT },
				modifier = Modifier
					.fillMaxWidth()
					.weight(1f),
				contentPadding = if (hideTypeSelection) insetsPaddingValues() else PaddingValues(0.dp)
			)

			if (!hideTypeSelection)
				ElementPickerTypeSelection(
					selectedType = selectedType,
					hideTypeSelectionPersonal = hideTypeSelectionPersonal,
					showStudentTimetableOptions = showStudentTimetableOptions,
					onTypeChange = { selectedType = it },
					onDismiss = onDismiss,
					onSelect = onSelect
				)
		}
	}
}

@Composable
fun ElementPickerDialog(
	masterDataRepository: MasterDataRepository,
	title: (@Composable () -> Unit)?,
	initialType: ElementType? = null,
	hideTypeSelection: Boolean = false,
	hideTypeSelectionPersonal: Boolean = false,
	showStudentTimetableOptions: Boolean = true,
	onDismiss: (success: Boolean) -> Unit = {},
	onSelect: (selectedItem: PeriodElement?) -> Unit = {}
) {
	var selectedType by remember { mutableStateOf(initialType) }
	var studentsLoading by remember { mutableStateOf(false) }
	val studentElements by masterDataRepository.allStudents.collectAsStateWithLifecycle()
	val personalClassIds by masterDataRepository.personalClassIds.collectAsStateWithLifecycle()
	val isStudentLike = masterDataRepository.userData?.user?.userData?.elemType?.let {
		it == com.deelabs.untisplus.api.model.untis.enumeration.ElementType.STUDENT ||
			it == com.deelabs.untisplus.api.model.untis.enumeration.ElementType.PARENT ||
			it == com.deelabs.untisplus.api.model.untis.enumeration.ElementType.LEGAL_GUARDIAN
	} == true
	val userSettingsRepository: UserSettingsRepository = koinInject()
	val userSettings by remember(userSettingsRepository) { userSettingsRepository.getSettings() }
		.collectAsStateWithLifecycle(com.deelabs.untisplus.data.settings.model.UserSettings.getDefaultInstance())
	val showFullTeacherNames = userSettings.timetableShowFullNamesTeachers

	val items = remember { mutableStateMapOf<PeriodElement, Boolean>() }
	LaunchedEffect(selectedType) {
		items.clear()
		when (selectedType) {
			ElementType.CLASS -> {
				val classes = masterDataRepository.allClasses.value
				val studentClassIds = personalClassIds + masterDataRepository.userData?.user?.userData?.klassenIds.orEmpty()
				val allowed = if (isStudentLike)
					classes.filter { it.id in studentClassIds }
				else classes
				items.putAll(allowed.associateWith { false })
			}
			ElementType.TEACHER -> masterDataRepository.allTeachers.value.associateWith { false }.let { items.putAll(it) }
			ElementType.SUBJECT -> masterDataRepository.allSubjects.value.associateWith { false }.let { items.putAll(it) }
			ElementType.ROOM -> masterDataRepository.allRooms.value.associateWith { false }.let { items.putAll(it) }
			ElementType.STUDENT -> {
				if (showStudentTimetableOptions) {
					studentsLoading = true
					masterDataRepository.loadStudents()
					studentsLoading = false
					items.putAll(masterDataRepository.allStudents.value.associateWith { false })
				}
			}
			else -> {}
		}
	}
	LaunchedEffect(selectedType, studentElements) {
		if (selectedType == ElementType.STUDENT) {
			studentElements.forEach { items.putIfAbsent(it, false) }
		}
	}

	Dialog(onDismissRequest = { onDismiss(false) }) {
		Surface(
			modifier = Modifier.padding(vertical = 24.dp),
			shape = AlertDialogDefaults.shape,
			color = AlertDialogDefaults.containerColor,
			tonalElevation = AlertDialogDefaults.TonalElevation
		) {
			Column {
				title?.let {
					ProvideTextStyle(value = MaterialTheme.typography.headlineSmall) {
						Box(
							Modifier
								.padding(top = 24.dp, bottom = 16.dp)
								.padding(horizontal = 24.dp)
						) {
							title()
						}
					}
				}

				ElementPickerElements(
					selectedType = selectedType,
					masterDataRepository = masterDataRepository,
					onDismiss = onDismiss,
					onSelect = onSelect,
					items = items,
					showFullTeacherNames = showFullTeacherNames,
					loading = studentsLoading && selectedType == ElementType.STUDENT,
					emptyMessage = stringResource(R.string.student_directory_empty).takeIf { selectedType == ElementType.STUDENT },
					modifier = Modifier
						.fillMaxWidth()
						.weight(1f)
						.padding(horizontal = 24.dp)
				)

				if (!hideTypeSelection)
					ElementPickerTypeSelection(
						selectedType = selectedType,
						hideTypeSelectionPersonal = hideTypeSelectionPersonal,
						showStudentTimetableOptions = showStudentTimetableOptions,
						onTypeChange = { selectedType = it },
						onDismiss = onDismiss,
						onSelect = onSelect
					)
			}
		}
	}
}

@Composable
fun ElementPickerElements(
	selectedType: ElementType?,
	masterDataRepository: MasterDataRepository,
	multiSelect: Boolean = false,
	modifier: Modifier,
	onDismiss: (success: Boolean) -> Unit = {},
	onSelect: (selectedItem: PeriodElement?) -> Unit = {},
	items: MutableMap<PeriodElement, Boolean>,
	filter: String = "",
	showFullTeacherNames: Boolean = false,
	loading: Boolean = false,
	emptyMessage: String? = null,
	contentPadding: PaddingValues = PaddingValues(0.dp)
) {
	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
	) {
		selectedType?.let {
			LazyVerticalGrid(
				columns = GridCells.Adaptive(if (multiSelect) 128.dp else 96.dp),
				modifier = Modifier.fillMaxHeight(),
				contentPadding = contentPadding
			) {
				items(
					items = run {
						val query = filter.trim().lowercase()
						val compactQuery = query.replace(" ", "")
						items.keys
							.map {
								object {
									val element = it
									val shortName = masterDataRepository.getShortName(it)
									val fullName = masterDataRepository.getLongName(it)
									val useFullName = it.type == ElementType.TEACHER && showFullTeacherNames ||
										it.type == ElementType.STUDENT
									val name = if (useFullName) fullName else shortName
									val enabled = masterDataRepository.isAllowed(it)
								}
							}
							.filter { item ->
								val short = item.name.lowercase()
								val long = item.fullName.lowercase()
								query.isBlank() ||
									short.contains(query) || long.contains(query) ||
									short.replace(" ", "").contains(compactQuery) ||
									long.replace(" ", "").contains(compactQuery)
							}
							.sortedWith(compareBy({ !it.enabled }, { it.name }))
					},
					key = { it.hashCode() }
				) { item ->
					val interactionSource = remember { MutableInteractionSource() }

					Row(
						verticalAlignment = Alignment.CenterVertically
					) {
						if (multiSelect)
							Checkbox(
								checked = items[item.element] == true,
								onCheckedChange = { items[item.element] = it },
								interactionSource = interactionSource,
								enabled = item.enabled
							)

						Text(
							text = item.name,
							style = MaterialTheme.typography.bodyLarge,
							modifier = Modifier
								.clickable(
									interactionSource = interactionSource,
									indication = if (!multiSelect) LocalIndication.current else null,
									role = Role.Checkbox,
									enabled = item.enabled
								) {
									onSelect(item.element)
									if (multiSelect)
										items[item.element] = items[item.element] == false
									else
										onDismiss(true)
								}
								.weight(1f)
								.padding(
									vertical = 16.dp,
									horizontal = if (!multiSelect) 16.dp else 0.dp
								)
								.disabled(!item.enabled)
						)
					}
				}
			}
		}

		if (selectedType == null) {
			Column(
				horizontalAlignment = Alignment.CenterHorizontally
			) {
				Icon(
					imageVector = Icons.Outlined.Info,
					contentDescription = null,
					modifier = Modifier
						.size(96.dp)
						.padding(bottom = 24.dp)
				)
				Text(stringResource(R.string.elementpicker_timetable_select))
			}
		} else if (loading) {
			Column(horizontalAlignment = Alignment.CenterHorizontally) {
				androidx.compose.material3.CircularProgressIndicator()
				Text(stringResource(R.string.student_directory_loading), modifier = Modifier.padding(top = 12.dp))
			}
		} else if (items.isEmpty() && emptyMessage != null) {
			Text(emptyMessage, modifier = Modifier.padding(16.dp))
		}
	}
}

@Composable
fun ElementPickerTypeSelection(
	selectedType: ElementType?,
	hideTypeSelectionPersonal: Boolean = false,
	showStudentTimetableOptions: Boolean = true,
	onTypeChange: (ElementType?) -> Unit,
	onDismiss: (success: Boolean) -> Unit = {},
	onSelect: (selectedItem: PeriodElement?) -> Unit = {}
) {
	NavigationBarInset {
		if (!hideTypeSelectionPersonal)
			NavigationBarItem(
				icon = {
					Icon(
						painterResource(id = R.drawable.all_prefs_personal),
						contentDescription = null
					)
				},
				label = {
					AbbreviatedText(
						text = stringResource(id = R.string.all_personal),
						abbreviatedText = stringResource(id = R.string.all_personal_abbr)
					)
				},
				selected = false,
				onClick = {
					onSelect(null)
					onDismiss(true)
				}
			)

		NavigationBarItem(
			icon = {
				Icon(
					painterResource(id = R.drawable.all_classes),
					contentDescription = null
				)
			},
			label = { AbbreviatedText(stringResource(id = R.string.all_classes), stringResource(id = R.string.all_classes_abbr)) },
			selected = selectedType == ElementType.CLASS,
			onClick = { onTypeChange(ElementType.CLASS) }
		)
		NavigationBarItem(
			icon = {
				Icon(
					painterResource(id = R.drawable.all_teachers),
					contentDescription = null
				)
			},
			label = { AbbreviatedText(stringResource(id = R.string.all_teachers), stringResource(id = R.string.all_teachers_abbr)) },
			selected = selectedType == ElementType.TEACHER,
			onClick = { onTypeChange(ElementType.TEACHER) }
		)
		if (showStudentTimetableOptions) {
			NavigationBarItem(
				icon = {
					Icon(
						painterResource(id = R.drawable.all_subject),
						contentDescription = null
					)
				},
				label = { AbbreviatedText(stringResource(id = R.string.all_subjects), stringResource(id = R.string.all_subjects_abbr)) },
				selected = selectedType == ElementType.SUBJECT,
				onClick = { onTypeChange(ElementType.SUBJECT) }
			)
		}
		NavigationBarItem(
			icon = {
				Icon(
					painterResource(id = R.drawable.all_rooms),
					contentDescription = null
				)
			},
			label = { AbbreviatedText(stringResource(id = R.string.all_rooms), stringResource(id = R.string.all_rooms_abbr)) },
			selected = selectedType == ElementType.ROOM,
			onClick = { onTypeChange(ElementType.ROOM) }
		)
		if (showStudentTimetableOptions) {
			NavigationBarItem(
				icon = {
					Icon(
						painterResource(id = R.drawable.all_students),
						contentDescription = null
					)
				},
				label = { AbbreviatedText(stringResource(id = R.string.all_students), stringResource(id = R.string.all_students_abbr)) },
				selected = selectedType == ElementType.STUDENT,
				onClick = { onTypeChange(ElementType.STUDENT) }
			)
		}
	}
}
