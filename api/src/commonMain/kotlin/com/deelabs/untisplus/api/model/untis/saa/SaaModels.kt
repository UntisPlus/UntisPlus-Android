package com.deelabs.untisplus.api.model.untis.saa

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class SaaDataRequestDto(
	val classId: Long? = null,
	val dateRange: SaaDateRangeDto? = null,
	val dateRangeType: String? = null, // DAY,WEEK,MONTH,SCHOOL_YEAR,LAST_WEEK,LAST_14_DAYS,LAST_30_DAYS
	val studentId: Long? = null,
	val studentGroupId: Long? = null,
	val excuseStatusType: String? = null, // OPEN,NOT_EXCUSED,EXCUSED
	val filterForMissingLGNotifications: Boolean? = null,
)

@Serializable
data class SaaDateRangeDto(
	val start: String,
	val end: String,
)

@Serializable
data class SaaDataResponseDto(
	val absences: List<SaaAbsenceDto> = emptyList(),
	val dateRange: SaaDateRangeDto? = null,
	val dateRangeType: String? = null,
)

@Serializable
data class SaaMetaDataDto(
	val canEditReason: Boolean = false,
	val classes: List<SaaClassDto> = emptyList(),
	val defaultReasonId: Long? = null,
	val defaultExcuseStatusId: Long? = null,
	val reasons: List<SaaReasonDto> = emptyList(),
	val excuseStatuses: List<SaaExcuseStatusDto> = emptyList(),
	val assignmentGroups: List<SaaAssignmentGroupDto> = emptyList(),
	val filterIsActiveForMissingAbsenceParentNotification: Boolean = false,
)

@Serializable
data class SaaClassDto(val id: Long = 0, val name: String = "")

@Serializable
data class SaaReasonDto(val id: Long = 0, val name: String = "", val automaticNotificationEnabled: Boolean = false)

/** `type` is the official `ExcuseStatusType`: OPEN, NOT_EXCUSED, EXCUSED. */
@Serializable
data class SaaExcuseStatusDto(val id: Long = 0, val name: String = "", val type: String? = null)

@Serializable
data class SaaAssignmentGroupDto(val id: Long = 0, val name: String = "")

@Serializable
data class SaaAbsenceDto(
	val id: Long = 0,
	val deletable: Boolean = false,
	val duration: SaaDateRangeDto? = null,
	val editable: Boolean = false,
	val excuseText: String = "",
	val reason: SaaReasonDto? = null,
	val excuseStatus: SaaExcuseStatusDto? = null,
	val student: SaaStudentDto? = null,
	val text: String? = null,
	val studentOfAge: Boolean = false,
	val parentAutoNotificationStatus: String? = null,
	val parentManualNotificationStatus: String? = null,
	val excuseStatusEditable: Boolean = false,
)

@Serializable
enum class SubmitSaaAbsenceStrategy {
	ABSENCE_WRITE,
	ABSENCE_COMBINE,
	ABSENCE_WRITE_SEPARATE,
}

@Serializable
data class SubmitSaaAbsenceDto(
	val id: Long,
	val duration: SaaDateRangeDto,
	val excuseText: String = "",
	val reasonId: Long? = null,
	val excuseStatusId: Long,
	val studentId: Long,
	val text: String = "",
	val studentOfAge: Boolean = false,
	val parentAutoNotificationStatus: String? = null,
	val parentManualNotificationStatus: String? = null,
)

@Serializable
data class SubmitSaaAbsenceRequestDto(
	val saveStrategy: SubmitSaaAbsenceStrategy = SubmitSaaAbsenceStrategy.ABSENCE_WRITE,
	val itemToSave: SubmitSaaAbsenceDto,
)

@Serializable
data class SubmitSaaAbsenceResponseDto(
	val attendances: List<JsonElement> = emptyList(),
	val conflicts: List<JsonElement> = emptyList(),
	val modifiedAbsences: List<SaaAbsenceDto> = emptyList(),
	val separateSaveAllowed: Boolean = false,
)

@Serializable
data class SaaStudentDto(
	val id: Long = 0,
	val name: String = "",
	val studentOfAge: Boolean = false,
)
