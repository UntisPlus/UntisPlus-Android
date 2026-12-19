package com.deelabs.untisplus.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

data class DeviceCalendarInfo(
	val id: Long,
	val name: String,
	val color: Int,
	val accountName: String?,
)

data class DeviceCalendarEvent(
	val calendarId: Long,
	val title: String,
	val description: String?,
	val location: String?,
	val start: LocalDateTime,
	val end: LocalDateTime,
	val allDay: Boolean,
	val color: Int,
)

/**
 * Reads calendars and events already synced on the device (Android Calendar Provider).
 * This is used to overlay system calendars (e.g. Outlook synced to the phone) on the timetable.
 */
class DeviceCalendarRepository(
	private val context: Context,
) {
	fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(
		context,
		Manifest.permission.READ_CALENDAR
	) == PackageManager.PERMISSION_GRANTED

	suspend fun listCalendars(): List<DeviceCalendarInfo> = withContext(Dispatchers.IO) {
		if (!hasPermission()) return@withContext emptyList()
		val resolver = context.contentResolver
		val projection = arrayOf(
			CalendarContract.Calendars._ID,
			CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
			CalendarContract.Calendars.CALENDAR_COLOR,
			CalendarContract.Calendars.ACCOUNT_NAME,
		)

		val calendars = mutableListOf<DeviceCalendarInfo>()
		runCatching {
			resolver.query(
				CalendarContract.Calendars.CONTENT_URI,
				projection,
				null,
				null,
				CalendarContract.Calendars.CALENDAR_DISPLAY_NAME + " COLLATE NOCASE ASC"
			)?.use { cursor ->
				val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
				val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
				val colorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_COLOR)
				val accountIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
				while (cursor.moveToNext()) {
					calendars += DeviceCalendarInfo(
						id = cursor.getLong(idIdx),
						name = cursor.getString(nameIdx) ?: "(unnamed)",
						color = cursor.getInt(colorIdx),
						accountName = cursor.getString(accountIdx),
					)
				}
			}
		}
		calendars
	}

	suspend fun events(
		calendarIds: Set<Long>,
		from: LocalDate,
		to: LocalDate,
	): List<DeviceCalendarEvent> = withContext(Dispatchers.IO) {
		if (!hasPermission() || calendarIds.isEmpty()) return@withContext emptyList()

		val zone = ZoneId.systemDefault()
		val beginMillis = from.atStartOfDay(zone).toInstant().toEpochMilli()
		val endMillis = to.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

		val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
			.appendPath(beginMillis.toString())
			.appendPath(endMillis.toString())
			.build()

		val projection = arrayOf(
			CalendarContract.Instances.CALENDAR_ID,
			CalendarContract.Instances.TITLE,
			CalendarContract.Instances.DESCRIPTION,
			CalendarContract.Instances.EVENT_LOCATION,
			CalendarContract.Instances.BEGIN,
			CalendarContract.Instances.END,
			CalendarContract.Instances.ALL_DAY,
			CalendarContract.Instances.DISPLAY_COLOR,
			CalendarContract.Instances.CALENDAR_COLOR,
		)

		val placeholders = calendarIds.joinToString(",") { "?" }
		val selection = "${CalendarContract.Instances.CALENDAR_ID} IN ($placeholders)"
		val selectionArgs = calendarIds.map { it.toString() }.toTypedArray()

		val events = mutableListOf<DeviceCalendarEvent>()
		runCatching {
			context.contentResolver.query(
				uri,
				projection,
				selection,
				selectionArgs,
				CalendarContract.Instances.BEGIN + " ASC"
			)?.use { cursor ->
				val calIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_ID)
				val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
				val descIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DESCRIPTION)
				val locIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)
				val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
				val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
				val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
				val displayColorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DISPLAY_COLOR)
				val calendarColorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_COLOR)

				while (cursor.moveToNext()) {
					val allDay = cursor.getInt(allDayIdx) != 0
					val beginMs = cursor.getLong(beginIdx)
					val endMs = cursor.getLong(endIdx)
					val start: LocalDateTime
					val end: LocalDateTime
					if (allDay) {
						// All-day events are stored in UTC.
						start = Instant.ofEpochMilli(beginMs).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay()
						val endDate = Instant.ofEpochMilli(endMs).atZone(ZoneOffset.UTC).toLocalDate()
						end = endDate.atStartOfDay()
					} else {
						start = Instant.ofEpochMilli(beginMs).atZone(zone).toLocalDateTime()
						end = Instant.ofEpochMilli(endMs).atZone(zone).toLocalDateTime()
					}

					val displayColor = if (!cursor.isNull(displayColorIdx)) cursor.getInt(displayColorIdx) else null
					val calendarColor = if (!cursor.isNull(calendarColorIdx)) cursor.getInt(calendarColorIdx) else 0xFF00897B.toInt()
					events += DeviceCalendarEvent(
						calendarId = cursor.getLong(calIdIdx),
						title = cursor.getString(titleIdx) ?: "(no title)",
						description = cursor.getString(descIdx),
						location = cursor.getString(locIdx),
						start = start,
						end = end,
						allDay = allDay,
						color = displayColor ?: calendarColor,
					)
				}
			}
		}
		events
	}
}
