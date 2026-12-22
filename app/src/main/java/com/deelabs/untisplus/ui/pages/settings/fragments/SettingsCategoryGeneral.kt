package com.deelabs.untisplus.ui.pages.settings.fragments

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.sapuseven.compose.protostore.ui.preferences.Preference
import com.sapuseven.compose.protostore.ui.preferences.PreferenceGroup
import com.sapuseven.compose.protostore.ui.preferences.SwitchPreference
import com.sapuseven.compose.protostore.ui.preferences.WeekRangePreference
import com.deelabs.untisplus.R
import com.deelabs.untisplus.activities.AutoMuteConfigurationActivity
import com.deelabs.untisplus.services.AutoMuteServiceZenRuleImpl
import com.deelabs.untisplus.ui.navigation.AppRoutes
import com.deelabs.untisplus.ui.pages.settings.SettingsScreenViewModel
import com.deelabs.untisplus.ui.pages.settings.automute.AutoMuteSettingsViewModel.Companion.EXTRA_USER_ID
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@SuppressLint("InlinedApi")
@Composable
fun SettingsCategoryGeneral(navController: NavController, viewModel: SettingsScreenViewModel) {
	/* PreferenceGroup(stringResource(id = R.string.preference_category_general_behaviour)) {
	// Not supported, not planned. May be reconsidered if there is demand for this feature.
	SwitchPreference(
		title = { Text(stringResource(R.string.preference_double_tap_to_exit)) },
		settingsRepository = viewModel.repository,
		value = { it.exitConfirmation },
		onValueChange = { exitConfirmation = it }
	)

	// Not supported. May be reconsidered if there is demand for this feature.
	// Could be implemented by setting flingBehavior on the WeekView HorizontalPager
	SwitchPreference(
		title = { Text(stringResource(R.string.preference_flinging_enable)) },
		settingsRepository = viewModel.repository,
		value = { it.flingEnable },
		onValueChange = { flingEnable = it }
	)*/

	PreferenceGroup(stringResource(R.string.preference_category_general_week_display)) {
		WeekRangePreference(
			title = { Text(stringResource(R.string.preference_week_custom_range)) },
			summary = { Text(stringResource(R.string.preference_week_custom_range_summary)) },
			settingsRepository = viewModel.userSettingsRepository,
			value = { it.weekCustomRangeList.toSet() },
			onValueChange = {
				clearWeekCustomRange()
				addAllWeekCustomRange(it)
			}
		)

		/* Not supported yet
		SwitchPreference(
			title = { Text(stringResource(R.string.preference_week_snap_to_days)) },
			summary = { Text(stringResource(R.string.preference_week_snap_to_days_summary)) },
			settingsRepository = viewModel.repository,
			value = { it.weekSnapToDays },
			onValueChange = { weekSnapToDays = it }
		)

		SliderPreference(
			title = { Text(stringResource(R.string.preference_week_display_length)) },
			summary = { Text(stringResource(R.string.preference_week_display_length_summary)) },
			valueRange = 0f..7f,
			steps = 6,
			enabledCondition = { it.weekSnapToDays },
			showSeekBarValue = true,
			settingsRepository = viewModel.repository,
			value = { it.weekCustomLength },
			onValueChange = { weekCustomLength = it }
		)
		*/
	}

	PreferenceGroup(stringResource(R.string.preference_category_general_account)) {
		if (viewModel.currentUserLabel.isNotBlank()) {
			Preference(
				title = { Text(stringResource(R.string.preference_account_current)) },
				summary = { Text(viewModel.currentUserLabel) }
			)
		}
		Preference(
			title = { Text(stringResource(R.string.preference_account_switch)) },
			summary = { Text(stringResource(R.string.preference_account_switch_desc)) },
			onClick = { navController.navigate(AppRoutes.Login) }
		)

		val context = LocalContext.current
		val uriHandler = LocalUriHandler.current
		val scope = rememberCoroutineScope()
		var showChangePassword by remember { mutableStateOf(false) }
		var supportLoading by remember { mutableStateOf(false) }

		if (viewModel.canChangePassword) {
			Preference(
				title = { Text(stringResource(R.string.preference_account_change_password)) },
				summary = { Text(stringResource(R.string.preference_account_change_password_desc)) },
				onClick = { showChangePassword = true }
			)
		}

		if (viewModel.canEditContactData) {
			Preference(
				title = { Text(stringResource(R.string.preference_account_contact_data)) },
				summary = { Text(stringResource(R.string.preference_account_contact_data_desc)) },
				onClick = { navController.navigate(AppRoutes.Settings.ContactData) }
			)
		}

		if (viewModel.canContactSupport) {
			Preference(
				title = { Text(stringResource(R.string.preference_account_support)) },
				summary = {
					Text(
						if (supportLoading) stringResource(R.string.loading)
						else stringResource(R.string.preference_account_support_desc)
					)
				},
				trailingContent = {
					Icon(
						painter = painterResource(R.drawable.settings_external),
						contentDescription = null
					)
				},
				onClick = {
					if (supportLoading) return@Preference
					scope.launch {
						supportLoading = true
						viewModel.createSupportUrl()
							.onSuccess { url ->
								runCatching { uriHandler.openUri(url) }
									.onFailure {
										Toast.makeText(
											context,
											context.getString(
												R.string.account_support_failed,
												it.message ?: context.getString(R.string.errormessagedictionary_generic)
											),
											Toast.LENGTH_LONG
										).show()
									}
							}
							.onFailure {
								Toast.makeText(
									context,
									context.getString(
										R.string.account_support_failed,
										it.message ?: context.getString(R.string.errormessagedictionary_generic)
									),
									Toast.LENGTH_LONG
								).show()
							}
						supportLoading = false
					}
				}
			)
		}

		if (showChangePassword) {
			ChangePasswordDialog(
				onDismiss = { showChangePassword = false },
				onSubmit = { current, new ->
					viewModel.changePassword(current, new)
				},
				onSuccess = {
					showChangePassword = false
					Toast.makeText(context, R.string.account_change_password_success, Toast.LENGTH_LONG).show()
				}
			)
		}
	}

	if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
		val visible by remember {
			viewModel.userSettingsRepository.getSettings().map { it.automuteEnable }
		}.collectAsState(initial = false)
		ScheduleExactAlarmInfoMessage(
			visible = visible,
			primaryText = R.string.preference_automute_exact_alarms_unavailable,
			secondaryText = stringResource(
				R.string.preference_automute_exact_alarms_unavailable_desc,
				stringResource(R.string.app_name)
			)
		)
	}

	when (viewModel.autoMuteService) {
		is AutoMuteServiceZenRuleImpl -> {
			PreferenceGroup(stringResource(id = R.string.preference_category_general_automute)) {
				val context = LocalContext.current
				val scope = rememberCoroutineScope()
				val permissionLauncher =
					rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
						if (viewModel.autoMuteService.isPermissionGranted()) {
							scope.launch {
								viewModel.userSettingsRepository.updateSettings {
									automuteEnable = true
								}
								viewModel.autoMuteService.autoMuteEnable()
							}
						}
					}

				LaunchedEffect(Unit) {
					viewModel.userSettingsRepository.updateSettings {
						automuteEnable = viewModel.autoMuteService.isAutoMuteEnabled()
					}
				}

				SwitchPreference(
					title = { Text(stringResource(R.string.preference_automute_enable)) },
					summary = { Text(stringResource(R.string.preference_automute_enable_summary)) },
					settingsRepository = viewModel.userSettingsRepository,
					value = { it.automuteEnable },
					onValueChange = {
						if (it) {
							if (viewModel.autoMuteService.isPermissionGranted()) {
								viewModel.autoMuteService.autoMuteEnable()
								automuteEnable = true
							} else {
								permissionLauncher.launch(Intent(ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
								automuteEnable = false
							}
						} else {
							viewModel.autoMuteService.autoMuteDisable()
							automuteEnable = false
						}
					}
				)

				Preference(
					title = { Text(stringResource(R.string.preference_automute_preferences)) },
					trailingContent = {
						Icon(
							painter = painterResource(R.drawable.settings_external),
							contentDescription = null
						)
					},
					onClick = {
						context.startActivity(Intent(context, AutoMuteConfigurationActivity::class.java).apply {
							putExtra(EXTRA_USER_ID, viewModel.currentUserId())
						})
					}
				)
			}
		}
		else -> {
			// Auto-Mute is not supported on this device - hide the category
		}
	}

	if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
		val packageName = LocalContext.current.packageName
		val context = LocalContext.current
		Preference(
			title = { Text(text = stringResource(id = R.string.preference_app_language)) },
			onClick = {
				context.startActivity(
					Intent(
						android.provider.Settings.ACTION_APP_LOCALE_SETTINGS,
						Uri.parse("package:$packageName")
					)
				)
			}
		)
	}
}

