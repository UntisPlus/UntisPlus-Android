package com.deelabs.untisplus.ui.pages.settings.fragments

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deelabs.untisplus.R
import com.deelabs.untisplus.data.repository.DeviceCalendarInfo
import com.deelabs.untisplus.ui.pages.settings.DeviceCalendarsViewModel
import com.sapuseven.compose.protostore.ui.preferences.PreferenceGroup
import org.koin.androidx.compose.koinViewModel

@Composable
fun SettingsCategoryDeviceCalendars(viewModel: DeviceCalendarsViewModel = koinViewModel()) {
	val calendars by viewModel.calendars.collectAsStateWithLifecycle()
	val hasPermission by viewModel.hasPermission.collectAsStateWithLifecycle()
	val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
	val colorOverrides by viewModel.colorOverrides.collectAsStateWithLifecycle()
	var colorTarget by remember { mutableStateOf<DeviceCalendarInfo?>(null) }

	val permissionLauncher = rememberLauncherForActivityResult(
		ActivityResultContracts.RequestPermission()
	) {
		viewModel.refresh()
	}

	PreferenceGroup(stringResource(R.string.preference_timetable_device_calendars_manage)) {
		Text(stringResource(R.string.preference_timetable_device_calendars_color_hint))

		if (!hasPermission) {
			ListItem(
				headlineContent = { Text(stringResource(R.string.preference_timetable_device_calendars_permission)) },
				leadingContent = {
					Icon(painter = painterResource(R.drawable.all_calendar), contentDescription = null)
				},
				trailingContent = {
					TextButton(onClick = { permissionLauncher.launch(Manifest.permission.READ_CALENDAR) }) {
						Text(stringResource(R.string.preference_timetable_device_calendars_permission_grant))
					}
				}
			)
		} else if (calendars.isEmpty()) {
			ListItem(
				headlineContent = { Text(stringResource(R.string.preference_timetable_device_calendars_empty)) }
			)
		} else {
			calendars.forEach { calendar ->
				val selected = calendar.id in selectedIds
				val effectiveColor = colorOverrides[calendar.id] ?: calendar.color
				ListItem(
					headlineContent = { Text(calendar.name) },
					supportingContent = calendar.accountName?.let { { Text(it) } },
					leadingContent = {
						Box(
							modifier = Modifier
								.size(24.dp)
								.background(Color(effectiveColor), CircleShape)
								.clickable { colorTarget = calendar }
						)
					},
					trailingContent = {
						Switch(
							checked = selected,
							onCheckedChange = { viewModel.setSelected(calendar.id, it) }
						)
					}
				)
			}
		}
	}

	colorTarget?.let { calendar ->
		val palette = listOf(
			0xFF00897B.toInt(), 0xFFE53935.toInt(), 0xFF8E24AA.toInt(), 0xFF1E88E5.toInt(),
			0xFF43A047.toInt(), 0xFFFDD835.toInt(), 0xFFFB8C00.toInt(), 0xFF6D4C41.toInt(),
		)
		AlertDialog(
			onDismissRequest = { colorTarget = null },
			title = { Text(stringResource(R.string.preference_timetable_device_calendars_color, calendar.name)) },
			text = {
				Row(
					horizontalArrangement = Arrangement.spacedBy(12.dp),
				) {
					palette.forEach { color ->
						Box(
							modifier = Modifier
								.size(40.dp)
								.background(Color(color), CircleShape)
								.clickable {
									viewModel.setColor(calendar.id, color)
									colorTarget = null
								}
						)
					}
				}
			},
			confirmButton = {
				TextButton(onClick = { colorTarget = null }) {
					Text(stringResource(android.R.string.cancel))
				}
			}
		)
	}
}
