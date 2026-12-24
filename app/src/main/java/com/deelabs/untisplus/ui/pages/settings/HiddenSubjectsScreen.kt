package com.deelabs.untisplus.ui.pages.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.deelabs.untisplus.R
import com.deelabs.untisplus.ui.common.AppScaffold
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HiddenSubjectsScreen(
	navController: NavHostController,
	viewModel: HiddenSubjectsViewModel = koinViewModel(),
) {
	val allSubjects by viewModel.masterDataRepository.allSubjects.collectAsStateWithLifecycle()
	val personalSubjectIds by viewModel.masterDataRepository.personalSubjectIds.collectAsStateWithLifecycle()
	val subjects = remember(allSubjects, personalSubjectIds) {
		if (personalSubjectIds.isNotEmpty()) allSubjects.filter { it.id in personalSubjectIds } else allSubjects
	}
	var search by remember { mutableStateOf("") }
	val visibleSubjects = remember(subjects, search) {
		val q = search.trim()
		if (q.isBlank()) subjects else subjects.filter { name ->
			viewModel.masterDataRepository.getLongName(name).contains(q, true) ||
				viewModel.masterDataRepository.getShortName(name).contains(q, true)
		}
	}
	val settings by viewModel.userSettingsRepository.getSettings().collectAsStateWithLifecycle(null)
	val hidden = settings?.hiddenSubjectsList?.toSet().orEmpty()
	val scope = rememberCoroutineScope()

	fun setHidden(subjectId: Long, hide: Boolean) {
		scope.launch {
			viewModel.userSettingsRepository.updateSettings {
				val current = hiddenSubjectsList.toMutableList()
				if (hide) {
					if (subjectId !in current) current.add(subjectId)
				} else {
					current.removeAll { it == subjectId }
				}
				clearHiddenSubjects()
				addAllHiddenSubjects(current)
			}
		}
	}

	AppScaffold(
		topBar = {
			CenterAlignedTopAppBar(
				title = { Text(stringResource(R.string.preference_timetable_hidden_subjects)) },
				navigationIcon = {
					IconButton(onClick = { navController.navigateUp() }) {
						Icon(
							imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
							contentDescription = stringResource(R.string.all_back)
						)
					}
				}
			)
		}
	) { innerPadding ->
		Column(
			modifier = Modifier.padding(innerPadding).fillMaxSize(),
		) {
			Text(
				stringResource(R.string.preference_timetable_hidden_subjects_desc),
				modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
				style = MaterialTheme.typography.bodyMedium
			)
			OutlinedTextField(
				value = search,
				onValueChange = { search = it },
				label = { Text(stringResource(R.string.infocenter_messages_search_recipients)) },
				singleLine = true,
				modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
			)
			if (visibleSubjects.isEmpty()) {
				Text(
					stringResource(R.string.preference_timetable_hidden_subjects_empty),
					modifier = Modifier.padding(16.dp)
				)
			} else {
				LazyColumn {
					items(visibleSubjects, key = { it.id }) { subject ->
						val name = viewModel.masterDataRepository.getLongName(subject)
						Row(
							modifier = Modifier
								.fillMaxWidth()
								.clickable { setHidden(subject.id, subject.id !in hidden) }
								.padding(horizontal = 16.dp, vertical = 8.dp),
							verticalAlignment = Alignment.CenterVertically
						) {
							Text(name, modifier = Modifier.weight(1f))
							Checkbox(
								checked = subject.id in hidden,
								onCheckedChange = { setHidden(subject.id, it) }
							)
						}
						HorizontalDivider()
					}
				}
			}
		}
	}
}
