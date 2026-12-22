package com.deelabs.untisplus.api.model.request

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
data class PublicClassRegEventsParams(
	val startDate: Int,
	val endDate: Int,
) : BaseParams() {
	constructor(startDate: LocalDate, endDate: LocalDate) : this(
		startDate = startDate.toUntisDateInt(),
		endDate = endDate.toUntisDateInt(),
	)
}

private fun LocalDate.toUntisDateInt(): Int = year * 10000 + monthNumber * 100 + dayOfMonth
