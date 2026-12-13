package com.deelabs.untisplus.ui.pages.infocenter.fragments

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deelabs.untisplus.R
import com.deelabs.untisplus.api.model.untis.Person
import com.deelabs.untisplus.api.model.untis.absence.StudentAbsence
import com.deelabs.untisplus.data.database.entities.AbsenceReasonEntity
import com.deelabs.untisplus.data.database.entities.ExcuseStatusEntity
import com.deelabs.untisplus.ui.dialogs.DatePickerDialog
import com.deelabs.untisplus.ui.dialogs.TimePickerDialog
import kotlinx.datetime.toJavaLocalDateTime
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun InfoCenterAbsences(
	uiState: AbsencesUiState,
	proxyAvailable: Boolean = false,
	children: List<Person> = emptyList(),
	onSetNote: (StudentAbsence, String) -> Unit = { _, _ -> },
	onSubmitOwnAbsence: (
		absence: StudentAbsence?,
		studentId: Long?,
		start: LocalDateTime,
		end: LocalDateTime,
		text: String,
		reasonId: Long
	) -> Unit = { _, _, _, _, _, _ -> },
	onSubmitExcuse: (StudentAbsence, Long, String) -> Unit = { _, _, _ -> }
) {
	var editingNote by remember { mutableStateOf<StudentAbsence?>(null) }
	var editingAbsence by remember { mutableStateOf<StudentAbsence?>(null) }
	var creatingAbsence by remember { mutableStateOf(false) }
	var excusingAbsence by remember { mutableStateOf<StudentAbsence?>(null) }
	var selectedChildId by remember { mutableStateOf<Long?>(null) }
	val childNames = remember(children) { children.associate { it.id to it.fullName() } }

	Column(modifier = Modifier.fillMaxSize()) {
		InfoCenterChildTabs(children, selectedChildId) { selectedChildId = it }

		Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
			Crossfade(targetState = uiState, label = "InfoCenter Absences Content") { state ->
				when (state) {
					AbsencesUiState.Loading -> InfoCenterLoading()
					is AbsencesUiState.Success -> {
						state.absences.fold(
							onSuccess = { absences ->
								val visibleAbsences = absences.filter {
									selectedChildId == null || it.studentId == selectedChildId
								}
								val totals = remember(visibleAbsences) { calculateAbsenceTotals(visibleAbsences) }
								Column(modifier = Modifier.fillMaxSize()) {
									if (state.canAddAbsence) {
										Button(
											onClick = { creatingAbsence = true },
											modifier = Modifier
												.fillMaxWidth()
												.padding(horizontal = 16.dp, vertical = 8.dp)
										) {
											Text(stringResource(R.string.infocenter_absence_add))
										}
									}
									if (visibleAbsences.isEmpty()) {
										Text(
											text = stringResource(R.string.infocenter_absences_empty),
											textAlign = TextAlign.Center,
											modifier = Modifier.fillMaxWidth()
										)
									} else {
										LazyColumn(
											horizontalAlignment = Alignment.CenterHorizontally,
											modifier = Modifier.fillMaxSize()
										) {
											if (totals.isNotEmpty()) {
												item {
													Column(
														modifier = Modifier
															.fillMaxWidth()
															.padding(horizontal = 16.dp, vertical = 8.dp)
													) {
														Text(
															text = stringResource(R.string.infocenter_absences_totals_title),
															style = MaterialTheme.typography.titleMedium
														)
														Spacer(Modifier.height(4.dp))
														totals.forEach { total ->
															val reason = total.reason.ifBlank {
																stringResource(R.string.infocenter_absence_reason_unknown)
															}
															Text(
																text = stringResource(
																	R.string.infocenter_absences_total,
																	reason.replaceFirstChar { it.uppercase() },
																	formatAbsenceDuration(total.minutes)
																)
															)
														}
													}
												}
											}
											items(visibleAbsences) { absence ->
												AbsenceItem(
													item = absence,
													studentName = childNames[absence.studentId],
													excuseStatuses = state.excuseStatuses,
													proxyAvailable = proxyAvailable,
													canEditAbsence = state.canAddAbsence,
													canEditExcuse = state.canEditExcuse,
													onEditNote = { editingNote = absence },
													onEditAbsence = { editingAbsence = absence },
													onEditExcuse = { excusingAbsence = absence }
												)
											}
										}
									}
								}
							},
							onFailure = { InfoCenterError(it) }
						)
					}
				}
			}
		}
	}

	editingNote?.let { absence ->
		AbsenceNoteDialog(
			absence = absence,
			onDismiss = { editingNote = null },
			onSave = { note ->
				onSetNote(absence, note)
				editingNote = null
			}
		)
	}

	if (creatingAbsence || editingAbsence != null) {
		val absence = editingAbsence
		val state = uiState as? AbsencesUiState.Success
		AbsenceEditDialog(
			absence = absence,
			reasons = state?.absenceReasons.orEmpty(),
			canChooseReason = state?.canChooseReason == true,
			students = children,
			selectedStudentId = selectedChildId,
			onDismiss = {
				creatingAbsence = false
				editingAbsence = null
			},
			onSave = { studentId, start, end, text, reasonId ->
				onSubmitOwnAbsence(absence, studentId, start, end, text, reasonId)
				creatingAbsence = false
				editingAbsence = null
			}
		)
	}

	excusingAbsence?.let { absence ->
		val state = uiState as? AbsencesUiState.Success
		ExcuseDialog(
			absence = absence,
			excuseStatuses = state?.excuseStatuses.orEmpty(),
			onDismiss = { excusingAbsence = null },
			onSave = { excuseStatusId, text ->
				onSubmitExcuse(absence, excuseStatusId, text)
				excusingAbsence = null
			}
		)
	}
}

