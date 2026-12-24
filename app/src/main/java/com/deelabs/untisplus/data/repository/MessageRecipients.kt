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

	/** Raw official option values that map to the "colleagues" / "staff" recipient screen. */
	val colleagueOptions = setOf(STAFF, COLLEAGUES)

	/** Display label for an option matching Untis Mobile's compose bottom sheet. */
	fun label(option: String): String = when (option) {
		STUDENTS -> "Students"
		PARENTS -> "Parents"
		CUSTOM -> "Custom"
		TEACHER -> "Teacher"
		STAFF, COLLEAGUES -> "Colleagues"
		REPLY -> "Reply"
		else -> option.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
	}

	/** Section types returned in `RecipientSectionsResponse.sections` for PARENTS/STUDENTS. */
	object SectionTypes {
		const val NORMAL_LESSONS = "NORMAL_LESSONS"
		const val SUBSTITUTIONS = "SUBSTITUTIONS"
		const val CLASSTEACHER = "CLASSTEACHER"

		fun label(type: String): String = when (type) {
			NORMAL_LESSONS -> "My classes"
			SUBSTITUTIONS -> "My substitutions"
			CLASSTEACHER, "CLASS_TEACHERS" -> "Class teacher"
			"TEACHERS" -> "My teachers"
			"OTHERS" -> "Others"
			else -> type.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
		}
	}

	/** Official CustomRoles filter category labels. */
	object FilterTypes {
		fun label(type: String, subFilterName: String? = null): String = when (type) {
			"CLASS" -> "Classes"
			"DEPARTMENT" -> "Departments"
			"ROLE" -> "Roles"
			"USER_GROUP" -> "Groups"
			"QUICK" -> "Lists"
			"DYNAMIC" -> "List (dyn.)"
			"SELECTED" -> "Selected"
			else -> subFilterName?.takeIf { it.isNotBlank() }
				?: type.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
		}
	}
}

/** Official `GET view/v1/messages/permissions` capabilities used to gate messenger UI. */
data class MessagePermissions(
	val recipientOptions: List<String> = emptyList(),
	val allowRequestReadConfirmation: Boolean = false,
	val canForbidReplies: Boolean = false,
	val showSentTab: Boolean = true,
	val showDraftsTab: Boolean = true,
	val maxFileCount: Int = 1,
	val maxFileSize: Long = 100_000L,
	val recipientSearchMaxResult: Int = 100,
)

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
	val sectionType: String? = null,
	val tags: List<String> = emptyList(),
)
