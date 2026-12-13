package com.deelabs.untisplus.ui.pages.parentsday

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deelabs.untisplus.R
import com.deelabs.untisplus.api.model.response.ParentDayAppointmentsResult
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.parentsday.ParentDay
import com.deelabs.untisplus.api.model.untis.parentsday.ParentDayAppointment
import com.deelabs.untisplus.ui.common.AppScaffold
import kotlinx.datetime.toJavaLocalDateTime
import org.koin.androidx.compose.koinViewModel
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParentDay(
	onBack: () -> Unit = {},
	viewModel: ParentDayViewModel = koinViewModel()
) {
	val state by viewModel.state.collectAsStateWithLifecycle()

	LaunchedEffect(Unit) {
		viewModel.load()
	}

	AppScaffold(
		topBar = {
			CenterAlignedTopAppBar(
				title = { Text(stringResource(R.string.activity_title_parents_day)) },
				navigationIcon = {
					IconButton(onClick = onBack) {
						Icon(
							imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
							contentDescription = stringResource(R.string.all_back)
						)
					}
				}
			)
		}
	) { innerPadding ->
		Box(
			modifier = Modifier
				.padding(innerPadding)
				.fillMaxSize()
		) {
			when (val current = state) {
				ParentDayUiState.Loading -> CircularProgressIndicator(
					modifier = Modifier.align(Alignment.Center)
				)

				ParentDayUiState.Unavailable -> CenteredText(
					text = stringResource(R.string.parents_day_unavailable)
				)

				is ParentDayUiState.Error -> CenteredText(
					text = current.throwable.message
						?: stringResource(R.string.errormessagedictionary_generic)
				)

				is ParentDayUiState.Success -> ParentDayContent(
					result = current.result,
					masterDataRepository = viewModel.masterDataRepository
				)
			}
		}
	}
}

@Composable
private fun CenteredText(text: String) {
	Box(
		modifier = Modifier
			.fillMaxSize()
			.padding(24.dp),
		contentAlignment = Alignment.Center
	) {
		Text(
			text = text,
			textAlign = TextAlign.Center,
			style = MaterialTheme.typography.bodyLarge
		)
	}
}

@Composable
private fun ParentDayContent(
	result: ParentDayAppointmentsResult,
	masterDataRepository: com.deelabs.untisplus.data.repository.MasterDataRepository
) {
	val days = result.referencedPDays.sortedBy { it.startDateTime }
	val studentNames = result.referencedStudents.associate { it.id to it.fullName() }

	if (days.isEmpty()) {
		CenteredText(stringResource(R.string.parents_day_no_days))
		return
	}

	LazyColumn(
		modifier = Modifier.fillMaxSize(),
		contentPadding = androidx.compose.foundation.layout.PaddingValues(
			horizontal = 16.dp,
			vertical = 8.dp
		),
		verticalArrangement = Arrangement.spacedBy(8.dp)
	) {
		days.forEach { day ->
			val appointments = result.appointments[day.id.toString()]
				.orEmpty()
				.sortedBy { it.startDateTime }

			item(key = "day-${day.id}") {
				ParentDayHeader(day = day)
			}

			if (appointments.isEmpty()) {
				item(key = "empty-${day.id}") {
					Text(
						text = stringResource(R.string.parents_day_empty),
						style = MaterialTheme.typography.bodyMedium,
						modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
					)
				}
			} else {
				items(appointments, key = { "appointment-${it.id}" }) { appointment ->
					ParentDayAppointmentCard(
						appointment = appointment,
						studentNames = studentNames,
						teacherName = masterDataRepository.getLongName(
							appointment.teacherId,
							ElementType.TEACHER
						),
						roomName = masterDataRepository.getLongName(
							appointment.roomId,
							ElementType.ROOM
						),
						subjectNames = appointment.studentSubjects
							.flatMap { it.subjectIds }
							.distinct()
							.map { masterDataRepository.getLongName(it, ElementType.SUBJECT) }
					)
				}
			}
		}
	}
}

@Composable
private fun ParentDayHeader(day: ParentDay) {
	val dateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
	val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
	val start = day.startDateTime.toJavaLocalDateTime()
	val end = day.endDateTime.toJavaLocalDateTime()

	Column(modifier = Modifier.padding(top = 8.dp)) {
		Text(
			text = day.name.ifBlank { dateFormatter.format(start) },
			style = MaterialTheme.typography.titleMedium
		)
		if (start.toLocalDate() == end.toLocalDate()) {
			Text(
				text = dateFormatter.format(start),
				style = MaterialTheme.typography.bodySmall
			)
		}
		Text(
			text = stringResource(
				R.string.parents_day_time_range,
				timeFormatter.format(start),
				timeFormatter.format(end)
			),
			style = MaterialTheme.typography.bodySmall
		)
	}
}

@Composable
private fun ParentDayAppointmentCard(
	appointment: ParentDayAppointment,
	studentNames: Map<Long, String>,
	teacherName: String,
	roomName: String,
	subjectNames: List<String>
) {
	val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
	val start = appointment.startDateTime.toJavaLocalDateTime()
	val end = appointment.endDateTime.toJavaLocalDateTime()

	Card(modifier = Modifier.fillMaxWidth()) {
		Column(
			modifier = Modifier.padding(12.dp),
			verticalArrangement = Arrangement.spacedBy(2.dp)
		) {
			Text(
				text = stringResource(
					R.string.parents_day_time_range,
					timeFormatter.format(start),
					timeFormatter.format(end)
				) + if (appointment.cancelled) " · " + stringResource(R.string.parents_day_cancelled) else "",
				style = MaterialTheme.typography.titleSmall,
				color = if (appointment.cancelled) MaterialTheme.colorScheme.error
				else MaterialTheme.colorScheme.onSurface
			)
			Text(stringResource(R.string.parents_day_teacher, teacherName))
			Text(stringResource(R.string.parents_day_room, roomName))
			if (subjectNames.isNotEmpty()) {
				Text(stringResource(R.string.parents_day_subjects, subjectNames.joinToString(", ")))
			}
			val names = appointment.studentSubjects
				.mapNotNull { studentNames[it.studentId] }
				.distinct()
			if (names.isNotEmpty()) {
				Text(stringResource(R.string.parents_day_students, names.joinToString(", ")))
			}
		}
	}
}