@Composable
private fun formatAbsenceDuration(minutes: Long): String {
	val hours = minutes / 60
	val remainingMinutes = minutes % 60
	return when {
		hours > 0 && remainingMinutes > 0 ->
			stringResource(R.string.infocenter_absences_duration_hours_minutes, hours, remainingMinutes)
		hours > 0 -> stringResource(R.string.infocenter_absences_duration_hours, hours)
		else -> stringResource(R.string.infocenter_absences_duration_minutes, remainingMinutes)
	}
}

@Composable
private fun AbsenceItem(
	item: StudentAbsence,
	studentName: String?,
	excuseStatuses: List<ExcuseStatusEntity>,
	proxyAvailable: Boolean,
	canEditAbsence: Boolean,
	canEditExcuse: Boolean,
	onEditNote: () -> Unit,
	onEditAbsence: () -> Unit,
	onEditExcuse: () -> Unit
) {
	val date = item.startDateTime.toJavaLocalDateTime().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
	ListItem(
		modifier = if (proxyAvailable) Modifier.clickable(onClick = onEditNote) else Modifier,
		headlineContent = {
			Text(if (studentName.isNullOrBlank()) date else stringResource(R.string.parent_absence_student, studentName, date))
		},
		supportingContent = {
			Column {
				// Time range
				Text(
					stringResource(
						R.string.infocenter_absences_timerange,
						item.startDateTime.toJavaLocalDateTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)),
						item.endDateTime.toJavaLocalDateTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
					)
				)

				// Reason
				Text(
					stringResource(
						R.string.infocenter_absence_reason,
						if (item.absenceReason.isNotEmpty())
							item.absenceReason.replaceFirstChar { it.uppercase() }
						else
							stringResource(R.string.infocenter_absence_reason_unknown)
					)
				)

				// Additional Text
				if (item.text.isNotBlank()) {
					Text(item.text)
				}

				// Private note (injected by the untis-proxy)
				if (!item.note.isNullOrBlank()) {
					Text(stringResource(R.string.infocenter_absence_note) + ": " + item.note)
				}

				// Excuse status
				item.excuse?.let { excuse -> excuseStatuses.find { it.id == excuse.excuseStatusId } }?.let {
					Text(
						stringResource(
							if (it.excused) R.string.infocenter_absence_excused_status
							else R.string.infocenter_absence_unexcused_status,
							it.longName
						)
					)
				} ?: Text(
					if (item.excused)
						stringResource(R.string.infocenter_absence_excused)
					else
						stringResource(R.string.infocenter_absence_unexcused)
				)

				if (canEditAbsence || canEditExcuse) {
					Row(
						horizontalArrangement = Arrangement.spacedBy(4.dp),
						modifier = Modifier.padding(top = 4.dp)
					) {
						if (canEditAbsence) {
							TextButton(
								onClick = onEditAbsence,
								contentPadding = PaddingValues(horizontal = 8.dp)
							) {
								Text(stringResource(R.string.infocenter_absence_edit))
							}
						}
						if (canEditExcuse) {
							TextButton(
								onClick = onEditExcuse,
								contentPadding = PaddingValues(horizontal = 8.dp)
							) {
								Text(stringResource(R.string.infocenter_absence_excuse))
							}
						}
					}
				}
			}
		}
	)
}

