package com.deelabs.untisplus.ui.pages.settings

import android.annotation.SuppressLint
import androidx.compose.material3.ColorScheme
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deelabs.untisplus.BuildConfig
import com.deelabs.untisplus.api.client.UserDataApi
import com.deelabs.untisplus.api.model.proxy.ProxyMe
import com.deelabs.untisplus.api.model.proxy.ProxyStatus
import com.deelabs.untisplus.data.database.entities.jsonRpcApiUrlString
import com.deelabs.untisplus.data.database.entities.restApiUrlString
import com.deelabs.untisplus.model.rest.ChangePasswordRequest
import com.deelabs.untisplus.modules.UserApiFactory
import com.deelabs.untisplus.data.repository.ProxyRepository
import com.deelabs.untisplus.data.model.github.GitHubApi.URL_GITHUB_DEV_BRANCH
import com.deelabs.untisplus.data.model.github.GitHubApi.URL_GITHUB_DEV_BRANCH_API
import com.deelabs.untisplus.data.model.github.GitHubApi.URL_GITHUB_RELEASES_API
import com.deelabs.untisplus.data.model.github.GitHubApi.URL_GITHUB_REPOSITORY_API
import com.deelabs.untisplus.data.model.github.GitHubCommit
import com.deelabs.untisplus.data.model.github.GitHubRelease
import com.deelabs.untisplus.data.model.github.GitHubUser
import com.deelabs.untisplus.data.repository.GlobalSettingsRepository
import com.deelabs.untisplus.helpers.AppVersion
import com.deelabs.untisplus.data.repository.MasterDataRepository
import com.deelabs.untisplus.data.repository.UserRepository
import com.deelabs.untisplus.data.repository.UserSettingsRepository
import com.deelabs.untisplus.services.AutoMuteService
import com.deelabs.untisplus.services.AutoMuteServiceZenRuleImpl
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@SuppressLint("NewApi")
class SettingsScreenViewModel constructor(
	globalSettingsRepository: GlobalSettingsRepository,
	private val userRepository: UserRepository,
	internal val userSettingsRepository: UserSettingsRepository,
	internal val autoMuteService: AutoMuteService,
	internal val savedStateHandle: SavedStateHandle,
	internal val masterDataRepository: MasterDataRepository,
	private val httpClient: HttpClient,
	val colorScheme: ColorScheme,
	private val proxyRepository: ProxyRepository,
	private val userApiFactory: UserApiFactory,
	private val userDataApi: UserDataApi,
) : ViewModel() {
	init {
		if (autoMuteService is AutoMuteServiceZenRuleImpl) {
			autoMuteService.setUser(userRepository.currentUser!!)
		}
		// Proxy compatibility and /me data were cached at login; no refresh here.
	}

	val globalRepository = globalSettingsRepository

	private val _contributors = MutableStateFlow<List<GitHubUser>>(emptyList())
	val contributors: StateFlow<List<GitHubUser>> = _contributors

	private val _contributorsError = MutableStateFlow<Throwable?>(null)
	val contributorsError: StateFlow<Throwable?> = _contributorsError

	fun resetColors() = viewModelScope.launch {
		userSettingsRepository.updateSettings {
			clearBackgroundRegular()
			clearBackgroundRegularPast()
			clearBackgroundExam()
			clearBackgroundExamPast()
			clearBackgroundIrregular()
			clearBackgroundIrregularPast()
			clearBackgroundCancelled()
			clearBackgroundCancelledPast()
			clearBackgroundHoliday()
			clearBackgroundSick()
		}
	}

	fun currentUserId() = userRepository.currentUser?.id

	val currentUserLabel: String
		get() = userRepository.currentUser?.let { user ->
			val name = user.userData.displayName
			val school = user.userData.schoolName
			listOf(name, school).filter { it.isNotBlank() }.joinToString(" · ")
		} ?: ""

	val canEditCurrentLogin: Boolean
		get() = userRepository.currentUser?.let { !it.anonymous && it.userData.elemId > 0 } == true

	/** Password change is offered for real (non-anonymous) accounts with a REST endpoint. */
	val canChangePassword: Boolean
		get() = userRepository.currentUser?.let { !it.anonymous && it.restApiUrlString.isNotBlank() } == true

	/** Contact details are profile data on the official REST API for real accounts. */
	val canEditContactData: Boolean
		get() = userRepository.currentUser?.let { !it.anonymous && it.restApiUrlString.isNotBlank() } == true

	/** Support contact uses the account's auth token, so anonymous accounts are excluded. */
	val canContactSupport: Boolean
		get() = userRepository.currentUser?.let { !it.anonymous } == true

	/**
	 * Changes the account password through the official REST endpoint.
	 * Current password verification happens on the server.
	 */
	suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> = runCatching {
		userApiFactory.create().changePassword(
			ChangePasswordRequest(
				currentPassword = currentPassword,
				newPassword = newPassword,
			)
		)
		Unit
	}

	/** Builds the official WebUntis support form URL with a fresh auth token. */
	suspend fun createSupportUrl(): Result<String> = runCatching {
		val user = userRepository.currentUser ?: error("No active account")
		val token = userDataApi.getAuthToken(user.jsonRpcApiUrlString, user.user, user.key)
		"$SUPPORT_FORM_URL?token=$token"
	}

	companion object {
		const val SUPPORT_FORM_URL = "https://support-form.webuntis.com"
	}

	/** Whether UntisPlus-only/proxy features are available for the active account. */
	val proxyAvailable: Boolean
		get() = proxyRepository.isUntisPlusSupported

	val canUseCalendar: Boolean
		get() = proxyRepository.canUseCalendar

	val canUseTimetableChanges: Boolean
		get() = proxyRepository.canUseTimetableChanges

	/** The active user's person id, for a personal (STUDENT) stream target. */
	val proxyPersonId: Long?
		get() = userRepository.currentUser?.userData?.elemId?.takeIf { it > 0 }

	/** Full `/me` payload for the capability controls. */
	val proxyMe: StateFlow<ProxyMe?> = proxyRepository.me

	suspend fun refreshProxyMe(): Result<ProxyMe> = runCatching { proxyRepository.refreshMe() }

	suspend fun setProxyCapability(capability: String, enabled: Boolean): Result<ProxyMe> =
		runCatching { proxyRepository.updateCapability(capability, enabled) }

	/** Server health plus the active account's tier, for the proxy diagnostics menu. */
	suspend fun proxyDiagnostics(): Result<ProxyDiagnostics> = runCatching {
		ProxyDiagnostics(
			status = proxyRepository.status(),
			me = proxyRepository.refreshMe()
		)
	}

	data class ProxyDiagnostics(val status: ProxyStatus, val me: ProxyMe)

	sealed interface UpdateCheckResult {
		data class ReleaseAvailable(
			val tag: String,
			val htmlUrl: String,
			val downloadUrl: String?,
			val notes: String?,
		) : UpdateCheckResult

		data class DevUpdateAvailable(
			val remoteSha: String,
			val branchUrl: String,
		) : UpdateCheckResult

		data object UpToDate : UpdateCheckResult

		data class Failed(val reason: String?) : UpdateCheckResult
	}

	enum class UpdateChannel { RELEASE, DEV }

	/** Checks both channels explicitly, and defaults to the current build's channel. */
	suspend fun checkForUpdates(channel: UpdateChannel = if (BuildConfig.DEBUG) UpdateChannel.DEV else UpdateChannel.RELEASE): UpdateCheckResult =
		runCatching {
			when (channel) {
				UpdateChannel.RELEASE -> checkReleaseUpdates()
				UpdateChannel.DEV -> checkDevUpdates()
			}
		}.getOrElse { UpdateCheckResult.Failed(it.message) }

	private suspend fun checkReleaseUpdates(): UpdateCheckResult {
		val release = httpClient.get(URL_GITHUB_RELEASES_API).body<GitHubRelease>()
		return if (AppVersion.isNewer(release.tagName, BuildConfig.RELEASE_VERSION_NAME)) {
			UpdateCheckResult.ReleaseAvailable(
				tag = release.tagName,
				htmlUrl = release.htmlUrl,
				downloadUrl = release.assets
					.firstOrNull { it.name.equals("UntisPlus.apk", ignoreCase = true) }
					?.browserDownloadUrl,
				notes = release.body,
			)
		} else {
			UpdateCheckResult.UpToDate
		}
	}

	private suspend fun checkDevUpdates(): UpdateCheckResult {
		val localSha = BuildConfig.GIT_COMMIT_SHA
		if (localSha.isBlank() || localSha == "unknown") {
			return UpdateCheckResult.UpToDate
		}
		val compare = httpClient.get(
			com.deelabs.untisplus.data.model.github.GitHubApi.devCompareUrl(localSha)
		).body<com.deelabs.untisplus.data.model.github.GitHubCompare>()
		return if (compare.behindBy > 0) {
			UpdateCheckResult.DevUpdateAvailable(
				remoteSha = "+${compare.behindBy}",
				branchUrl = URL_GITHUB_DEV_BRANCH,
			)
		} else {
			UpdateCheckResult.UpToDate
		}
	}

	suspend fun loadContributors() {
		_contributorsError.value = null

		try {
			_contributors.value = httpClient.get("$URL_GITHUB_REPOSITORY_API/contributors").body()
		} catch (e: Exception) {
			_contributorsError.value = e
		}
	}
}
