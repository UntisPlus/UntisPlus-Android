package com.deelabs.untisplus.ui.pages.holidays

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deelabs.untisplus.R
import com.deelabs.untisplus.ui.common.AppScaffold
import com.deelabs.untisplus.ui.functional.bottomInsets
import org.koin.androidx.compose.koinViewModel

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
			if (state.loading) {
				LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
				Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
					CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
					Text(stringResource(R.string.holidays_loading), style = MaterialTheme.typography.bodyMedium)
				}
			} else {
			val next = state.nextFerien
			val current = state.currentStretch
			val holidayColors = CardDefaults.cardColors(
				containerColor = MaterialTheme.colorScheme.primaryContainer,
				contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
			)

			if (current != null) {
				Card(modifier = Modifier.fillMaxWidth(), colors = holidayColors) {
					Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
						Text(stringResource(R.string.holidays_currently), style = MaterialTheme.typography.labelLarge)
						Text(current.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
						Text(
							pluralStringResource(R.plurals.holidays_school_days_left, state.schoolDaysUntilNextFerien, state.schoolDaysUntilNextFerien),
							style = MaterialTheme.typography.titleLarge,
							fontWeight = FontWeight.Bold
						)
						Text(current.label, style = MaterialTheme.typography.bodyMedium)
					}
				}
			} else if (next != null) {
				Card(modifier = Modifier.fillMaxWidth(), colors = holidayColors) {
					Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
						Row(verticalAlignment = Alignment.Bottom) {
							Text(stringResource(R.string.holidays_still) + " ", style = MaterialTheme.typography.titleLarge)
							Text(
								state.schoolDaysUntilNextFerien.toString(),
								style = MaterialTheme.typography.displaySmall,
								fontWeight = FontWeight.Bold,
								color = MaterialTheme.colorScheme.primary
							)
							Text(" " + pluralStringResource(R.plurals.holidays_school_days, state.schoolDaysUntilNextFerien, state.schoolDaysUntilNextFerien), style = MaterialTheme.typography.titleLarge)
						}
						Text(stringResource(R.string.holidays_until, next.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
						Text(next.label, style = MaterialTheme.typography.bodyMedium)
					}
				}
			} else {
				Text(stringResource(R.string.holidays_none))
			}

			val currentYear = state.schoolYears.firstOrNull { it.status == HolidayStatus.ONGOING }
			if (currentYear != null) {
				Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
					Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
						Text(stringResource(R.string.holidays_school_year, currentYear.name), style = MaterialTheme.typography.titleSmall)
						Text("${(currentYear.progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
					}
					LinearProgressIndicator(progress = { currentYear.progress }, modifier = Modifier.fillMaxWidth())
					Text(
						stringResource(R.string.holidays_school_year_ends_in, currentYear.daysRemaining ?: 0),
						style = MaterialTheme.typography.bodySmall,
						color = MaterialTheme.colorScheme.onSurfaceVariant
					)
				}
			}

			Text(stringResource(R.string.holidays_all), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
			if (state.stretches.isEmpty()) {
				Text(stringResource(R.string.holidays_none))
			} else {
				state.stretches.forEach { stretch ->
					ListItem(
						headlineContent = { Text(stretch.title) },
						supportingContent = {
							Column {
								Text(stretch.label)
								Text(stringResource(kindLabelRes(stretch.kind)), style = MaterialTheme.typography.labelSmall)
							}
						},
						trailingContent = {
							Text(
								stringResource(R.string.holidays_duration, stretch.length),
								style = MaterialTheme.typography.labelMedium,
								color = MaterialTheme.colorScheme.onSurfaceVariant
							)
						}
					)
					HorizontalDivider()
				}
			}

			if (state.schoolYears.isNotEmpty()) {
				Text(stringResource(R.string.holidays_school_years), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
				state.schoolYears.sortedByDescending { it.startDate }.forEach { year ->
					ListItem(
						headlineContent = { Text(year.name) },
						supportingContent = { Text(stringResource(R.string.holidays_duration, year.days)) },
						trailingContent = {
							Text("${(year.progress * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
						}
					)
				}
			}
			}
		}
	}
}

@Composable
private fun kindLabelRes(kind: FreeKind): Int = when (kind) {
	FreeKind.FERIEN -> R.string.holidays_kind_ferien
	FreeKind.FEIERTAG -> R.string.holidays_kind_public
	FreeKind.BRUECKENTAG -> R.string.holidays_kind_bridge
	FreeKind.SCHULFREI -> R.string.holidays_kind_free
	FreeKind.WOCHENENDE -> R.string.holidays_kind_weekend
}
