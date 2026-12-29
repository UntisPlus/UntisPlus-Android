package com.deelabs.untisplus.ui.pages.login.datainput

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.koin.androidx.compose.koinViewModel
import com.journeyapps.barcodescanner.ScanContract
import com.deelabs.untisplus.R
import com.deelabs.untisplus.data.repository.RecommendedApiProvider
import com.deelabs.untisplus.ui.common.AppScaffold
import com.deelabs.untisplus.ui.common.LabeledCheckbox
import com.deelabs.untisplus.ui.common.LabeledSwitch
import com.deelabs.untisplus.ui.common.MessageBubble
import com.deelabs.untisplus.ui.common.SmallCircularProgressIndicator
import com.deelabs.untisplus.ui.common.ifNotNull
import com.deelabs.untisplus.ui.functional.bottomInsets
import com.deelabs.untisplus.ui.pages.login.schoolsearch.SchoolSearch
import com.deelabs.untisplus.ui.pages.login.sso.SsoProvider
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun LoginDataInput(
	viewModel: LoginDataInputViewModel = koinViewModel()
) {
	viewModel.setCodeScanLauncher(rememberLauncherForActivityResult(ScanContract()) { viewModel.codeScanResultHandler(it.contents) })

	if (viewModel.showProfileUpdate)
		Surface {
			Column(
				verticalArrangement = Arrangement.Center,
				horizontalAlignment = Alignment.CenterHorizontally,
				modifier = Modifier.fillMaxSize()
			) {
				Text(
					text = "A new school year has begun.",
					style = MaterialTheme.typography.titleLarge,
					textAlign = TextAlign.Center,
					modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
				)
				Text(
					text = "Please wait, UntisPlus is loading the new timetable data.\nThis may take a moment.",
					style = MaterialTheme.typography.bodyMedium,
					textAlign = TextAlign.Center,
					modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp)
				)
				CircularProgressIndicator(
					modifier = Modifier.padding(top = 16.dp)
				)
			}
		}
	else
		AppScaffold(
			floatingActionButtonPosition = FabPosition.End,
			floatingActionButton = {
				if (!viewModel.searchMode) {
					ExtendedFloatingActionButton(
						modifier = Modifier.bottomInsets(),
						containerColor = MaterialTheme.colorScheme.primary,
						icon = {
							if (viewModel.loading)
								SmallCircularProgressIndicator(color = LocalContentColor.current)
							else
								Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null)
						},
						text = { Text(stringResource(id = R.string.logindatainput_login)) },
						onClick = { viewModel.onLoginClick() }
					)
				}
			},
			topBar = {
				CenterAlignedTopAppBar(
					title = {
						Text(
							if (viewModel.isExistingUser)
								stringResource(id = R.string.logindatainput_title_edit)
							else
								stringResource(id = R.string.logindatainput_title_add)
						)
					},
					actions = {
						IconButton(onClick = { viewModel.onCodeScanClick() }) {
							Icon(
								painter = painterResource(id = R.drawable.login_scan_code),
								contentDescription = stringResource(id = R.string.login_scan_code)
							)
						}
					},
					navigationIcon = {
						IconButton(onClick = {
							viewModel.goBack()
						}) {
							Icon(
								imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
								contentDescription = stringResource(id = R.string.all_back)
							)
						}
					}
				)
			}
		) { innerPadding ->
			val focusRequester = remember { FocusRequester() }
			val focusManager = LocalFocusManager.current

			if (viewModel.searchMode) {
				Column(
					modifier = Modifier
						.padding(innerPadding)
						.fillMaxSize()
						.bottomInsets()
				) {
					SchoolSearch(
						modifier = Modifier
							.fillMaxWidth()
							.weight(1f),
						searchText = viewModel.loginData.schoolName.value ?: "",
						onSchoolSelected = { viewModel.selectSchool(it) }
					)

					InputField(
						state = viewModel.loginData.schoolName,
						label = { Text(stringResource(id = R.string.logindatainput_school)) },
						enabled = !viewModel.loading && !viewModel.schoolIdLocked,
						valid = !viewModel.validate || viewModel.schoolNameValid.value,
						errorText = stringResource(id = R.string.logindatainput_error_field_empty),
						trailingIcon = {
							IconButton(
								enabled = !viewModel.loading && !viewModel.schoolIdLocked,
								onClick = { viewModel.searchMode = true }
							) {
								Icon(
									imageVector = Icons.Outlined.Search,
									contentDescription = stringResource(R.string.login_search_by_school_name_or_address)
								)
							}
						},
						focusManager = focusManager,
						modifier = Modifier
							.focusRequester(focusRequester)
							.padding(bottom = 8.dp)
					)

					LaunchedEffect(Unit) {
						focusRequester.requestFocus()
					}
				}
			} else {
				Column(
					modifier = Modifier
						.padding(innerPadding)
						.fillMaxSize()
						.bottomInsets()
						.verticalScroll(rememberScrollState())
						.padding(bottom = 120.dp) // Space for FAB
				) {
					if (LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE)
						Icon(
							painter = painterResource(id = R.drawable.login_profile),
							contentDescription = null,
							tint = MaterialTheme.colorScheme.primary,
							modifier = Modifier
								.width(dimensionResource(id = R.dimen.size_login_icon))
								.height(dimensionResource(id = R.dimen.size_login_icon))
								.align(Alignment.CenterHorizontally)
								.padding(bottom = dimensionResource(id = R.dimen.margin_login_pleaselogin_top))
						)

					MessageBubble(
						modifier = Modifier
							.fillMaxWidth()
							.padding(horizontal = 16.dp, vertical = 8.dp),
						icon = {
							Icon(
								painter = painterResource(id = R.drawable.all_error),
								contentDescription = stringResource(id = R.string.all_error)
							)
						},
						messageText = viewModel.errorText,
						messageTextRaw = viewModel.errorTextRaw
					)

					InputField(
						state = viewModel.loginData.profileName,
						label = { Text(stringResource(id = R.string.logindatainput_profilename)) },
						enabled = !viewModel.loading,
						focusManager = focusManager
					)
					InputField(
						state = viewModel.loginData.schoolName,
						label = { Text(stringResource(id = R.string.logindatainput_school)) },
						enabled = !viewModel.loading && !viewModel.schoolIdLocked,
						valid = !viewModel.validate || viewModel.schoolNameValid.value,
						errorText = stringResource(id = R.string.logindatainput_error_field_empty),
						trailingIcon = {
							IconButton(
								enabled = !viewModel.loading && !viewModel.schoolIdLocked,
								onClick = { viewModel.searchMode = true }
							) {
								Icon(
									imageVector = Icons.Outlined.Search,
									contentDescription = stringResource(R.string.login_search_by_school_name_or_address)
								)
							}
						},
						focusManager = focusManager
					)
					Spacer(
						modifier = Modifier.height(32.dp)
					)
					AnimatedVisibility(visible = viewModel.anonymousSupported != false) {
						InputSwitch(
							state = viewModel.loginData.anonymous,
							label = { Text(stringResource(id = R.string.logindatainput_anonymous_login)) },
							enabled = !viewModel.loading
						)
					}
					AnimatedVisibility(visible = viewModel.loginData.anonymous.value != true) {
						Column {
							InputField(
								state = viewModel.loginData.username,
								label = { Text(stringResource(id = R.string.logindatainput_username)) },
								enabled = !viewModel.loading,
								valid = !viewModel.validate || viewModel.usernameValid.value,
								errorText = stringResource(id = R.string.logindatainput_error_field_empty),
								contentType = ContentType.Username,
								focusManager = focusManager
							)
							InputField(
								state = viewModel.loginData.password,
								type = KeyboardType.Password,
								label = {
									Text(
										if (viewModel.useStoredPassword)
											stringResource(id = R.string.logindatainput_key_saved)
										else
											stringResource(id = R.string.logindatainput_key)
									)
								},
								enabled = !viewModel.loading,
								contentType = ContentType.Password,
								focusManager = focusManager
							)
							TextButton(
								onClick = { viewModel.onForgotPasswordClick() },
								enabled = !viewModel.loading,
								modifier = Modifier
									.align(Alignment.End)
									.padding(horizontal = 8.dp)
							) {
								Text(stringResource(id = R.string.login_forgot_password))
							}
							if (viewModel.ssoAvailable) {
								val provider = viewModel.ssoProvider
								val iconRes = when (provider?.type) {
									SsoProvider.Type.OFFICE_365 -> R.drawable.brand_microsoft
									SsoProvider.Type.GOOGLE -> R.drawable.brand_google
									else -> R.drawable.ic_sso
								}
								// Always show the label exactly as the Untis web login page shows it.
								val label: String = when (provider?.type) {
									SsoProvider.Type.OFFICE_365 -> stringResource(R.string.untis_ssologin_office)
									SsoProvider.Type.GOOGLE -> stringResource(R.string.untis_ssologin_google)
									else -> provider?.label.orEmpty()
								}
								OutlinedButton(
									onClick = { viewModel.onSsoLoginClick() },
									enabled = !viewModel.loading && !viewModel.searchMode,
									modifier = Modifier
										.fillMaxWidth()
										.padding(top = 4.dp)
								) {
									Icon(
										painter = painterResource(id = iconRes),
										contentDescription = null,
										modifier = Modifier
											.size(20.dp)
											.padding(end = 8.dp)
									)
									Text(label)
								}
							}
							AnimatedVisibility(visible = viewModel.showSecondFactorInput) {
								val focusRequester = remember { FocusRequester() }

								InputField(
									state = viewModel.loginData.secondFactor,
									type = KeyboardType.NumberPassword,
									label = {
										Text(
											stringResource(id = R.string.logindatainput_2fa)
										)
									},
									enabled = !viewModel.loading,
									focusManager = focusManager,
									modifier = Modifier
										.focusRequester(focusRequester)
								)

								LaunchedEffect(Unit) {
									focusRequester.requestFocus()
								}
							}
							Spacer(
								modifier = Modifier.height(32.dp)
							)
						}
					}
					LabeledSwitch(
						label = { Text(stringResource(id = R.string.logindatainput_show_advanced)) },
						modifier = Modifier
							.fillMaxWidth()
							.padding(horizontal = 16.dp),
						checked = viewModel.advanced,
						onCheckedChange = { viewModel.advanced = it },
						enabled = !viewModel.loading
					)
					AnimatedVisibility(visible = viewModel.advanced) {
						Column {
							ProviderRow(
								selected = viewModel.apiProvider == ApiProvider.OFFICIAL,
								title = buildString {
									append(stringResource(id = R.string.logindatainput_api_official))
									appendRecommended(viewModel.recommendedProvider, RecommendedApiProvider.OFFICIAL)
								},
								subtitle = stringResource(id = R.string.logindatainput_api_official_desc),
								onClick = { viewModel.onProviderChosen(ApiProvider.OFFICIAL) }
							)
							ProviderRow(
								selected = viewModel.apiProvider == ApiProvider.UNTISPLUS,
								title = buildString {
									append(stringResource(id = R.string.logindatainput_api_untisplus))
									appendRecommended(viewModel.recommendedProvider, RecommendedApiProvider.UNTISPLUS)
								},
								subtitle = stringResource(id = R.string.logindatainput_api_untisplus_desc),
								onClick = { viewModel.onProviderChosen(ApiProvider.UNTISPLUS) }
							)
							ProviderRow(
								selected = viewModel.apiProvider == ApiProvider.UNTISPLUS_BETA,
								title = buildString {
									append(stringResource(id = R.string.logindatainput_api_untisplus_beta))
									appendRecommended(viewModel.recommendedProvider, RecommendedApiProvider.UNTISPLUS_BETA)
								},
								subtitle = stringResource(id = R.string.logindatainput_api_untisplus_beta_desc),
								onClick = { viewModel.onProviderChosen(ApiProvider.UNTISPLUS_BETA) }
							)
							ProviderRow(
								selected = viewModel.apiProvider == ApiProvider.CUSTOM,
								title = buildString {
									append(stringResource(id = R.string.apiprovider_custom))
									appendRecommended(viewModel.recommendedProvider, RecommendedApiProvider.CUSTOM)
								},
								subtitle = stringResource(id = R.string.apiprovider_custom_desc),
								onClick = { viewModel.onProviderChosen(ApiProvider.CUSTOM) }
							)
							AnimatedVisibility(visible = viewModel.apiProvider == ApiProvider.CUSTOM) {
								Column(
									modifier = Modifier.padding(horizontal = 16.dp)
								) {
									OutlinedTextField(
										value = viewModel.loginData.apiUrl.value.orEmpty(),
										onValueChange = { viewModel.loginData.apiUrl.value = it },
										singleLine = true,
										keyboardOptions = KeyboardOptions(
											keyboardType = KeyboardType.Uri
										),
										label = { Text(stringResource(id = R.string.apiprovider_custom_url)) },
										enabled = !viewModel.loading,
										isError = viewModel.validate && !viewModel.customEndpointValid,
										modifier = Modifier.fillMaxWidth()
									)
									if (viewModel.validate && !viewModel.customEndpointValid)
										Text(
											text = stringResource(id = R.string.logindatainput_error_invalid_url),
											color = MaterialTheme.colorScheme.error,
											style = MaterialTheme.typography.bodySmall,
											modifier = Modifier.padding(top = 4.dp)
										)
									if (viewModel.isHttpCustomEndpoint)
										Text(
											text = stringResource(id = R.string.apiprovider_http_warning),
											color = MaterialTheme.colorScheme.error,
											style = MaterialTheme.typography.bodyMedium,
											modifier = Modifier.padding(top = 12.dp)
										)
								}
							}
							if (viewModel.anonymousSupported == false)
								InputSwitch(
									state = viewModel.loginData.anonymous,
									label = { Text(stringResource(id = R.string.logindatainput_anonymous_login)) },
									enabled = !viewModel.loading
								)
						}
					}

					if (viewModel.showPasswordResetDialog) {
						PasswordResetDialog(viewModel)
					}

					if (viewModel.showQrCodeErrorDialog) {
						AlertDialog(
							onDismissRequest = {
								viewModel.onQrCodeErrorDialogDismiss()
							},
							title = {
								Text(stringResource(id = R.string.logindatainput_dialog_qrcodeinvalid_title))
							},
							text = {
								Text(stringResource(id = R.string.logindatainput_dialog_qrcodeinvalid_text))
							},
							confirmButton = {
								TextButton(
									onClick = {
										viewModel.onQrCodeErrorDialogDismiss()
									}) {
									Text(stringResource(id = R.string.all_ok))
								}
							}
						)
					}
				}
			}
		}
}

