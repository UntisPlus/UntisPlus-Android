package com.deelabs.untisplus.ui.pages.infocenter

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.deelabs.untisplus.ui.navigation.AppRoutes
import com.deelabs.untisplus.ui.pages.infocenter.fragments.EventsUiState
import com.deelabs.untisplus.ui.pages.infocenter.fragments.InfoCenterAbsences
import com.deelabs.untisplus.ui.pages.infocenter.fragments.InfoCenterEvents
import com.deelabs.untisplus.ui.pages.infocenter.fragments.InfoCenterMessages
import com.deelabs.untisplus.ui.pages.infocenter.fragments.InfoCenterOfficeHours

fun NavGraphBuilder.infoCenterNav(
    viewModel: InfoCenterViewModel
) {
    val pages = listOf(
        AppRoutes.InfoCenter.Messages,
        AppRoutes.InfoCenter.Events,
        AppRoutes.InfoCenter.Absences,
        AppRoutes.InfoCenter.OfficeHours
    ).map { it::class.qualifiedName }
    
    val slideDirection: AnimatedContentTransitionScope<NavBackStackEntry>.() -> AnimatedContentTransitionScope.SlideDirection = {
        if (pages.indexOf(initialState.destination.route) < pages.indexOf(targetState.destination.route))
            AnimatedContentTransitionScope.SlideDirection.Left
        else
            AnimatedContentTransitionScope.SlideDirection.Right
    }

    composable<AppRoutes.InfoCenter.Messages>(
        enterTransition = { slideIntoContainer(slideDirection()) },
        exitTransition = { slideOutOfContainer(slideDirection()) },
        popEnterTransition = { slideIntoContainer(slideDirection()) },
        popExitTransition = { slideOutOfContainer(slideDirection()) }
    ) {
        InfoCenterMessages(viewModel)
    }

    composable<AppRoutes.InfoCenter.Events>(
        enterTransition = { slideIntoContainer(slideDirection()) },
        exitTransition = { slideOutOfContainer(slideDirection()) },
        popEnterTransition = { slideIntoContainer(slideDirection()) },
        popExitTransition = { slideOutOfContainer(slideDirection()) }
    ) {
		val eventsPages by viewModel.eventsPages.collectAsStateWithLifecycle()
		var selectedEventChildId by remember { mutableStateOf<Long?>(null) }
        InfoCenterEvents(
            uiState = eventsPages[selectedEventChildId] ?: EventsUiState.Loading,
            children = viewModel.children,
            selectedChildId = selectedEventChildId,
            onSelectChild = { selectedEventChildId = it },
            proxyAvailable = viewModel.canUseHomeworkFlags,
            onSetHomeworkDone = viewModel::setHomeworkDone
        )
    }

    composable<AppRoutes.InfoCenter.Absences>(
        enterTransition = { slideIntoContainer(slideDirection()) },
        exitTransition = { slideOutOfContainer(slideDirection()) },
        popEnterTransition = { slideIntoContainer(slideDirection()) },
        popExitTransition = { slideOutOfContainer(slideDirection()) }
    ) {
		val absencesState by viewModel.absencesState.collectAsStateWithLifecycle()
        InfoCenterAbsences(
            uiState = absencesState,
            proxyAvailable = viewModel.canUseAbsenceNotes,
            children = viewModel.children,
            onSetNote = viewModel::setAbsenceNote,
            onSubmitOwnAbsence = viewModel::submitOwnAbsence,
            onSubmitExcuse = viewModel::submitExcuse
        )
    }

    composable<AppRoutes.InfoCenter.OfficeHours>(
        enterTransition = { slideIntoContainer(slideDirection()) },
        exitTransition = { slideOutOfContainer(slideDirection()) },
        popEnterTransition = { slideIntoContainer(slideDirection()) },
        popExitTransition = { slideOutOfContainer(slideDirection()) }
    ) {
		val officeHoursState by viewModel.officeHoursState.collectAsStateWithLifecycle()
		val officeHourRegistrationState by viewModel.officeHourRegistrationState.collectAsStateWithLifecycle()
		val selectedOfficeHour by viewModel.selectedOfficeHour.collectAsStateWithLifecycle()
        InfoCenterOfficeHours(
            uiState = officeHoursState,
            registrationState = officeHourRegistrationState,
            selectedOfficeHour = selectedOfficeHour,
            onSelectOfficeHour = viewModel::onOfficeHourSelected,
            onDismissOfficeHour = viewModel::onOfficeHourDismiss
        )
    }
}