@Composable
private fun AbsenceNoteDialog(
	absence: StudentAbsence,
	onDismiss: () -> Unit,
	onSave: (String) -> Unit
) {
	var text by remember(absence.id) { mutableStateOf(absence.note.orEmpty()) }

	AlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.infocenter_absence_note)) },
		text = {
			OutlinedTextField(
				value = text,
				onValueChange = { text = it },
				label = { Text(stringResource(R.string.infocenter_absence_note_hint)) },
				minLines = 3,
				modifier = Modifier.fillMaxWidth()
			)
		},
		confirmButton = {
			TextButton(onClick = { onSave(text) }) {
				Text(stringResource(R.string.all_save))
			}
		},
		dismissButton = {
			TextButton(onClick = onDismiss) {
				Text(stringResource(R.string.all_cancel))
			}
		}
	)
}

private val dateTimeFormat = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)

@Composable
private fun AbsenceEditDialog(
	absence: StudentAbsence?,
	reasons: List<AbsenceReasonEntity>,
	canChooseReason: Boolean,
	students: List<Person>,
	selectedStudentId: Long?,
	onDismiss: () -> Unit,
	onSave: (studentId: Long?, start: LocalDateTime, end: LocalDateTime, text: String, reasonId: Long) -> Unit
) {
	val initialStart = absence?.startDateTime?.toJavaLocalDateTime()
		?: LocalDateTime.of(LocalDate.now(), LocalTime.of(8, 0))
	val initialEnd = absence?.endDateTime?.toJavaLocalDateTime()
		?: LocalDateTime.of(LocalDate.now(), LocalTime.of(12, 0))

	var start by remember(absence?.id) { mutableStateOf(initialStart) }
	var end by remember(absence?.id) { mutableStateOf(initialEnd) }
	var text by remember(absence?.id) { mutableStateOf(absence?.text.orEmpty()) }
	var reasonId by remember(absence?.id) {
		mutableStateOf(absence?.absenceReasonId ?: reasons.firstOrNull { it.active }?.id ?: 0L)
	}
	var studentId by remember(absence?.id) {
		mutableStateOf(absence?.studentId ?: selectedStudentId ?: students.firstOrNull()?.id)
	}
	var pickingStart by remember { mutableStateOf(false) }
	var pickingEnd by remember { mutableStateOf(false) }
	var pickingStartTime by remember { mutableStateOf(false) }
	var pickingEndTime by remember { mutableStateOf(false) }
	var pickingReason by remember { mutableStateOf(false) }

	val valid = end.isAfter(start)
	val selectedReason = reasons.find { it.id == reasonId }

	AlertDialog(
		onDismissRequest = onDismiss,
		title = {
			Text(
				stringResource(
					if (absence == null) R.string.infocenter_absence_add_title
					else R.string.infocenter_absence_edit_title
				)
			)
		},
		text = {
			Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
				if (students.size > 1) {
					OutlinedButton(
						onClick = {
							val index = students.indexOfFirst { it.id == studentId }
							studentId = students[(index + 1) % students.size].id
						},
						modifier = Modifier.fillMaxWidth()
					) {
						val name = students.find { it.id == studentId }?.fullName()
						Text(
							stringResource(
								R.string.infocenter_absence_child,
								name ?: stringResource(R.string.infocenter_absence_reason_none)
							)
						)
					}
				}

				OutlinedButton(
					onClick = { pickingStart = true },
					modifier = Modifier.fillMaxWidth()
				) {
					Text(
						stringResource(
							R.string.infocenter_absence_start,
							start.format(dateTimeFormat)
						)
					)
				}
				OutlinedButton(
					onClick = { pickingStartTime = true },
					modifier = Modifier.fillMaxWidth()
				) {
					Text(start.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)))
				}

				OutlinedButton(
					onClick = { pickingEnd = true },
					modifier = Modifier.fillMaxWidth()
				) {
					Text(
						stringResource(
							R.string.infocenter_absence_end,
							end.format(dateTimeFormat)
						)
					)
				}
				OutlinedButton(
					onClick = { pickingEndTime = true },
					modifier = Modifier.fillMaxWidth()
				) {
					Text(end.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)))
				}

				if (canChooseReason && reasons.isNotEmpty()) {
					OutlinedButton(
						onClick = { pickingReason = true },
						modifier = Modifier.fillMaxWidth()
					) {
						Text(
							selectedReason?.longName
								?: stringResource(R.string.infocenter_absence_reason_select)
						)
					}
				}

				OutlinedTextField(
					value = text,
					onValueChange = { text = it },
					label = { Text(stringResource(R.string.infocenter_absence_text)) },
					minLines = 2,
					modifier = Modifier.fillMaxWidth()
				)

				if (!valid) {
					Text(
						text = stringResource(R.string.infocenter_absence_invalid_range),
						color = MaterialTheme.colorScheme.error
					)
				}
			}
		},
		confirmButton = {
			TextButton(
				enabled = valid,
				onClick = {
					onSave(studentId, start, end, text, if (canChooseReason) reasonId else 0L)
				}
			) {
				Text(stringResource(R.string.all_save))
			}
		},
		dismissButton = {
			TextButton(onClick = onDismiss) {
				Text(stringResource(R.string.all_cancel))
			}
		}
	)

	if (pickingStart) {
		DatePickerDialog(
			initialSelection = start.toLocalDate(),
			onDismiss = { pickingStart = false },
			onDateSelected = {
				start = LocalDateTime.of(it, start.toLocalTime())
				pickingStart = false
			}
		)
	}
	if (pickingEnd) {
		DatePickerDialog(
			initialSelection = end.toLocalDate(),
			onDismiss = { pickingEnd = false },
			onDateSelected = {
				end = LocalDateTime.of(it, end.toLocalTime())
				pickingEnd = false
			}
		)
	}
	if (pickingStartTime) {
		TimePickerDialog(
			initialSelection = start.toLocalTime(),
			onDismiss = { pickingStartTime = false },
			onTimeSelected = {
				start = LocalDateTime.of(start.toLocalDate(), it)
				pickingStartTime = false
			}
		)
	}
	if (pickingEndTime) {
		TimePickerDialog(
			initialSelection = end.toLocalTime(),
			onDismiss = { pickingEndTime = false },
			onTimeSelected = {
				end = LocalDateTime.of(end.toLocalDate(), it)
				pickingEndTime = false
			}
		)
	}
	if (pickingReason) {
		AlertDialog(
			onDismissRequest = { pickingReason = false },
			title = { Text(stringResource(R.string.infocenter_absence_reason_select)) },
			text = {
				Column {
					reasons.forEach { reason ->
						Row(
							modifier = Modifier
								.fillMaxWidth()
								.clickable {
									reasonId = reason.id
									pickingReason = false
								}
								.padding(vertical = 8.dp),
							verticalAlignment = Alignment.CenterVertically
						) {
							RadioButton(
								selected = reason.id == reasonId,
								onClick = {
									reasonId = reason.id
									pickingReason = false
								}
							)
							Text(reason.longName)
						}
					}
				}
			},
			confirmButton = {
				TextButton(onClick = { pickingReason = false }) {
					Text(stringResource(R.string.all_cancel))
				}
			}
		)
	}
}

