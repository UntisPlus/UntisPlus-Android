package com.deelabs.untisplus.ui.navigation

import androidx.annotation.StringRes
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import kotlinx.serialization.Serializable

object AppRoutes {
	@Serializable
	data object Splash

	@Serializable
	data class Timetable(
		val type: ElementType? = null,
		val id: Long? = null,
	) {
		constructor(element: PeriodElement?) : this(element?.type, element?.id)

		fun getElement(): PeriodElement? {
			return PeriodElement(
				type ?: return null,
				id ?: return null
			)
		}
	}

	@Serializable
	data object Login

	@Serializable
	data class LoginDataInput(
		val demoLogin: Boolean = false,
		val profileUpdate: Boolean = false,
		val schoolInfoSerialized: String? = null,
		val userId: Long = -1,
		val autoLoginData: String? = null
	)

	@Serializable
	data class LoginSso(
		val schoolInfoSerialized: String
	)

	@Serializable
	data object InfoCenter {
		@Serializable
		data object Messages

		@Serializable
		data object Events

		@Serializable
		data object Absences

		@Serializable
		data object OfficeHours
	}

	@Serializable
	data object Holidays

	/** Official lesson topics / teaching contents overview. */
	@Serializable
	data object LessonContent

	@Serializable
	data object RoomFinder

	@Serializable
	data object TeacherAbsences

	/** Local-only teacher absence tracker built from direct WebUntis timetables. */
	@Serializable
	data object TeacherAbsencesLocal

	/** Parents' day appointments (official: `R_PARENTSDAY`). */
	@Serializable
	data object ParentDay

	/** Teacher substitution requests from the school's planning module. */
	@Serializable
	data object SubstitutionRequests

	/** Teacher-facing list of absences in the current user's lessons. */
	@Serializable
	data object StudentAbsences

	/** Teacher-facing class register entries in the current user's lessons. */
	@Serializable
	data object ClassRegister

	@Serializable
	data object Settings {

		@Serializable
		data object Categories

		@Serializable
		data object General

		@Serializable
		data object Styling

		@Serializable
		data object Calendar

		@Serializable
		data object ImportedCalendars

		@Serializable
		data object DeviceCalendars

		@Serializable
		data class Timetable(@StringRes val highlightTitle: Int = -1)

		@Serializable
		data object HiddenSubjects

		@Serializable
		data object Notifications

		@Serializable
		data object ChangeSubscriptions

		@Serializable
		data object ContactData

		@Serializable
		data object About {

			@Serializable
			data object Libraries

			@Serializable
			data object Contributors
		}
	}
}