@OptIn(
	ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class,
	ExperimentalFoundationApi::class
)
@Composable
private fun InputField(
	state: MutableState<String?>,
	type: KeyboardType = KeyboardType.Text,
	label: @Composable (() -> Unit)? = null,
	enabled: Boolean = true,
	valid: Boolean = true,
	errorText: String = "",
	contentType: ContentType? = null,
	trailingIcon: @Composable (() -> Unit)? = null,
	focusManager: FocusManager? = null,
	modifier: Modifier = Modifier
) {
	val bringIntoViewRequester = remember { BringIntoViewRequester() }
	val coroutineScope = rememberCoroutineScope()

	Column(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 16.dp, vertical = 8.dp)
			.bringIntoViewRequester(bringIntoViewRequester)
	) {
		OutlinedTextField(
			value = state.value ?: "",
			onValueChange = { state.value = it },
			singleLine = true,
			keyboardOptions = KeyboardOptions(
				keyboardType = type,
				imeAction = if (focusManager == null) ImeAction.Unspecified else ImeAction.Next
			),
			keyboardActions = KeyboardActions(
				onNext = {
					focusManager?.moveFocus(FocusDirection.Next)
				}
			),
			visualTransformation = if (type == KeyboardType.Password) PasswordVisualTransformation() else VisualTransformation.None,
			label = label,
			enabled = enabled,
			isError = !valid,
			trailingIcon = trailingIcon,
			modifier = modifier
				.fillMaxWidth()
				.onFocusChanged {
					if (it.isFocused) {
						coroutineScope.launch {
							bringIntoViewRequester.bringIntoView()
						}
					}
				}
				.ifNotNull(contentType) {
					semantics { this.contentType = it }
				}
		)

		AnimatedVisibility(visible = !valid) {
			Text(
				modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
				color = MaterialTheme.colorScheme.error,
				style = MaterialTheme.typography.bodyMedium,
				text = errorText
			)
		}
	}
}