@Composable
private fun ChangePasswordDialog(
	onDismiss: () -> Unit,
	onSubmit: suspend (currentPassword: String, newPassword: String) -> Result<Unit>,
	onSuccess: () -> Unit,
) {
	val scope = rememberCoroutineScope()
	var currentPassword by remember { mutableStateOf("") }
	var newPassword by remember { mutableStateOf("") }
	var repeatPassword by remember { mutableStateOf("") }
	var loading by remember { mutableStateOf(false) }
	var error by remember { mutableStateOf<String?>(null) }
	val emptyError = stringResource(R.string.account_change_password_too_short)
	val mismatchError = stringResource(R.string.account_change_password_mismatch)

	AlertDialog(
		onDismissRequest = { if (!loading) onDismiss() },
		title = { Text(stringResource(R.string.account_change_password_title)) },
		text = {
			Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
				OutlinedTextField(
					value = currentPassword,
					onValueChange = { currentPassword = it; error = null },
					label = { Text(stringResource(R.string.account_change_password_current)) },
					singleLine = true,
					enabled = !loading,
					visualTransformation = PasswordVisualTransformation(),
					keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
					modifier = Modifier.fillMaxWidth()
				)
				OutlinedTextField(
					value = newPassword,
					onValueChange = { newPassword = it; error = null },
					label = { Text(stringResource(R.string.account_change_password_new)) },
					singleLine = true,
					enabled = !loading,
					visualTransformation = PasswordVisualTransformation(),
					keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
					modifier = Modifier.fillMaxWidth()
				)
				OutlinedTextField(
					value = repeatPassword,
					onValueChange = { repeatPassword = it; error = null },
					label = { Text(stringResource(R.string.account_change_password_repeat)) },
					singleLine = true,
					enabled = !loading,
					visualTransformation = PasswordVisualTransformation(),
					keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
					modifier = Modifier.fillMaxWidth()
				)
				error?.let {
					Text(
						text = it,
						color = MaterialTheme.colorScheme.error,
						style = MaterialTheme.typography.bodySmall
					)
				}
			}
		},
		confirmButton = {
			TextButton(
				enabled = !loading,
				onClick = {
					when {
						currentPassword.isBlank() || newPassword.isBlank() -> {
							error = emptyError
						}
						newPassword != repeatPassword -> {
							error = mismatchError
							repeatPassword = ""
						}
						else -> scope.launch {
							loading = true
							onSubmit(currentPassword, newPassword)
								.onSuccess {
									loading = false
									onSuccess()
								}
								.onFailure {
									loading = false
									error = it.message
								}
						}
					}
				}
			) {
				Text(stringResource(R.string.all_ok))
			}
		},
		dismissButton = {
			TextButton(enabled = !loading, onClick = onDismiss) {
				Text(stringResource(R.string.all_cancel))
			}
		}
	)
}
