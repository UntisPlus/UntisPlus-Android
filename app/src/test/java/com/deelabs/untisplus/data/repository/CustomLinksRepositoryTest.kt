package com.deelabs.untisplus.data.repository

import com.deelabs.untisplus.model.rest.HomeIntegrationSection
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CustomLinksRepositoryTest {

	@Test
	fun `maps v2 home integrations with url and keeps blank-name fallback`() {
		val links = mapHomeIntegrations(
			listOf(
				HomeIntegrationSection(
					id = 1L,
					name = "School Portal",
					url = "https://portal.example.invalid",
					iconName = "web",
					type = HomeIntegrationSection.Type.WEB,
					appId = null,
					isMessenger = false,
				),
				HomeIntegrationSection(
					id = 2L,
					name = "",
					url = "https://name-missing.example.invalid",
					iconName = null,
					type = HomeIntegrationSection.Type.APP,
					appId = "com.example.app",
					isMessenger = false,
				),
			)
		)

		assertEquals(
			listOf(
				CustomLink(name = "School Portal", url = "https://portal.example.invalid"),
				CustomLink(name = "https://name-missing.example.invalid", url = "https://name-missing.example.invalid"),
			),
			links
		)
	}

	@Test
	fun `drops integrations without usable url and tolerates null section list`() {
		val links = mapHomeIntegrations(
			listOf(
				HomeIntegrationSection(
					id = 1L,
					name = "Broken",
					url = "",
					iconName = null,
					type = null,
					appId = null,
					isMessenger = null,
				),
				HomeIntegrationSection(
					id = 2L,
					name = "Null url",
					url = null,
					iconName = null,
					type = null,
					appId = null,
					isMessenger = null,
				),
			)
		)

		assertEquals(emptyList<CustomLink>(), links)
		assertEquals(emptyList<CustomLink>(), mapHomeIntegrations(null))
	}
}
