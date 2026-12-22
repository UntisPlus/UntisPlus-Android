package com.deelabs.untisplus.ui.pages.holidays

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deelabs.untisplus.R
import com.deelabs.untisplus.ui.common.AppScaffold
import com.deelabs.untisplus.ui.functional.bottomInsets
import kotlinx.datetime.LocalDate
import org.koin.androidx.compose.koinViewModel
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Holidays(
	viewModel: HolidaysViewModel = koinViewModel()
) {
	val state by viewModel.state.collectAsStateWithLifecycle()

	AppScaffold(
		modifier = Modifier.bottomInsets(),
		topBar = {
			CenterAlignedTopAppBar(
				title = { Text(stringResource(R.string.activity_title_holidays)) },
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
				.padding(horizontal = 16.dp, vertical = 12.dp),
			verticalArrangement = Arrangement.spacedBy(12.dp)
		) {
			val active = state.currentHoliday
			val next = state.nextHoliday
			if (active != null) {
				CountdownCard(
					label = stringResource(R.string.holidays_currently),
					title = active.name.ifBlank { stringResource(R.string.holidays_unknown) },
					countdown = stringResource(R.string.holidays_days_left, active.daysRemaining ?: 0),
					range = dateRange(active.startDate, active.endDate),
					progress = (active.days - (active.daysRemaining ?: active.days)).toFloat() / active.days.coerceAtLeast(1),
				)
			} else if (next != null) {
				CountdownCard(
					label = stringResource(R.string.holidays_next),
					title = next.name.ifBlank { stringResource(R.string.holidays_unknown) },
					countdown = stringResource(R.string.holidays_in_days, next.daysUntilStart ?: 0),
					range = dateRange(next.startDate, next.endDate),
					progress = null,
				)
			} else {
				Text(stringResource(R.string.holidays_none))
			}

			val currentYear = state.schoolYears.firstOrNull { it.status == HolidayStatus.ONGOING }
			if (currentYear != null) {
				Card(modifier = Modifier.fillMaxWidth()) {
					Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
						Text(
							stringResource(R.string.holidays_school_year, currentYear.name),
							style = MaterialTheme.typography.titleSmall
						)
						Text(
							stringResource(R.string.holidays_school_year_ends_in, currentYear.daysRemaining ?: 0),
							style = MaterialTheme.typography.bodyMedium
						)
						Text(
							dateRange(currentYear.startDate, currentYear.endDate),
							style = MaterialTheme.typography.bodySmall,
							color = MaterialTheme.colorScheme.onSurfaceVariant
						)
					}
				}
			}

			Text(
				stringResource(R.string.holidays_all),
				style = MaterialTheme.typography.titleMedium,
				modifier = Modifier.padding(top = 4.dp)
			)
			val sorted = state.holidays.sortedWith(
				compareBy<HolidayItem> { it.status == HolidayStatus.PAST }
					.thenBy { if (it.status == HolidayStatus.PAST) -it.startDate.toEpochDays() else it.startDate.toEpochDays() }
			)
			if (sorted.isEmpty()) {
				Text(stringResource(R.string.holidays_none))
			} else {
				sorted.forEach { holiday ->
					ListItem(
						headlineContent = { Text(holiday.name.ifBlank { stringResource(R.string.holidays_unknown) }) },
						supportingContent = {
							Column {
								Text(dateRange(holiday.startDate, holiday.endDate))
								Text(holidayStatusText(holiday))
							}
						},
						trailingContent = {
							Text(
								stringResource(R.string.holidays_duration, holiday.days),
								style = MaterialTheme.typography.labelMedium,
								color = MaterialTheme.colorScheme.onSurfaceVariant
							)
						}
					)
					HorizontalDivider()
				}
			}

			if (state.schoolYears.isNotEmpty()) {
				Text(
					stringResource(R.string.holidays_school_years),
					style = MaterialTheme.typography.titleMedium,
					modifier = Modifier.padding(top = 8.dp)
				)
				state.schoolYears.sortedByDescending { it.startDate }.forEach { year ->
					ListItem(
						headlineContent = { Text(year.name) },
						supportingContent = { Text(dateRange(year.startDate, year.endDate)) },
						trailingContent = {
							Text(
								stringResource(R.string.holidays_duration, year.days),
								style = MaterialTheme.typography.labelMedium,
								color = MaterialTheme.colorScheme.onSurfaceVariant
							)
						}
					)
				}
			}
		}
	}
}

@Composable
private fun CountdownCard(
	label: String,
	title: String,
	countdown: String,
	range: String,
	progress: Float?,
) {
	Card(
		modifier = Modifier.fillMaxWidth(),
		colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
	) {
		Column(
			modifier = Modifier.fillMaxWidth().padding(16.dp),
			verticalArrangement = Arrangement.spacedBy(6.dp),
			horizontalAlignment = Alignment.CenterHorizontally
		) {
			Text(label, style = MaterialTheme.typography.labelLarge)
			Text(title, style = MaterialTheme.typography.headlineSmall)
			Text(countdown, style = MaterialTheme.typography.titleLarge)
			Text(range, style = MaterialTheme.typography.bodySmall)
			if (progress != null) {
				LinearProgressIndicator(
					progress = { progress.coerceIn(0f, 1f) },
					modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
				)
			}
		}
	}
}

@Composable
private fun holidayStatusText(holiday: HolidayItem): String = when (holiday.status) {
	HolidayStatus.ONGOING -> stringResource(R.string.holidays_days_left, holiday.daysRemaining ?: 0)
	HolidayStatus.UPCOMING -> stringResource(R.string.holidays_in_days, holiday.daysUntilStart ?: 0)
	HolidayStatus.PAST -> stringResource(R.string.holidays_past)
}

@Composable
private fun dateRange(from: LocalDate, to: LocalDate): String =
	if (from == to) formatDate(from)
	else "${formatDate(from)} – ${formatDate(to)}"

@Composable
private fun formatDate(date: LocalDate): String {
	val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
	return java.time.LocalDate.parse(date.toString()).format(formatter)
}
