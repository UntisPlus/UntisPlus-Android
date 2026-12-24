package com.deelabs.untisplus.ui.pages.settings.fragments

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.toRoute
import com.sapuseven.compose.protostore.ui.preferences.NumericInputPreference
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.compose.protostore.ui.preferences.PreferenceGroup
import com.sapuseven.compose.protostore.ui.preferences.RangeInputPreference
import com.sapuseven.compose.protostore.ui.preferences.SwitchPreference
import com.deelabs.untisplus.R
import com.deelabs.untisplus.ui.navigation.AppRoutes
import com.deelabs.untisplus.ui.pages.settings.SettingsScreenViewModel
import com.deelabs.untisplus.ui.preferences.ElementPickerPreference
import kotlin.math.roundToInt

@Composable
fun SettingsCategoryTimetable(navController: NavController, viewModel: SettingsScreenViewModel) {
	val args = viewModel.savedStateHandle.toRoute<AppRoutes.Settings.Timetable>()

	SwitchPreference(
		title = { Text(stringResource(R.string.preference_timetable_show_full_teacher_names)) },
		summary = { Text(stringResource(R.string.preference_timetable_show_full_teacher_names_desc)) },
		leadingContent = {
			Icon(
				painter = painterResource(id = R.drawable.all_teachers),
				contentDescription = null
			)
		},
		settingsRepository = viewModel.userSettingsRepository,
		value = { it.timetableShowFullNamesTeachers },
		onValueChange = { timetableShowFullNamesTeachers = it }
	)

	SwitchPreference(
		title = { Text(stringResource(R.string.preference_timetable_show_full_student_names)) },
		summary = { Text(stringResource(R.string.preference_timetable_show_full_student_names_desc)) },
		leadingContent = {
			Icon(
				painter = painterResource(id = R.drawable.all_teachers),
				contentDescription = null
			)
		},
		settingsRepository = viewModel.userSettingsRepository,
		value = { it.timetableShowFullNamesStudents },
		onValueChange = { timetableShowFullNamesStudents = it }
	)

	Preference(
		title = { Text(stringResource(R.string.preference_timetable_hidden_subjects)) },
		summary = { Text(stringResource(R.string.preference_timetable_hidden_subjects_desc)) },
		onClick = { navController.navigate(AppRoutes.Settings.HiddenSubjects) },
		leadingContent = {
			Icon(
				painter = painterResource(id = R.drawable.all_subject),
				contentDescription = null
			)
		}
	)

	Preference(
		title = { Text(stringResource(R.string.preference_timetable_imported_calendars_manage)) },
		summary = { Text(stringResource(R.string.preference_timetable_imported_calendars_manage_desc)) },
		onClick = { navController.navigate(AppRoutes.Settings.ImportedCalendars) },
		leadingContent = {
			Icon(
				painter = painterResource(id = R.drawable.settings_timetable_range),
				contentDescription = null
			)
		}
	)

	SwitchPreference(
		title = { Text(stringResource(R.string.preference_timetable_imported_calendars_show)) },
		summary = { Text(stringResource(R.string.preference_timetable_imported_calendars_show_desc)) },
		leadingContent = {
			Icon(
				painter = painterResource(id = R.drawable.settings_timetable_range),
				contentDescription = null
			)
		},
		settingsRepository = viewModel.userSettingsRepository,
		value = { it.timetableShowImportedCalendars },
		onValueChange = { timetableShowImportedCalendars = it }
	)

	Preference(
		title = { Text(stringResource(R.string.preference_timetable_device_calendars_manage)) },
		summary = { Text(stringResource(R.string.preference_timetable_device_calendars_manage_desc)) },
		onClick = { navController.navigate(AppRoutes.Settings.DeviceCalendars) },
		leadingContent = {
			Icon(
				painter = painterResource(id = R.drawable.settings_timetable_range),
				contentDescription = null
			)
		}
	)

	SwitchPreference(
		title = { Text(stringResource(R.string.preference_timetable_device_calendars_show)) },
		summary = { Text(stringResource(R.string.preference_timetable_device_calendars_show_desc)) },
		leadingContent = {
			Icon(
				painter = painterResource(id = R.drawable.settings_timetable_range),
				contentDescription = null
			)
		},
		settingsRepository = viewModel.userSettingsRepository,
		value = { it.timetableShowDeviceCalendars },
		onValueChange = { timetableShowDeviceCalendars = it }
	)

	if (viewModel.canUseCalendar) {
		Preference(
			title = { Text(stringResource(R.string.preference_timetable_calendar_manage)) },
			summary = { Text(stringResource(R.string.preference_timetable_calendar_subscription_desc)) },
			onClick = { navController.navigate(AppRoutes.Settings.Calendar) },
			leadingContent = {
				Icon(
					painter = painterResource(id = R.drawable.settings_timetable_range),
					contentDescription = null
				)
			}
		)
	}

	ElementPickerPreference(
		title = { Text(stringResource(R.string.preference_timetable_personal_timetable)) },
		leadingContent = {
			Icon(
				painter = painterResource(id = R.drawable.settings_account_personal),
				contentDescription = null
			)
		},
		settingsRepository = viewModel.userSettingsRepository,
		value = { it.timetablePersonalTimetable },
		onValueChange = { timetablePersonalTimetable = it },
		masterDataRepository = viewModel.masterDataRepository,
		highlight = args.highlightTitle == R.string.preference_timetable_personal_timetable,
	)

	SwitchPreference(
		title = { Text(stringResource(R.string.preference_timetable_hide_timestamps)) },
		summary = { Text(stringResource(R.string.preference_timetable_hide_timestamps_desc)) },
		leadingContent = {
			Icon(
				painter = painterResource(id = R.drawable.settings_hide_timestamps),
				contentDescription = null
			)
		},
		settingsRepository = viewModel.userSettingsRepository,
		value = { it.timetableHideTimeStamps },
		onValueChange = { timetableHideTimeStamps = it }
	)

	SwitchPreference(
		title = { Text(stringResource(R.string.preference_timetable_hide_cancelled)) },
		leadingContent = {
			Icon(
				painter = painterResource(id = R.drawable.settings_hide_cancelled),
				contentDescription = null
			)
		},
		settingsRepository = viewModel.userSettingsRepository,
		value = { it.timetableHideCancelled },
		onValueChange = { timetableHideCancelled = it }
	)

	SwitchPreference(
		title = { Text(stringResource(R.string.preference_timetable_substitutions_irregular)) },
		summary = { Text(stringResource(R.string.preference_timetable_substitutions_irregular_desc)) },
		leadingContent = {
			Icon(
				painter = painterResource(id = R.drawable.settings_detect_irregular),
				contentDescription = null
			)
		},
		settingsRepository = viewModel.userSettingsRepository,
		value = { it.timetableSubstitutionsIrregular },
		onValueChange = { timetableSubstitutionsIrregular = it }
	)

	SwitchPreference(
		title = { Text(stringResource(R.string.preference_timetable_zoom_gesture)) },
		leadingContent = {
			Icon(
				painter = painterResource(id = R.drawable.settings_zoom_gesture),
				contentDescription = null
			)
		},
		settingsRepository = viewModel.userSettingsRepository,
		value = { it.timetableZoomEnabled },
		onValueChange = { timetableZoomEnabled = it }
	)

	NumericInputPreference(
		title = { Text(stringResource(R.string.preference_timetable_zoom_level)) },
		leadingContent = {
			Icon(
				painter = painterResource(R.drawable.settings_zoom_level),
				contentDescription = null
			)
		},
		unit = "%",
		settingsRepository = viewModel.userSettingsRepository,
		value = { (it.timetableZoomLevel * 100).roundToInt().coerceIn(75, 200) },
		onValueChange = { timetableZoomLevel = it.coerceIn(75, 200) / 100f }
	)

	/* Not supported due to reliability issues
	SwitchPreference(
		title = { Text(stringResource(R.string.preference_timetable_background_irregular)) },
		summary = { Text(stringResource(R.string.preference_timetable_background_irregular_desc)) },
		leadingContent = {
			Icon(
				painter = painterResource(id = R.drawable.settings_background_irregular),
				contentDescription = null
			)
		},
		enabledCondition = { it.timetableSubstitutionsIrregular },
		settingsRepository = viewModel.repository,
		value = { it.timetableBackgroundIrregular },
		onValueChange = { timetableBackgroundIrregular = it }
	)*/

	PreferenceGroup(stringResource(id = R.string.preference_category_display_options)) {
		RangeInputPreference(
			title = { Text(stringResource(R.string.preference_timetable_range)) },
			leadingContent = {
				Icon(
					painter = painterResource(id = R.drawable.settings_timetable_range),
					contentDescription = null
				)
			},
			settingsRepository = viewModel.userSettingsRepository,
			value = { it.timetableRange },
			onValueChange = { timetableRange = it }
		)

		SwitchPreference(
			title = { Text(stringResource(R.string.preference_timetable_range_index_reset)) },
			summary = { Text(stringResource(R.string.preference_timetable_range_index_reset_desc)) },
			leadingContent = {
				Icon(
					painter = painterResource(id = R.drawable.settings_timetable_range_reset),
					contentDescription = null
				)
			},
			settingsRepository = viewModel.userSettingsRepository,
			value = { it.timetableRangeIndexReset },
			onValueChange = { timetableRangeIndexReset = it }
		)

		/*SwitchPreference
		enabled = false,
		key = preference_timetable_range_hide_outside,
		summary = (not implemented),
		title = Hide lessons outside specified range" */
	}

	PreferenceGroup(stringResource(id = R.string.preference_category_timetable_item_appearance)) {
		NumericInputPreference(
			title = { Text(stringResource(R.string.preference_timetable_item_padding)) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_padding),
					contentDescription = null
				)
			},
			unit = "dp",
			settingsRepository = viewModel.userSettingsRepository,
			value = { it.timetableItemPadding },
			onValueChange = { timetableItemPadding = it }
		)

		NumericInputPreference(
			title = { Text(stringResource(R.string.preference_timetable_item_corner_radius)) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_rounded_corner),
					contentDescription = null
				)
			},
			unit = "dp",
			settingsRepository = viewModel.userSettingsRepository,
			value = { it.timetableItemCornerRadius },
			onValueChange = { timetableItemCornerRadius = it }
		)
	}

	PreferenceGroup(stringResource(id = R.string.preference_category_timetable_lesson_text)) {
		SwitchPreference(
			title = { Text(stringResource(R.string.preference_timetable_centered_lesson_info)) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_align_center),
					contentDescription = null
				)
			},
			settingsRepository = viewModel.userSettingsRepository,
			value = { it.timetableCenteredLessonInfo },
			onValueChange = { timetableCenteredLessonInfo = it }
		)

		SwitchPreference(
			title = { Text(stringResource(R.string.preference_timetable_bold_lesson_name)) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_format_bold),
					contentDescription = null
				)
			},
			settingsRepository = viewModel.userSettingsRepository,
			value = { it.timetableBoldLessonName },
			onValueChange = { timetableBoldLessonName = it }
		)

		NumericInputPreference(
			title = { Text(stringResource(R.string.preference_timetable_lesson_name_font_size)) },
			leadingContent = {
				Icon(
					painter = painterResource(R.drawable.settings_timetable_font_size),
					contentDescription = null
				)
			},
			unit = "sp",
			settingsRepository = viewModel.userSettingsRepository,
			value = { it.timetableLessonNameFontSize },
			onValueChange = { timetableLessonNameFontSize = it }
		)

		NumericInputPreference(
			title = { Text(stringResource(R.string.preference_timetable_lesson_info_font_size)) },
			leadingContent = {
				Icon(
					painter = painterResource(id = R.drawable.settings_timetable_font_size),
					contentDescription = null
				)
			},
			unit = "sp",
			settingsRepository = viewModel.userSettingsRepository,
			value = { it.timetableLessonInfoFontSize },
			onValueChange = { timetableLessonInfoFontSize = it }
		)
	}
}

