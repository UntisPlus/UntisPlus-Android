package com.deelabs.untisplus.ui.pages.teacherabsences

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deelabs.untisplus.R
import com.deelabs.untisplus.ui.common.AppScaffold
import com.deelabs.untisplus.ui.dialogs.DatePickerDialog
import com.deelabs.untisplus.ui.functional.bottomInsets
import com.deelabs.untisplus.data.repository.MasterDataRepository
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/** Local-only teacher absence tracker using official-direct WebUntis data. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherAbsencesLocal(
	viewModel: LocalTeacherAbsencesViewModel = koinViewModel()
) {
	val state by viewModel.state.collectAsStateWithLifecycle()
	val masterDataRepository: MasterDataRepository = koinInject()
	val personalClassIds by masterDataRepository.personalClassIds.collectAsStateWithLifecycle()
	val allowedClassIds = remember(personalClassIds, masterDataRepository.userData) {
		personalClassIds + masterDataRepository.userData?.user?.userData?.klassenIds.orEmpty()
	}
	var pickingFrom by remember { mutableStateOf(false) }
	var pickingTo by remember { mutableStateOf(false) }

	AppScaffold(
		modifier = Modifier.bottomInsets(),
		topBar = {
			CenterAlignedTopAppBar(
				title = { Text(stringResource(R.string.activity_title_teacher_absences_local)) },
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
		Column(
			modifier = Modifier
				.padding(innerPadding)
				.fillMaxSize()
				.verticalScroll(rememberScrollState())
				.padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp)
		) {
			when {
				state.reports.isNotEmpty() -> {
					TextButton(onClick = viewModel::backToSetup) {
						Text(stringResource(R.string.teacher_absences_back))
					}
					state.reports.forEach { entry ->
						Text(
							text = stringResource(R.string.teacher_absences_report_for, entry.label),
							style = androidx.compose.material3.MaterialTheme.typography.titleMedium
						)
						ReportDashboard(entry = entry)
					}
				}

				else -> {
					ReportSetup(
						options = state.options,
						loadingOptions = state.loadingOptions,
						optionsError = state.optionsError,
						selectedMode = state.selectedMode,
						searchQuery = state.searchQuery,
						selectedTarget = state.selectedTarget,
						selectedDataSource = state.selectedDataSource,
						schoolYears = state.schoolYears,
						selectedYears = state.selectedYears,
						customRange = state.customRange,
						from = state.from,
						to = state.to,
						invalidRange = state.invalidRange,
						tooManyYears = state.tooManyYears,
						loadingReport = state.loadingReport,
						reportError = state.reportError,
						failedYears = state.failedYears,
						onModeSelected = viewModel::selectMode,
						onSearchChanged = viewModel::setSearchQuery,
						onTargetSelected = viewModel::selectTarget,
						onChangeTarget = viewModel::clearTarget,
						onDataSourceSelected = {},
						onYearToggled = viewModel::toggleYear,
						onUseSchoolYears = viewModel::useSchoolYears,
						onUseCustomRange = viewModel::useCustomRange,
						onPickFrom = { pickingFrom = true },
						onPickTo = { pickingTo = true },
						onRun = viewModel::runReport,
						onRetryOptions = viewModel::retryOptions,
						allowedClassIds = allowedClassIds,
						showStudentMode = true,
						showDataSource = false,
					)
				}
			}
		}
	}

	if (pickingFrom) {
		DatePickerDialog(
			initialSelection = state.from,
			onDismiss = { pickingFrom = false },
			onDateSelected = { viewModel.setFrom(it); pickingFrom = false }
		)
	}
	if (pickingTo) {
		DatePickerDialog(
			initialSelection = state.to,
			onDismiss = { pickingTo = false },
			onDateSelected = { viewModel.setTo(it); pickingTo = false }
		)
	}
}
