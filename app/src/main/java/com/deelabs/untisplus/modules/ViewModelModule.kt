package com.deelabs.untisplus.modules

import androidx.compose.material3.ColorScheme
import androidx.lifecycle.SavedStateHandle
import com.deelabs.untisplus.ui.pages.classregister.ClassRegisterViewModel
import com.deelabs.untisplus.ui.pages.classregister.StudentAbsencesViewModel
import com.deelabs.untisplus.ui.pages.infocenter.InfoCenterViewModel
import com.deelabs.untisplus.ui.pages.login.LoginViewModel
import com.deelabs.untisplus.ui.pages.login.datainput.LoginDataInputViewModel
import com.deelabs.untisplus.ui.pages.login.schoolsearch.SchoolSearchViewModel
import com.deelabs.untisplus.ui.pages.login.sso.SsoLoginViewModel
import com.deelabs.untisplus.ui.pages.main.MainViewModel
import com.deelabs.untisplus.ui.pages.parentsday.ParentDayViewModel
import com.deelabs.untisplus.ui.pages.roomfinder.RoomFinderViewModel
import com.deelabs.untisplus.ui.pages.settings.CalendarSubscriptionsViewModel
import com.deelabs.untisplus.ui.pages.settings.ChangeSubscriptionsViewModel
import com.deelabs.untisplus.ui.pages.settings.ImportedCalendarsViewModel
import com.deelabs.untisplus.ui.pages.settings.SettingsScreenViewModel
import com.deelabs.untisplus.ui.pages.settings.HiddenSubjectsViewModel
import com.deelabs.untisplus.ui.pages.settings.contactdata.ContactDataViewModel
import com.deelabs.untisplus.ui.pages.settings.automute.AutoMuteSettingsViewModel
import com.deelabs.untisplus.ui.pages.substitutionrequests.SubstitutionRequestsViewModel
import com.deelabs.untisplus.ui.pages.teacherabsences.TeacherAbsencesViewModel
import com.deelabs.untisplus.ui.pages.teacherabsences.LocalTeacherAbsencesViewModel
import com.deelabs.untisplus.ui.pages.holidays.HolidaysViewModel
import com.deelabs.untisplus.ui.pages.lessoncontent.LessonContentViewModel
import com.deelabs.untisplus.ui.pages.timetable.TimetableDrawerViewModel
import com.deelabs.untisplus.ui.pages.timetable.TimetableViewModel
import com.deelabs.untisplus.ui.pages.settings.DeviceCalendarsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

val viewModelModule = module {
	viewModelOf(::MainViewModel)

	viewModel { params ->
		TimetableViewModel(
			navigator = get(),
			userSettingsRepository = get(),
			timetableMapper = get(),
			importedCalendarRepository = get(),
			deviceCalendarRepository = get(),
			userRepository = get(),
			timetableRepository = get(),
			infoCenterRepository = get(),
			masterDataRepository = get(),
			timetableChangeBus = get(),
			clock = get(),
			weekLogicService = get(),
			buildConfigFieldsProvider = get(),
			savedStateHandle = params.get<SavedStateHandle>(),
			infoCenterNotificationController = get(),
			appUpdateRepository = get(),
		)
	}

	viewModelOf(::RoomFinderViewModel)

	viewModelOf(::ParentDayViewModel)

	viewModelOf(::SubstitutionRequestsViewModel)

	viewModelOf(::TeacherAbsencesViewModel)

	viewModelOf(::LocalTeacherAbsencesViewModel)

	viewModelOf(::HiddenSubjectsViewModel)

	viewModelOf(::HolidaysViewModel)

	viewModelOf(::LessonContentViewModel)

	viewModelOf(::StudentAbsencesViewModel)

	viewModelOf(::ClassRegisterViewModel)

	viewModel {
		TimetableDrawerViewModel(
			userSettingsRepository = get(),
			navigator = get(),
			masterDataRepository = get(),
			customLinksRepository = get(),
			userRepository = get(),
			childSelectionRepository = get(),
			substitutionPlanningRepository = get(),
		)
	}

	viewModelOf(::ImportedCalendarsViewModel)
	viewModelOf(::DeviceCalendarsViewModel)

	viewModelOf(::CalendarSubscriptionsViewModel)

	viewModelOf(::ChangeSubscriptionsViewModel)

	viewModelOf(::ContactDataViewModel)

	viewModel { params ->
		SsoLoginViewModel(
			navigator = get(),
			savedStateHandle = params.get<SavedStateHandle>(),
		)
	}

	viewModelOf(::LoginViewModel)

	viewModel { params ->
		LoginDataInputViewModel(
			userDao = get(),
			schoolSearchApi = get(),
			userDataApi = get(),
			timetableRepository = get(),
			weekLogicService = get(),
			navigator = get(),
			userRepository = get(),
			proxyRepository = get(),
			codeScanService = get(),
			apiRecommendationRepository = get(),
			cacheDir = get(named("cacheDir")),
			savedStateHandle = params.get<SavedStateHandle>(),
		)
	}

	viewModelOf(::SchoolSearchViewModel)

	viewModel { params ->
		AutoMuteSettingsViewModel(
			userDao = get(),
			userSettingsRepository = get(),
			autoMuteService = get(),
			savedStateHandle = params.get<SavedStateHandle>(),
		)
	}

	viewModelOf(::InfoCenterViewModel)

	viewModel { params ->
		SettingsScreenViewModel(
			globalSettingsRepository = get(),
			userRepository = get(),
			userSettingsRepository = get(),
			autoMuteService = get(),
			savedStateHandle = params.get<SavedStateHandle>(),
			masterDataRepository = get(),
			httpClient = get(named("json")),
			colorScheme = params.get<ColorScheme>(),
			proxyRepository = get(),
			userApiFactory = get(),
			userDataApi = get(),
		)
	}
}
