package com.deelabs.untisplus.data.repository

import com.deelabs.untisplus.BuildConfig
import com.deelabs.untisplus.data.model.github.GitHubApi.URL_GITHUB_DEV_BRANCH
import com.deelabs.untisplus.data.model.github.GitHubApi.URL_GITHUB_DEV_BRANCH_API
import com.deelabs.untisplus.data.model.github.GitHubApi.URL_GITHUB_RELEASES_API
import com.deelabs.untisplus.data.model.github.GitHubCommit
import com.deelabs.untisplus.data.model.github.GitHubRelease
import com.deelabs.untisplus.helpers.AppVersion
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.coroutines.flow.first

const val FDROID_PACKAGE_URL = "https://f-droid.org/en/packages/com.deelabs.untisplus/"

sealed interface AppUpdateStatus {
	data object UpToDate : AppUpdateStatus
	data object NoCheck : AppUpdateStatus
	data class UpdateAvailable(
		val latestVersion: String,
		val releaseUrl: String,
		val downloadUrl: String?,
		val notes: String?,
	) : AppUpdateStatus
}

class AppUpdateRepository(
	private val httpClient: HttpClient,
	private val globalSettingsRepository: GlobalSettingsRepository,
) {
	suspend fun getCachedStatus(): AppUpdateStatus {
		val settings = globalSettingsRepository.getSettings().first()
		val latest = settings.updateLatestVersion
		val url = settings.updateLatestUrl
		if (latest.isBlank() || url.isBlank()) return AppUpdateStatus.NoCheck
		if (latest == settings.updateDismissedVersion) return AppUpdateStatus.NoCheck
		return if (AppVersion.isNewer(latest, BuildConfig.RELEASE_VERSION_NAME)) {
			AppUpdateStatus.UpdateAvailable(latestVersion = latest, releaseUrl = url, downloadUrl = null, notes = null)
		} else {
			AppUpdateStatus.UpToDate
		}
	}

	suspend fun checkForUpdate(force: Boolean = false): AppUpdateStatus {
		// The timetable warning is release-only; dev builds use the manual check in About.
		if (BuildConfig.DEBUG) return AppUpdateStatus.NoCheck
		val now = System.currentTimeMillis()
		val settings = globalSettingsRepository.getSettings().first()
		val last = settings.updateLastCheckMillis
		if (!force && last > 0 && now - last < 24 * 60 * 60 * 1000L) {
			return getCachedStatus()
		}

		return runCatching {
			val status = if (BuildConfig.DEBUG) checkDev() else checkRelease()
			when (status) {
				is AppUpdateStatus.UpdateAvailable -> {
					globalSettingsRepository.updateSettings {
						updateLastCheckMillis = now
						updateLatestVersion = status.latestVersion
						updateLatestUrl = status.releaseUrl
					}
				}
				AppUpdateStatus.UpToDate -> {
					globalSettingsRepository.updateSettings {
						updateLastCheckMillis = now
						updateLatestVersion = BuildConfig.VERSION_NAME
						updateLatestUrl = FDROID_PACKAGE_URL
					}
				}
				AppUpdateStatus.NoCheck -> {}
			}
			val dismissed = globalSettingsRepository.getSettings().first().updateDismissedVersion
			if (status is AppUpdateStatus.UpdateAvailable && status.latestVersion == dismissed) {
				AppUpdateStatus.NoCheck
			} else status
		}.getOrElse { getCachedStatus() }
	}

	private suspend fun checkRelease(): AppUpdateStatus {
		val release = httpClient.get(URL_GITHUB_RELEASES_API).body<GitHubRelease>()
		return if (AppVersion.isNewer(release.tagName, BuildConfig.RELEASE_VERSION_NAME)) {
			AppUpdateStatus.UpdateAvailable(
				latestVersion = release.tagName,
				releaseUrl = release.htmlUrl,
				downloadUrl = release.assets.firstOrNull { it.name.equals("UntisPlus.apk", ignoreCase = true) }?.browserDownloadUrl,
				notes = release.body,
			)
		} else AppUpdateStatus.UpToDate
	}

	private suspend fun checkDev(): AppUpdateStatus {
		val localSha = BuildConfig.GIT_COMMIT_SHA
		if (localSha.isBlank() || localSha == "unknown") return AppUpdateStatus.NoCheck
		val compare = httpClient.get(
			com.deelabs.untisplus.data.model.github.GitHubApi.devCompareUrl(localSha)
		).body<com.deelabs.untisplus.data.model.github.GitHubCompare>()
		return if (compare.behindBy > 0) {
			AppUpdateStatus.UpdateAvailable(
				latestVersion = "dev (+${compare.behindBy})",
				releaseUrl = URL_GITHUB_DEV_BRANCH,
				downloadUrl = null,
				notes = null,
			)
		} else AppUpdateStatus.UpToDate
	}

	suspend fun dismiss(version: String) {
		globalSettingsRepository.updateSettings {
			updateDismissedVersion = version
		}
	}
}
