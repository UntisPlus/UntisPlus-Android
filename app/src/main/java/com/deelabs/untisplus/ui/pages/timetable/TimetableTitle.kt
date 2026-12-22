package com.deelabs.untisplus.ui.pages.timetable

import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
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

/** Class and responsible class teacher(s) for a student or class timetable. */
data class TimetableHeaderInfo(
	val className: String,
	val teachers: List<String>,
)

internal fun timetableHeaderInfo(
	requestedElement: PeriodElement?,
	personalElement: PeriodElement?,
	masterDataRepository: MasterDataRepository,
	classTeachers: Map<Long, List<String>>,
): TimetableHeaderInfo? {
	val displayed = requestedElement ?: personalElement ?: return null
	val classId = when (displayed.type) {
		ElementType.CLASS -> displayed.id.takeIf { it > 0 }
		ElementType.STUDENT -> masterDataRepository.classOfStudent(displayed.id)
		else -> null
	} ?: return null
	val className = masterDataRepository.getShortName(classId, ElementType.CLASS, "")
	val teachers = classTeachers[classId].orEmpty().filter { it.isNotBlank() }.distinct()
	if (className.isBlank() && teachers.isEmpty()) return null
	return TimetableHeaderInfo(className, teachers)
}
