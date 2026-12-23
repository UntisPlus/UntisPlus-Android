package com.deelabs.untisplus.ui.pages.settings

import androidx.lifecycle.ViewModel
import com.deelabs.untisplus.data.repository.MasterDataRepository
import com.deelabs.untisplus.data.repository.UserSettingsRepository

class HiddenSubjectsViewModel constructor(
	val userSettingsRepository: UserSettingsRepository,
	val masterDataRepository: MasterDataRepository,
) : ViewModel()
