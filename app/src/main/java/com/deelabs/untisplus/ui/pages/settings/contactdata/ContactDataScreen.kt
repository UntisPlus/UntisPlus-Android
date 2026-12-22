package com.deelabs.untisplus.ui.pages.settings.contactdata

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import coil3.compose.rememberAsyncImagePainter
import com.deelabs.untisplus.R
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactDataScreen(
	navController: NavHostController,
	viewModel: ContactDataViewModel = koinViewModel(),
) {
	val state by viewModel.uiState.collectAsStateWithLifecycle()
	val context = LocalContext.current

	LaunchedEffect(state.saveSuccess) {
		if (state.saveSuccess) {
			Toast.makeText(context, R.string.account_contact_data_save_success, Toast.LENGTH_LONG).show()
			viewModel.consumeSaveSuccess()
		}
	}

	Scaffold(
		topBar = {
			CenterAlignedTopAppBar(
				title = { Text(stringResource(R.string.preference_account_contact_data)) },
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
		when {
			state.loading && state.loadError == null && state.form == ContactDataForm() -> {
				Box(
					modifier = Modifier
						.fillMaxSize()
						.padding(innerPadding),
					contentAlignment = Alignment.Center
				) {
					CircularProgressIndicator(modifier = Modifier.size(36.dp))
				}
			}

			state.loadError != null && state.form == ContactDataForm() -> {
				Box(
					modifier = Modifier
						.fillMaxSize()
						.padding(innerPadding)
						.padding(24.dp),
					contentAlignment = Alignment.Center
				) {
					Column(
						horizontalAlignment = Alignment.CenterHorizontally,
						verticalArrangement = Arrangement.spacedBy(12.dp)
					) {
						Text(
							text = stringResource(R.string.account_contact_data_load_failed, state.loadError.orEmpty()),
							color = MaterialTheme.colorScheme.error
						)
						TextButton(onClick = viewModel::load) {
							Text(stringResource(R.string.timetable_error_retry))
						}
					}
				}
			}

			else -> {
				ContactDataContent(
					state = state,
					modifier = Modifier
						.fillMaxSize()
						.padding(innerPadding),
					onEmailChange = viewModel::onEmailChange,
					onTelephoneChange = viewModel::onTelephoneChange,
					onMobileChange = viewModel::onMobileChange,
					onStreetChange = viewModel::onStreetChange,
					onPostCodeChange = viewModel::onPostCodeChange,
					onCityChange = viewModel::onCityChange,
					onSave = viewModel::save,
				)
			}
		}
	}
}

@Composable
private fun ContactDataContent(
	state: ContactDataUiState,
	modifier: Modifier = Modifier,
	onEmailChange: (String) -> Unit,
	onTelephoneChange: (String) -> Unit,
	onMobileChange: (String) -> Unit,
	onStreetChange: (String) -> Unit,
	onPostCodeChange: (String) -> Unit,
	onCityChange: (String) -> Unit,
	onSave: () -> Unit,
) {
	val form = state.form
	val readOnly = !form.areContactDetailsWriteable

	Column(
		modifier = modifier
			.verticalScroll(rememberScrollState())
			.padding(horizontal = 16.dp, vertical = 12.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp)
	) {
		Column(
			modifier = Modifier.fillMaxWidth(),
			horizontalAlignment = Alignment.CenterHorizontally,
			verticalArrangement = Arrangement.spacedBy(8.dp),
		) {
			val photoUrl = state.imageUrl
			if (!photoUrl.isNullOrBlank()) {
				val painter = rememberAsyncImagePainter(photoUrl, contentScale = ContentScale.Crop)
				Image(
					painter = painter,
					contentDescription = stringResource(R.string.account_contact_data_photo),
					contentScale = ContentScale.Crop,
					modifier = Modifier
						.size(96.dp)
						.clip(CircleShape)
				)
			} else {
				Icon(
					imageVector = Icons.Outlined.AccountCircle,
					contentDescription = stringResource(R.string.account_contact_data_photo),
					modifier = Modifier.size(96.dp),
					tint = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
			if (state.displayName.isNotBlank()) {
				Text(
					text = state.displayName,
					style = MaterialTheme.typography.titleMedium
				)
			}
		}

		if (readOnly) {
			InfoCard(
				text = stringResource(R.string.account_contact_data_read_only),
				isError = false
			)
		}

		if (form.userEmailMissingOrDifferentToMasterData) {
			InfoCard(
				text = stringResource(R.string.account_contact_data_email_mismatch),
				isError = false
			)
		}

		ContactField(
			value = form.email,
			onValueChange = onEmailChange,
			label = stringResource(R.string.account_contact_data_email),
			readOnly = readOnly,
			enabled = !state.saving,
			keyboardType = KeyboardType.Email,
		)
		if (showContactField(form.telephoneNumber, form.telephoneNumberPresent, !readOnly)) {
			ContactField(
				value = form.telephoneNumber,
				onValueChange = onTelephoneChange,
				label = stringResource(R.string.account_contact_data_telephone),
				readOnly = readOnly,
				enabled = !state.saving,
				keyboardType = KeyboardType.Phone,
			)
		}
		if (showContactField(form.mobileNumber, form.mobileNumberPresent, !readOnly)) {
			ContactField(
				value = form.mobileNumber,
				onValueChange = onMobileChange,
				label = stringResource(R.string.account_contact_data_mobile),
				readOnly = readOnly,
				enabled = !state.saving,
				keyboardType = KeyboardType.Phone,
			)
		}
		if (showContactField(form.street, form.streetPresent, !readOnly)) {
			ContactField(
				value = form.street,
				onValueChange = onStreetChange,
				label = stringResource(R.string.account_contact_data_street),
				readOnly = readOnly,
				enabled = !state.saving,
			)
		}
		if (showContactField(form.postCode, form.postCodePresent, !readOnly)) {
			ContactField(
				value = form.postCode,
				onValueChange = onPostCodeChange,
				label = stringResource(R.string.account_contact_data_post_code),
				readOnly = readOnly,
				enabled = !state.saving,
			)
		}
		if (showContactField(form.city, form.cityPresent, !readOnly)) {
			ContactField(
				value = form.city,
				onValueChange = onCityChange,
				label = stringResource(R.string.account_contact_data_city),
				readOnly = readOnly,
				enabled = !state.saving,
			)
		}

		state.saveError?.let {
			Text(
				text = stringResource(R.string.account_contact_data_save_failed, it),
				color = MaterialTheme.colorScheme.error,
				style = MaterialTheme.typography.bodySmall
			)
		}

		if (!readOnly) {
			Button(
				onClick = onSave,
				enabled = !state.saving,
				modifier = Modifier.fillMaxWidth()
			) {
				if (state.saving) {
					CircularProgressIndicator(
						modifier = Modifier.size(18.dp),
						strokeWidth = 2.dp,
					)
				} else {
					Text(stringResource(R.string.account_contact_data_save))
				}
			}
		}
	}
}

@Composable
private fun ContactField(
	value: String,
	onValueChange: (String) -> Unit,
	label: String,
	readOnly: Boolean,
	enabled: Boolean,
	keyboardType: KeyboardType = KeyboardType.Text,
) {
	OutlinedTextField(
		value = value,
		onValueChange = onValueChange,
		label = { Text(label) },
		singleLine = true,
		readOnly = readOnly,
		enabled = enabled,
		keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
		modifier = Modifier.fillMaxWidth()
	)
}

@Composable
private fun InfoCard(text: String, isError: Boolean) {
	val container = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
	val content = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
	Surface(
		color = container,
		contentColor = content,
		shape = MaterialTheme.shapes.medium,
		modifier = Modifier.fillMaxWidth()
	) {
		Text(
			text = text,
			style = MaterialTheme.typography.bodyMedium,
			modifier = Modifier.padding(12.dp)
		)
	}
}
