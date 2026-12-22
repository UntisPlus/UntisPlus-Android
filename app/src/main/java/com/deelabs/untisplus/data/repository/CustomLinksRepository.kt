package com.deelabs.untisplus.data.repository

import android.util.Log
import com.deelabs.untisplus.model.rest.HomeIntegrationSection
import com.deelabs.untisplus.modules.UserApiFactory

/** A school-configured link from the official app's home integrations. */
data class CustomLink(
	val name: String,
	val url: String,
)

interface CustomLinksRepository {
	suspend fun load(): Result<List<CustomLink>>
}

/**
 * Reads school-configured home integrations through the generated REST client.
 *
 * Uses `GET /view/v2/home` (official Untis Mobile path) and falls back to
 * `GET /view/v1/home` for servers that do not expose v2.
 */
class RestCustomLinksRepository constructor(
	private val userApiFactory: UserApiFactory,
) : CustomLinksRepository {
	override suspend fun load(): Result<List<CustomLink>> = runCatching {
		val api = userApiFactory.create()
		val sections = runCatching { api.getHomeV2().body().integrationsSection }
			.onFailure {
				Log.w(TAG, "GET /view/v2/home failed, falling back to /view/v1/home", it)
			}
			.getOrElse { api.getHome().body().integrationsSection }

		mapHomeIntegrations(sections)
	}
}

internal fun mapHomeIntegrations(sections: List<HomeIntegrationSection>?): List<CustomLink> {
	return sections.orEmpty().mapNotNull { section ->
		val url = section.url?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
		val name = section.name?.takeIf { it.isNotBlank() } ?: url
		CustomLink(name = name, url = url)
	}
}

private const val TAG = "CustomLinksRepository"
