package com.deelabs.untisplus.domain

import com.deelabs.untisplus.api.model.response.ParentDayAppointmentsResult
import com.deelabs.untisplus.data.repository.InfoCenterRepository

class GetParentDayAppointmentsUseCase constructor(
	private val infoCenterRepository: InfoCenterRepository
) {
	suspend operator fun invoke(): Result<ParentDayAppointmentsResult> = runCatching {
		infoCenterRepository.getParentDayAppointments()
	}
}
