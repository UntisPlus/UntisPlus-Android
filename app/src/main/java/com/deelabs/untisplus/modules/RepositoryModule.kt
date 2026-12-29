package com.deelabs.untisplus.modules

import com.deelabs.untisplus.data.repository.AppUpdateRepository
import com.deelabs.untisplus.data.repository.GlobalSettingsRepository
import com.deelabs.untisplus.data.repository.CurrentUserProvider
import com.deelabs.untisplus.data.repository.ChildSelectionRepository
import com.deelabs.untisplus.data.repository.ClassRegisterRepository
import com.deelabs.untisplus.data.repository.CustomLinksRepository
import com.deelabs.untisplus.data.repository.DefaultChildSelectionRepository
import com.deelabs.untisplus.data.repository.DefaultSubstitutionPlanningRepository
import com.deelabs.untisplus.data.repository.DataStoreProxyCompatibilityStore
import com.deelabs.untisplus.data.repository.DeviceCalendarRepository
import com.deelabs.untisplus.data.repository.ImportedCalendarRepository
import com.deelabs.untisplus.data.repository.RestClassRegisterRepository
import com.deelabs.untisplus.data.repository.InfoCenterRepository
import com.deelabs.untisplus.data.repository.MasterDataRepository
import com.deelabs.untisplus.data.repository.MessagesRepository
import com.deelabs.untisplus.data.repository.ProxyCompatibilityStore
import com.deelabs.untisplus.data.repository.ProxyRepository
import com.deelabs.untisplus.data.repository.RestCustomLinksRepository
import com.deelabs.untisplus.data.repository.StudentDirectoryRepository
import com.deelabs.untisplus.data.repository.SubstitutionPlanningRepository
import com.deelabs.untisplus.data.repository.TimetableChangeBus
import com.deelabs.untisplus.data.repository.TimetableRepository
import com.deelabs.untisplus.data.repository.UntisInfoCenterRepository
import com.deelabs.untisplus.data.repository.UntisMasterDataRepository
import com.deelabs.untisplus.data.repository.UntisMessagesRepository
import com.deelabs.untisplus.data.repository.UntisTimetableRepository
import com.deelabs.untisplus.data.repository.UserRepository
import com.deelabs.untisplus.data.repository.UserSettingsRepository
import com.deelabs.untisplus.mappers.TimetableMapper
import com.deelabs.untisplus.notifications.AndroidInfoCenterNotifier
import com.deelabs.untisplus.notifications.DefaultInfoCenterNotificationController
import com.deelabs.untisplus.notifications.InfoCenterNotificationController
import com.deelabs.untisplus.notifications.InfoCenterNotificationStore
import com.deelabs.untisplus.notifications.InfoCenterNotifier
import com.deelabs.untisplus.notifications.ProtoInfoCenterNotificationStore
import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.module

val repositoryModule = module {
	single<UserRepository> { UserRepository(get(), get(), get()) }

	single<CurrentUserProvider> { get<UserRepository>() }

	single<ImportedCalendarRepository> {
		ImportedCalendarRepository(get(), get(), get(named("ics")), androidContext())
	}

	single { DeviceCalendarRepository(androidContext()) }

	single<ProxyCompatibilityStore> { DataStoreProxyCompatibilityStore(get(), get()) }

	single {
		ProxyRepository(get(), get(), get(), get(), get(), get(), get(), get(), get(), get())
	}

	single { TimetableChangeBus() }

	factory<UserSettingsRepository> { UserSettingsRepository(get(), get()) }

	factory { GlobalSettingsRepository(get()) }

	factory { AppUpdateRepository(get(named("json")), get()) }

	factory { com.deelabs.untisplus.data.repository.ApiRecommendationRepository(get(named("json"))) }

	factory<InfoCenterNotificationStore> { ProtoInfoCenterNotificationStore(get()) }

	single<InfoCenterNotifier> { AndroidInfoCenterNotifier(androidContext()) }

	factory<InfoCenterNotificationController> { DefaultInfoCenterNotificationController(get(), get()) }

	single<StudentDirectoryRepository> { StudentDirectoryRepository(get(), get()) }

	factory { com.deelabs.untisplus.data.repository.LocalAbsenceNotesRepository(androidContext()) }

	factory { com.deelabs.untisplus.data.repository.LocalTeacherAbsencesRepository(get(), get()) }

	factory<MasterDataRepository> { UntisMasterDataRepository(get(), get(), get(), getOrNull()) }

	factory<TimetableRepository> {
		UntisTimetableRepository(get(), get(), get(named("cacheDir")), get(), get())
	}

	factory<InfoCenterRepository> {
		UntisInfoCenterRepository(
			get(), get(), get(), get(), get(), get(), get(named("cacheDir")), get()
		)
	}

	single<MessagesRepository> {
		UntisMessagesRepository(get(), get(named("cacheDir")), get())
	}

	single<CustomLinksRepository> { RestCustomLinksRepository(get()) }

	single<SubstitutionPlanningRepository> { DefaultSubstitutionPlanningRepository(get(), get(), get()) }

	single<ChildSelectionRepository> { DefaultChildSelectionRepository() }

	factory<ClassRegisterRepository> { RestClassRegisterRepository(get(), get(), get(), get(), get(), get()) }

	factory { TimetableMapper(get(), get(), get(), get()) }
}
