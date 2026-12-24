package com.deelabs.untisplus.data.repository

import android.content.Context

/** Device-local notes for absences, used for official-direct (non-proxy) accounts. */
class LocalAbsenceNotesRepository(
	private val context: Context,
) {
	private fun prefs(userId: Long) =
		context.getSharedPreferences("absence_notes_$userId", Context.MODE_PRIVATE)

	fun load(userId: Long): Map<Long, String> =
		prefs(userId).all.mapNotNull { (key, value) ->
			key.toLongOrNull()?.let { id -> (value as? String)?.takeIf { it.isNotBlank() }?.let { id to it } }
		}.toMap()

	fun save(userId: Long, absenceId: Long, note: String) {
		prefs(userId).edit().apply {
			if (note.isBlank()) remove(absenceId.toString()) else putString(absenceId.toString(), note)
			apply()
		}
	}
}
