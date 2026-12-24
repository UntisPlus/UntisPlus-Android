package com.deelabs.untisplus.ui.pages.lessoncontent

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deelabs.untisplus.R
import com.deelabs.untisplus.ui.common.AppScaffold
import com.deelabs.untisplus.ui.dialogs.DatePickerDialog
import com.deelabs.untisplus.ui.functional.bottomInsets
import org.koin.androidx.compose.koinViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonContent(
	viewModel: LessonContentViewModel = koinViewModel()
) {
	val state by viewModel.state.collectAsStateWithLifecycle()
	var pickingFrom by remember { mutableStateOf(false) }
	var pickingTo by remember { mutableStateOf(false) }
	var editText by remember { mutableStateOf("") }

	val visible = remember(state.entries, state.searchQuery) {
		val q = state.searchQuery.trim()
		if (q.isBlank()) state.entries
		else state.entries.filter { entry ->
			listOf(entry.subject, entry.classes, entry.teachers, entry.topic).any { it.contains(q, ignoreCase = true) }
		}
	}

	AppScaffold(
		modifier = Modifier.bottomInsets(),
		topBar = {
			CenterAlignedTopAppBar(
				title = { Text(stringResource(R.string.activity_title_lesson_content)) },
				navigationIcon = {
					IconButton(onClick = viewModel::goBack) {
						Icon(
							imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
							contentDescription = stringResource(R.string.all_back)
						)
					}
				}
			)
		}
	) { innerPadding ->
		Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
			if (state.children.isNotEmpty()) {
				Row(
					modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
					horizontalArrangement = Arrangement.spacedBy(8.dp)
				) {
					state.children.forEach { (childId, name) ->
						FilterChip(
							selected = state.selectedChildId == childId,
							onClick = { viewModel.selectChild(childId) },
							label = { Text(name) }
						)
					}
				}
			}
			if (state.schoolYears.isNotEmpty()) {
				Row(
					modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
					horizontalArrangement = Arrangement.spacedBy(8.dp)
				) {
					state.schoolYears.forEach { year ->
						FilterChip(
							selected = state.selectedYear == year.name,
							onClick = { viewModel.selectYear(year.name) },
							label = { Text(year.name) }
						)
					}
				}
			}
			Row(
				modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
				horizontalArrangement = Arrangement.spacedBy(8.dp),
				verticalAlignment = Alignment.CenterVertically
			) {
				TextButton(onClick = { pickingFrom = true }) {
					Text(state.from?.formatShort().orEmpty())
				}
				Text("–")
				TextButton(onClick = { pickingTo = true }) {
					Text(state.to?.formatShort().orEmpty())
				}
				Button(onClick = viewModel::reload) { Text(stringResource(R.string.class_register_search)) }
			}
			OutlinedTextField(
				value = state.searchQuery,
				onValueChange = viewModel::setSearchQuery,
				label = { Text(stringResource(R.string.lesson_content_search)) },
				singleLine = true,
				modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
			)
			state.warning?.let {
				Text(it, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
			}
			state.error?.let {
				Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
			}
			when {
				state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
				visible.isEmpty() -> Text(stringResource(R.string.lesson_content_empty), modifier = Modifier.padding(16.dp))
				else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
					val byMonth = visible.groupBy { java.time.YearMonth.from(it.date) }
						.toSortedMap(compareByDescending { it })
					byMonth.forEach { (month, monthEntries) ->
						stickyHeader {
							Text(
								month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
								style = MaterialTheme.typography.titleSmall,
								color = MaterialTheme.colorScheme.primary,
								modifier = Modifier.fillMaxWidth()
									.padding(horizontal = 16.dp, vertical = 8.dp)
							)
						}
						items(monthEntries, key = { it.periodId }) { entry ->
							ListItem(
								headlineContent = {
									Text(
										listOfNotNull(
											entry.lesson.takeIf { it.isNotBlank() } ?: entry.subject.takeIf { it.isNotBlank() },
											entry.date.formatShort(),
											entry.time.takeIf { it.isNotBlank() }
										).joinToString(" · ")
									)
								},
								supportingContent = {
									Column {
										if (entry.subject.isNotBlank() && entry.lesson.isNotBlank()) {
											Text(entry.subject, style = MaterialTheme.typography.labelMedium)
										}
										Text(entry.topic)
										val info = listOfNotNull(entry.classes.takeIf { it.isNotBlank() }, entry.teachers.takeIf { it.isNotBlank() }).joinToString(" · ")
										if (info.isNotBlank()) Text(info, style = MaterialTheme.typography.bodySmall)
									}
								},
								trailingContent = {
									if (entry.canWrite) {
										IconButton(onClick = {
											editText = entry.topic
											viewModel.startEdit(entry)
										}) {
											Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.all_lessontopic_edit))
										}
									}
								},
								modifier = Modifier.clickable {
									if (entry.canWrite) {
										editText = entry.topic
										viewModel.startEdit(entry)
									}
								}
							)
						}
					}
					if (state.hasMore && state.searchQuery.isBlank()) {
						item(key = "load-more") {
							LaunchedEffect(Unit) { viewModel.loadMore() }
							Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
								if (state.loadingMore) CircularProgressIndicator()
							}
						}
					}
				}
			}
		}
	}

	if (pickingFrom) {
		DatePickerDialog(
			initialSelection = state.from ?: java.time.LocalDate.now(),
			onDismiss = { pickingFrom = false },
			onDateSelected = { viewModel.setFrom(LocalDate.parse(it.toString())); pickingFrom = false }
		)
	}
	if (pickingTo) {
		DatePickerDialog(
			initialSelection = state.to ?: java.time.LocalDate.now(),
			onDismiss = { pickingTo = false },
			onDateSelected = { viewModel.setTo(LocalDate.parse(it.toString())); pickingTo = false }
		)
	}

	state.editing?.let { entry ->
		AlertDialog(
			onDismissRequest = viewModel::dismissEdit,
			title = { Text(stringResource(R.string.all_lessontopic_edit)) },
			text = {
				OutlinedTextField(
					value = editText,
					onValueChange = { editText = it },
					label = { Text(stringResource(R.string.all_lessontopic)) },
					modifier = Modifier.fillMaxWidth()
				)
			},
			confirmButton = {
				TextButton(onClick = { viewModel.saveTopic(editText) }, enabled = !state.saving) {
					Text(stringResource(R.string.all_save))
				}
			},
			dismissButton = {
				TextButton(onClick = viewModel::dismissEdit) { Text(stringResource(R.string.all_cancel)) }
			}
		)
	}
}

@Composable
private fun LocalDate.formatShort(): String {
	val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)
	return java.time.LocalDate.parse(toString()).format(formatter)
}
