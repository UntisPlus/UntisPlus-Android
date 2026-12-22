package com.deelabs.untisplus.ui.pages.settings.contactdata

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deelabs.untisplus.exceptions.UntisRestApiException
import com.deelabs.untisplus.model.rest.UserContactData
import com.deelabs.untisplus.modules.UserApiFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ContactDataViewModel constructor(
	private val userApiFactory: UserApiFactory,
) : ViewModel() {

	private val _uiState = MutableStateFlow(ContactDataUiState())
	val uiState: StateFlow<ContactDataUiState> = _uiState.asStateFlow()

	init {
		load()
	}

	fun load() {
		viewModelScope.launch {
			_uiState.update { it.copy(loading = true, loadError = null) }
			val api = runCatching { userApiFactory.create() }.getOrNull()
			// Official profile photo comes from GET view/v3/mobile/data -> user.person.imageUrl.
			val profile = api?.let { client ->
				runCatching { client.getMobileData().body().user?.person }.getOrNull()
			}
			val contactResult = if (api != null) runCatching { api.getUserContactData().body() } else null
			if (contactResult == null) {
				_uiState.update { it.copy(loading = false, loadError = "No active account") }
				return@launch
			}
			contactResult.onSuccess { data ->
				_uiState.update {
					it.copy(
						loading = false,
						form = data.toForm(),
						loadError = null,
						imageUrl = profile?.imageUrl,
						displayName = profile?.displayName.orEmpty(),
					)
				}
			}.onFailure { error ->
				_uiState.update { it.copy(loading = false, loadError = error.toUserMessage()) }
			}
		}
	}

	fun onEmailChange(value: String) = updateForm { copy(email = value) }
	fun onTelephoneChange(value: String) = updateForm { copy(telephoneNumber = value) }
	fun onMobileChange(value: String) = updateForm { copy(mobileNumber = value) }
	fun onStreetChange(value: String) = updateForm { copy(street = value) }
	fun onPostCodeChange(value: String) = updateForm { copy(postCode = value) }
	fun onCityChange(value: String) = updateForm { copy(city = value) }

	private inline fun updateForm(transform: ContactDataForm.() -> ContactDataForm) {
		_uiState.update { state ->
			state.copy(form = state.form.transform(), saveSuccess = false, saveError = null)
		}
	}

	fun save() {
		val state = _uiState.value
		if (state.loading || state.saving || !state.form.areContactDetailsWriteable) return
		viewModelScope.launch {
			_uiState.update { it.copy(saving = true, saveError = null, saveSuccess = false) }
			runCatching {
				userApiFactory.create().updateUserContactData(state.form.toApiModel()).body()
			}.onSuccess { data ->
				_uiState.update {
					it.copy(saving = false, form = data.toForm(), saveSuccess = true, saveError = null)
				}
			}.onFailure { error ->
				_uiState.update { it.copy(saving = false, saveError = error.toUserMessage()) }
			}
		}
	}

	fun consumeSaveSuccess() {
		_uiState.update { it.copy(saveSuccess = false) }
	}
}

data class ContactDataUiState(
	val loading: Boolean = false,
	val saving: Boolean = false,
	val form: ContactDataForm = ContactDataForm(),
	val loadError: String? = null,
	val saveError: String? = null,
	val saveSuccess: Boolean = false,
	val imageUrl: String? = null,
	val displayName: String = "",
)

data class ContactDataForm(
	val email: String = "",
	val telephoneNumber: String = "",
	val mobileNumber: String = "",
	val street: String = "",
	val postCode: String = "",
	val city: String = "",
	val areContactDetailsWriteable: Boolean = false,
	val userEmailMissingOrDifferentToMasterData: Boolean = false,
	/** Nullable-server-field presence, used to match official field visibility. */
	val telephoneNumberPresent: Boolean = false,
	val mobileNumberPresent: Boolean = false,
	val streetPresent: Boolean = false,
	val postCodePresent: Boolean = false,
	val cityPresent: Boolean = false,
)

/**
 * Official Untis Mobile `ChangeContactDataView` hides optional fields when the
 * server omits them and the account cannot edit contact details (common on
 * student accounts), leaving only the email field.
 */
internal fun showContactField(value: String, present: Boolean, writeable: Boolean): Boolean =
	present || (writeable && value.isNotBlank())

internal fun UserContactData.toForm(): ContactDataForm = ContactDataForm(
	email = email.orEmpty(),
	telephoneNumber = telephoneNumber.orEmpty(),
	mobileNumber = mobileNumber.orEmpty(),
	street = street.orEmpty(),
	postCode = postCode.orEmpty(),
	city = city.orEmpty(),
	areContactDetailsWriteable = areContactDetailsWriteable == true,
	userEmailMissingOrDifferentToMasterData = userEmailMissingOrDifferentToMasterData == true,
	telephoneNumberPresent = telephoneNumber != null,
	mobileNumberPresent = mobileNumber != null,
	streetPresent = street != null,
	postCodePresent = postCode != null,
	cityPresent = city != null,
)

internal fun ContactDataForm.toApiModel(): UserContactData = UserContactData(
	email = email.trim().ifBlank { null },
	telephoneNumber = telephoneNumber.trim().ifBlank { null },
	mobileNumber = mobileNumber.trim().ifBlank { null },
	street = street.trim().ifBlank { null },
	postCode = postCode.trim().ifBlank { null },
	city = city.trim().ifBlank { null },
)

internal fun Throwable.toUserMessage(): String {
	return when (this) {
		is UntisRestApiException -> message?.takeIf { it.isNotBlank() } ?: this::class.simpleName.orEmpty()
		else -> message?.takeIf { it.isNotBlank() } ?: this::class.simpleName ?: "Unknown error"
	}
}