@Composable
private fun ProviderRow(
	selected: Boolean,
	title: String,
	subtitle: String,
	onClick: () -> Unit
) {
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier
			.fillMaxWidth()
			.clickable(onClick = onClick)
			.padding(horizontal = 16.dp, vertical = 8.dp)
	) {
		RadioButton(selected = selected, onClick = null)
		Column(
			modifier = Modifier.padding(start = 8.dp)
		) {
			Text(
				text = title,
				style = MaterialTheme.typography.bodyLarge
			)
			Text(
				text = subtitle,
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant
			)
		}
	}
}

@Composable
private fun InputSwitch(
	state: MutableState<Boolean?>,
	label: @Composable () -> Unit,
	enabled: Boolean = true
) {
	LabeledSwitch(
		label = label,
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 16.dp),
		checked = state.value ?: false,
		onCheckedChange = { state.value = it },
		enabled = enabled
	)
}

@Composable
private fun InputCheckbox(
	state: MutableState<Boolean?>,
	label: @Composable () -> Unit,
	enabled: Boolean = true
) {
	LabeledCheckbox(
		label = label,
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 16.dp),
		checked = state.value ?: false,
		onCheckedChange = { state.value = it },
		enabled = enabled
	)
}

@Composable
private fun PasswordResetDialog(viewModel: LoginDataInputViewModel) {
	var email by remember { mutableStateOf("") }
	var emailInvalid by remember { mutableStateOf(false) }
	val invalidEmailText = stringResource(R.string.login_password_reset_invalid_email)

	AlertDialog(
		onDismissRequest = { viewModel.onPasswordResetDialogDismiss() },
		title = { Text(stringResource(R.string.login_password_reset_title)) },
		text = {
			if (viewModel.passwordResetSuccess) {
				Text(stringResource(R.string.login_password_reset_success))
			} else {
				Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
					Text(stringResource(R.string.login_password_reset_desc))
					OutlinedTextField(
						value = email,
						onValueChange = {
							email = it
							emailInvalid = false
						},
						label = { Text(stringResource(R.string.login_password_reset_email)) },
						singleLine = true,
						enabled = !viewModel.passwordResetLoading,
						isError = emailInvalid,
						keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
						modifier = Modifier.fillMaxWidth()
					)
					if (emailInvalid) {
						Text(
							text = invalidEmailText,
							color = MaterialTheme.colorScheme.error,
							style = MaterialTheme.typography.bodySmall
						)
					}
					viewModel.passwordResetError?.let {
						Text(
							text = stringResource(R.string.login_password_reset_failed, it),
							color = MaterialTheme.colorScheme.error,
							style = MaterialTheme.typography.bodySmall
						)
					}
				}
			}
		},
		confirmButton = {
			if (viewModel.passwordResetSuccess) {
				TextButton(onClick = { viewModel.onPasswordResetDialogDismiss() }) {
					Text(stringResource(R.string.all_ok))
				}
			} else {
				TextButton(
					enabled = !viewModel.passwordResetLoading,
					onClick = {
						if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
							emailInvalid = true
						} else {
							emailInvalid = false
							viewModel.requestPasswordReset(email.trim())
						}
					}
				) {
					if (viewModel.passwordResetLoading) {
						SmallCircularProgressIndicator()
					} else {
						Text(stringResource(R.string.login_password_reset_submit))
					}
				}
			}
		},
		dismissButton = {
			if (!viewModel.passwordResetSuccess) {
				TextButton(
					enabled = !viewModel.passwordResetLoading,
					onClick = { viewModel.onPasswordResetDialogDismiss() }
				) {
					Text(stringResource(R.string.all_cancel))
				}
			}
		}
	)
}

private fun StringBuilder.appendRecommended(
	recommended: com.deelabs.untisplus.data.repository.RecommendedApiProvider?,
	provider: com.deelabs.untisplus.data.repository.RecommendedApiProvider,
) {
	if (recommended == provider) append(" (recommended)")
}
