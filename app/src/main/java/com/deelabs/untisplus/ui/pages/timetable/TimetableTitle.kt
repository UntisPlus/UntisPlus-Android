package com.deelabs.untisplus.ui.pages.timetable

import com.deelabs.untisplus.R
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.data.repository.ClassTeacherRef
import com.deelabs.untisplus.data.repository.MasterDataRepository

/**
 * Resolves the top timetable title from locally available data.
 *
 * A requested element means the user explicitly picked another timetable, so
 * that element's full name must win over the signed-in profile name. The
 * profile name is only used for the personal timetable (or when no element was
 * requested at all), matching v1.2.0. Name lookup itself is handled by
 * [MasterDataRepository], which resolves inactive elements and blank long
 * names instead of returning the `?` sentinel for a known element.
 */
internal fun timetableTitle(
	requestedElement: PeriodElement?,
	personalElement: PeriodElement?,
	masterDataRepository: MasterDataRepository,
	profileTitle: String,
	childNames: Map<Long, String> = emptyMap(),
	studentNames: Map<Long, String> = emptyMap(),
): String {
	val target = requestedElement ?: return profileTitle
	if (target == personalElement) return profileTitle
	if (target.type == ElementType.STUDENT) {
		(childNames[target.id] ?: studentNames[target.id])?.let { return it }
		masterDataRepository.getLongName(target).takeIf { it != MasterDataRepository.ELEMENT_NAME_UNKNOWN }?.let { return it }
		masterDataRepository.getShortName(target).takeIf { it != MasterDataRepository.ELEMENT_NAME_UNKNOWN }?.let { return it }
		return target.id.toString()
	}
	return masterDataRepository.getLongName(target)
}

/** A clickable reference in the timetable header subtitle. */
data class HeaderLink(val label: String, val element: PeriodElement)

/** Subtitle under the timetable title, linking to related class/teacher timetables. */
data class TimetableHeaderInfo(
	val prefixRes: Int? = null,
	val links: List<HeaderLink> = emptyList(),
)

/** Responsible class teacher(s) for a class/student timetable, or class(es) for a teacher timetable. */
internal fun timetableHeaderInfo(
	requestedElement: PeriodElement?,
	personalElement: PeriodElement?,
	masterDataRepository: MasterDataRepository,
	classTeachers: Map<Long, List<ClassTeacherRef>>,
): TimetableHeaderInfo? {
	val displayed = requestedElement ?: personalElement ?: return null
	return when (displayed.type) {
		ElementType.CLASS, ElementType.STUDENT -> {
			val classId = when (displayed.type) {
				ElementType.CLASS -> displayed.id.takeIf { it > 0 }
				ElementType.STUDENT -> masterDataRepository.classOfStudent(displayed.id)
				else -> null
			} ?: return null
			val teachers = classTeachers[classId].orEmpty()
			if (teachers.isEmpty()) return null
			TimetableHeaderInfo(
				links = teachers.map { HeaderLink(it.name, PeriodElement(ElementType.TEACHER, it.id)) }
			)
		}
		ElementType.TEACHER -> {
			val classes = classTeachers
				.filter { (_, teachers) -> teachers.any { it.id == displayed.id } }
				.keys
				.sorted()
				.map { classId ->
					val name = masterDataRepository.getShortName(classId, ElementType.CLASS, "").takeIf { it.isNotBlank() }
						?: classId.toString()
					HeaderLink(name, PeriodElement(ElementType.CLASS, classId))
				}
			if (classes.isEmpty()) return null
			TimetableHeaderInfo(prefixRes = R.string.timetable_class_teacher_of, links = classes)
		}
		else -> null
	}
}