@Composable
private fun ExcuseDialog(
	absence: StudentAbsence,
	excuseStatuses: List<ExcuseStatusEntity>,
	onDismiss: () -> Unit,
	onSave: (excuseStatusId: Long, text: String) -> Unit
) {
	val available = remember(excuseStatuses) {
		excuseStatuses.filter { it.active }.ifEmpty { excuseStatuses }
	}
	var excuseStatusId by remember(absence.id) {
		mutableStateOf(absence.excuse?.excuseStatusId ?: available.firstOrNull()?.id ?: 0L)
	}
	var text by remember(absence.id) { mutableStateOf(absence.excuse?.text.orEmpty()) }

	AlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.infocenter_absence_excuse_title)) },
		text = {
			Column {
				available.forEach { status ->
					Row(
						modifier = Modifier
							.fillMaxWidth()
							.clickable { excuseStatusId = status.id }
							.padding(vertical = 8.dp),
						verticalAlignment = Alignment.CenterVertically
					) {
						RadioButton(
							selected = status.id == excuseStatusId,
							onClick = { excuseStatusId = status.id }
						)
						Text(status.longName)
					}
				}
				OutlinedTextField(
					value = text,
					onValueChange = { text = it },
					label = { Text(stringResource(R.string.infocenter_absence_excuse_text)) },
					minLines = 2,
					modifier = Modifier.fillMaxWidth()
				)
			}
		},
		confirmButton = {
			TextButton(
				enabled = excuseStatusId != 0L,
				onClick = { onSave(excuseStatusId, text) }
			) {
				Text(stringResource(R.string.all_save))
			}
		},
		dismissButton = {
			TextButton(onClick = onDismiss) {
				Text(stringResource(R.string.all_cancel))
			}
		}
	)
}

sealed interface AbsencesUiState {
	data object Loading : AbsencesUiState

	data class Success(
		val absences: Result<List<StudentAbsence>>,
		val excuseStatuses: List<ExcuseStatusEntity>,
		val absenceReasons: List<AbsenceReasonEntity> = emptyList(),
		val canAddAbsence: Boolean = false,
		val canChooseReason: Boolean = false,
		val canEditExcuse: Boolean = false
	) : AbsencesUiState {

		val isEmpty: Boolean get() = absences.getOrDefault(emptyList()).isEmpty()
	}
}
