package com.deelabs.untisplus.data.repository

/** Official recipient options exposed by `GET view/v1/messages/permissions` (`recipientOptions`). */
object MessageRecipientOptions {
	const val STUDENTS = "STUDENTS"
	const val PARENTS = "PARENTS"
	const val CUSTOM = "CUSTOM"
	const val TEACHER = "TEACHER"
	const val STAFF = "STAFF"
	const val REPLY = "REPLY"
	const val COLLEAGUES = "COLLEAGUES"

	/** Human-readable label for an option; grouped options (TEACHER/STAFF/COLLEAGUES) are shown as colleagues. */
	fun label(option: String): String = when (option) {
		STUDENTS -> "Students"
		PARENTS -> "Parents"
		CUSTOM -> "Custom"
		TEACHER, STAFF, COLLEAGUES -> "Colleagues"
		REPLY -> "Reply"
		else -> option.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
	}
}

/** One selectable filter value (class, department, role, user group) from the official filter endpoint. */
data class MessageRecipientFilterItem(
	val name: String,
	val referenceId: String,
)

/** A filter category (CLASS, ROLE, DEPARTMENT, USER_GROUP, ...) from `GET view/v2/messages/recipients/{option}/filter`. */
data class MessageRecipientFilter(
	val type: String,
	val subFilterName: String? = null,
	val items: List<MessageRecipientFilterItem> = emptyList(),
)

/** A selectable recipient (person or recipient group) from `GET view/v1/messages/recipients/{option}`. */
data class MessageRecipientItem(
	val key: String,
	val displayName: String,
	val subtitle: String? = null,
	val userIds: List<Long>,
	val groupId: String? = null,
)
