package com.deelabs.untisplus.models

import java.time.LocalDateTime

/**
 * A single event from a device calendar (Android Calendar Provider), ready to be
 * overlaid on the week view.
 */
data class DeviceCalendarEventItem(
	val calendarId: Long,
	val summary: String,
	val description: String?,
	val location: String?,
	val start: LocalDateTime,
	val end: LocalDateTime,
	val allDay: Boolean,
	val color: Int,
) : TimetableItem
