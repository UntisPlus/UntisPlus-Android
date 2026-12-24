package com.deelabs.untisplus.ui.pages.timetable

import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.koin.androidx.compose.koinViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deelabs.untisplus.R
import com.deelabs.untisplus.data.repository.AppUpdateStatus
import com.deelabs.untisplus.data.repository.FDROID_PACKAGE_URL
import com.deelabs.untisplus.api.model.untis.absence.StudentAbsence
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.models.DeviceCalendarEventItem
import com.deelabs.untisplus.models.ImportedCalendarEventItem
import com.deelabs.untisplus.models.PeriodItem
import com.deelabs.untisplus.models.TimetableItem
import com.deelabs.untisplus.ui.animations.fullscreenDialogAnimationEnter
import com.deelabs.untisplus.ui.animations.fullscreenDialogAnimationExit
import com.deelabs.untisplus.ui.common.AppScaffold
import com.deelabs.untisplus.ui.common.DebugDesclaimerAction
import com.deelabs.untisplus.ui.common.ProfileSelectorAction
import com.deelabs.untisplus.ui.common.MessageBubble
import com.deelabs.untisplus.ui.common.disabled
import com.deelabs.untisplus.ui.dialogs.ProfileManagementDialog
import com.deelabs.untisplus.ui.functional.bottomInsets
import com.deelabs.untisplus.ui.functional.insetsPaddingValues
import com.deelabs.untisplus.ui.pages.timetable.details.TimetableItemDetailsDialog
import com.deelabs.untisplus.ui.weekview.Event
import com.deelabs.untisplus.ui.weekview.WeekViewCompose
import com.deelabs.untisplus.ui.weekview.WeekViewStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.toJavaLocalDateTime
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Timetable(
	viewModel: TimetableViewModel = koinViewModel()
	//factory: TimetableViewModel.Factory = hiltEntryPointViewModelFactory() // explained below
	/*viewModel: TimetableViewModel = hiltViewModel<TimetableViewModel, TimetableViewModel.Factory>(
		creationCallback = { factory -> factory.create(colorScheme, typography) }
	)*/
) {
	val ready by viewModel.ready.collectAsStateWithLifecycle()

	val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
	val scope = rememberCoroutineScope()
	val user = viewModel.currentUser
	val users by viewModel.allUsersState.collectAsStateWithLifecycle()

	val needsPersonalTimetable by viewModel.needsPersonalTimetable.collectAsStateWithLifecycle()
	val hourList by viewModel.hourList.collectAsStateWithLifecycle()
	val events by viewModel.events.collectAsStateWithLifecycle()
	val holidays by viewModel.holidays.collectAsStateWithLifecycle()
	val absences by viewModel.absences.collectAsStateWithLifecycle()
	val absenceReasonNames = remember(viewModel.masterDataRepository.userData) {
		viewModel.masterDataRepository.userData?.absenceReasons.orEmpty()
			.associate { it.id to it.longName.ifBlank { it.name } }
	}
	val absenceReasons = remember(absences, absenceReasonNames) {
		absences.mapNotNull { absence ->
			val reason = absence.absenceReason.trim().ifBlank { absenceReasonNames[absence.absenceReasonId].orEmpty() }.trim()
			if (reason.isEmpty()) null else absence.startDateTime.toJavaLocalDateTime().toLocalDate() to reason
		}.toMap()
	}
	val lastRefresh by viewModel.lastRefresh.collectAsStateWithLifecycle()
	val weekViewColorScheme by viewModel.weekViewColorScheme.collectAsStateWithLifecycle()
	val weekViewScale by viewModel.weekViewScale.collectAsStateWithLifecycle()
	val weekViewZoomEnabled by viewModel.weekViewZoomEnabled.collectAsStateWithLifecycle()
	val weekViewEventStyle by viewModel.weekViewEventStyle.collectAsStateWithLifecycle()
	val numDays by viewModel.numDays.collectAsStateWithLifecycle()
	val showImportedCalendars by viewModel.showImportedCalendars.collectAsStateWithLifecycle()
	val showDeviceCalendars by viewModel.showDeviceCalendars.collectAsStateWithLifecycle()
	val studentNames by viewModel.studentNames.collectAsStateWithLifecycle()
	val classTeachers by viewModel.classTeachers.collectAsStateWithLifecycle()

	DisposableEffect(LocalLifecycleOwner.current) {
		Log.d("Timetable", "Creating TimetableViewModel")

		onDispose {
			Log.d("Timetable", "Disposing TimetableViewModel")
		}
	}

	TimetableDrawer(
		drawerState = drawerState,
		masterDataRepository = viewModel.masterDataRepository,
		displayedElement = viewModel.requestedElement,
		onElementPicked = {
			viewModel.showElement(it)
		}
	) {
		AppScaffold(
			topBar = {
				val headerInfo = viewModel.getHeaderInfo(classTeachers)
				CenterAlignedTopAppBar(
					title = {
						Column(horizontalAlignment = Alignment.CenterHorizontally) {
							Text(viewModel.getTitle(LocalContext.current, studentNames))
							if (headerInfo != null && headerInfo.links.isNotEmpty()) {
								TimetableHeaderSubtitle(
									info = headerInfo,
									onLinkClick = viewModel::showElement,
								)
							}
						}
					},
					navigationIcon = {
						IconButton(onClick = {
							scope.launch {
								drawerState.open()
							}
						}) {
							Icon(
								imageVector = Icons.Outlined.Menu,
								contentDescription = stringResource(id = R.string.main_drawer_open)
							)
						}
					},
					actions = {
						if (viewModel.isDebug)
							DebugDesclaimerAction()

						IconButton(onClick = { viewModel.toggleImportedCalendars() }) {
							Icon(
								imageVector = Icons.Outlined.DateRange,
								contentDescription = stringResource(
									if (showImportedCalendars) R.string.timetable_imported_calendars_hide
									else R.string.timetable_imported_calendars_show
								),
								tint = if (showImportedCalendars) LocalContentColor.current
								else LocalContentColor.current.copy(alpha = 0.38f)
							)
						}

						IconButton(onClick = { viewModel.toggleDeviceCalendars() }) {
							Icon(
								painter = painterResource(R.drawable.all_calendar),
								contentDescription = stringResource(
									if (showDeviceCalendars) R.string.timetable_device_calendars_hide
									else R.string.timetable_device_calendars_show
								),
								tint = if (showDeviceCalendars) LocalContentColor.current
								else LocalContentColor.current.copy(alpha = 0.38f)
							)
						}

						ProfileSelectorAction(
							users = users,
							currentSelection = user,
							showProfileActions = true,
							onSelectionChange = {
								viewModel.switchUser(it)
							},
							onActionEdit = {
								viewModel.editUsers()
							}
						)
					}
				)
			}
		) { innerPadding ->
			AnimatedVisibility(ready,
				enter = fadeIn(tween()),
				exit = fadeOut(tween())
			) {
				Box(
					modifier = Modifier
						.padding(innerPadding)
						.fillMaxSize()
				) {
					val insets = insetsPaddingValues()
					val navBarHeight = remember { insets.calculateBottomPadding() + 48.dp }

					Column(
						modifier = Modifier
							.align(Alignment.TopCenter)
							.fillMaxSize()
					) {
						AnimatedVisibility(visible = viewModel.sessionError) {
							MessageBubble(
								modifier = Modifier
									.fillMaxWidth()
									.padding(horizontal = 8.dp, vertical = 4.dp),
								icon = {
									Icon(
										painter = painterResource(id = R.drawable.all_error),
										contentDescription = stringResource(id = R.string.all_error)
									)
								},
								messageText = R.string.timetable_error_session_expired
							)
							Row(
								modifier = Modifier
									.fillMaxWidth()
									.padding(horizontal = 8.dp),
								horizontalArrangement = Arrangement.End
							) {
								TextButton(onClick = { viewModel.dismissSessionError() }) {
									Text(stringResource(id = R.string.all_cancel))
								}
								TextButton(onClick = { viewModel.reloginFromSessionError() }) {
									Text(stringResource(id = R.string.timetable_error_relogin))
								}
							}
						}
						AnimatedVisibility(visible = viewModel.loadError && !viewModel.sessionError) {
							Column {
								MessageBubble(
									modifier = Modifier
										.fillMaxWidth()
										.padding(horizontal = 8.dp, vertical = 4.dp),
									icon = {
										Icon(
											painter = painterResource(id = R.drawable.all_error),
											contentDescription = stringResource(id = R.string.all_error)
										)
									},
									messageText = R.string.timetable_error_load_failed
								)
								Row(
									modifier = Modifier
										.fillMaxWidth()
										.padding(horizontal = 8.dp),
									horizontalArrangement = Arrangement.End
								) {
									TextButton(onClick = { viewModel.dismissLoadError() }) {
										Text(stringResource(id = R.string.all_cancel))
									}
									TextButton(onClick = { viewModel.retryLoad() }) {
										Text(stringResource(id = R.string.timetable_error_retry))
									}
								}
							}
						}
						val updateStatus = viewModel.appUpdateStatus
						AnimatedVisibility(visible = updateStatus is AppUpdateStatus.UpdateAvailable) {
							val status = updateStatus as? AppUpdateStatus.UpdateAvailable
							if (status != null) {
								val uriHandler = LocalUriHandler.current
								Column {
									MessageBubble(
										modifier = Modifier
											.fillMaxWidth()
											.padding(horizontal = 8.dp, vertical = 4.dp),
										icon = {
											Icon(
												painter = painterResource(id = R.drawable.settings_info),
												contentDescription = null
											)
										},
										messageText = R.string.update_available_banner,
										messageArgs = arrayOf(status.latestVersion, com.deelabs.untisplus.BuildConfig.VERSION_NAME)
									)
									Row(
										modifier = Modifier
											.fillMaxWidth()
											.padding(horizontal = 8.dp),
										horizontalArrangement = Arrangement.End
									) {
										TextButton(onClick = { viewModel.dismissAppUpdate() }) {
											Text(stringResource(id = R.string.all_cancel))
										}
										TextButton(onClick = { uriHandler.openUri(FDROID_PACKAGE_URL) }) {
											Text(stringResource(id = R.string.update_check_open_fdroid))
										}
										TextButton(onClick = { uriHandler.openUri(status.downloadUrl ?: status.releaseUrl) }) {
											Text(stringResource(id = R.string.update_check_open))
										}
									}
								}
							}
						}
					}

					var currentTime by remember { mutableStateOf(LocalDateTime.now(viewModel.clock)) }

					LaunchedEffect(Unit) {
						while (true) {
							// Refresh the weekview (and last refresh text) periodically
							// This could probably be increased to 1 minute, but 10 seconds seems fine
							currentTime = LocalDateTime.now(viewModel.clock)
							delay(10_000)
						}
					}

					WeekViewStyle(weekViewEventStyle) {
						// Mark only lessons that actually overlap a recorded absence
						val displayedEvents = remember(events, absences) {
							if (absences.isEmpty()) events
							else events.mapValues { (_, list) ->
								list.map { event -> event.markAbsence(absences, absenceReasonNames) }
							}
						}

						// Auto-expand the displayed week based on lessons that actually exist
						val lessonMaxDay = displayedEvents.values.flatten()
							.maxOfOrNull { it.start.dayOfWeek.value } ?: 0
						val displayDays = maxOf(numDays, lessonMaxDay)

						WeekViewCompose(
							events = displayedEvents,
							holidays = holidays,
							absenceReasons = absenceReasons,
							numDays = displayDays,
							loading = if (viewModel.loading) true else null,
							weekLogicService = viewModel.weekLogicService,
							onPageChange = { pageOffset ->
								viewModel.onPageChange(pageOffset)
							},
							onReload = { pageOffset ->
								viewModel.onPageReload(pageOffset)
							},
							onItemClick = { itemsWithIndex ->
								viewModel.onItemClick(itemsWithIndex)
							},
							onZoom = { zoomLevel ->
								viewModel.onZoom(zoomLevel)
							},
							currentTime = currentTime,
							startTime = hourList.firstOrNull()?.startTime ?: LocalTime.MIDNIGHT,
							endTime = hourList.lastOrNull()?.endTime ?: LocalTime.MIDNIGHT,
							endTimeOffset = navBarHeight,
							initialScale = weekViewScale,
							enableZoomGesture = weekViewZoomEnabled,
							hourHeight = /*state.weekViewPreferences.hourHeight ?:*/ 72.dp,
							hourList = hourList,
							//dividerWidth = viewModel.weekViewPreferences.dividerWidth,
							colorScheme = weekViewColorScheme,
							modifier = Modifier
								.fillMaxSize()
								.disabled(disabled = needsPersonalTimetable)
						) { startPadding ->
							// Custom personal timetable hint
							if (needsPersonalTimetable) {
								Column(
									verticalArrangement = Arrangement.Center,
									horizontalAlignment = Alignment.CenterHorizontally,
									modifier = Modifier
										.fillMaxSize()
								) {
									Text(
										text = stringResource(id = R.string.main_anonymous_login_info_text),
										textAlign = TextAlign.Center,
										modifier = Modifier
											.padding(horizontal = 32.dp)
									)

									Button(
										onClick = viewModel.onAnonymousSettingsClick,
										modifier = Modifier
											.padding(top = 16.dp)
									) {
										Text(text = stringResource(id = R.string.main_go_to_settings))
									}
								}
							} else {
								// Last refresh text
								Text(
									text = stringResource(
										id = R.string.main_last_refreshed,
										formatTimeDiffMillis(lastRefresh?.let {
											currentTime.atZone(ZoneId.systemDefault()).toInstant()
												.toEpochMilli() - it.toEpochMilli()
										})
									),
									modifier = Modifier
										.align(Alignment.BottomStart)
										.padding(start = startPadding + 8.dp, bottom = 8.dp)
										.bottomInsets()
								)
							}
						}
					}
				}
			}
		}
	}

	// TODO: Implement a nicer animation (see https://m3.material.io/components/dialogs/guidelines#007536b9-76b1-474a-a152-2f340caaff6f)
	val details = viewModel.timetableItemDetailsDialog
	var cachedDetails by remember { mutableStateOf(details) }
	if (details != null) cachedDetails = details
	AnimatedVisibility(
		visible = details != null,
		enter = fullscreenDialogAnimationEnter(),
		exit = fullscreenDialogAnimationExit()
	) {
		val currentDetails = details ?: cachedDetails ?: return@AnimatedVisibility
		val selectedItems = currentDetails.first
		val periodItems = selectedItems.mapNotNull { it.data as? PeriodItem }
		if (periodItems.isNotEmpty()) {
			TimetableItemDetailsDialog(
				timetableRepository = viewModel.timetableRepository,
				periodItems = periodItems,
				initialPage = currentDetails.second,
				masterDataRepository = viewModel.masterDataRepository,
				onDismiss = {
					viewModel.timetableItemDetailsDialog = null
					it?.let { viewModel.showElement(it) }
				}
			)
		} else {
			val event = selectedItems.getOrNull(currentDetails.second) ?: selectedItems.firstOrNull() ?: return@AnimatedVisibility
			val data = event.data
			val title: String = when (data) {
				is ImportedCalendarEventItem -> data.summary
				is DeviceCalendarEventItem -> data.summary
				else -> event.title.toString()
			}
			val description = when (data) {
				is ImportedCalendarEventItem -> data.description
				is DeviceCalendarEventItem -> data.description
				else -> null
			}
			val location = when (data) {
				is ImportedCalendarEventItem -> data.location
				is DeviceCalendarEventItem -> data.location
				else -> null
			}
			val timeText = run {
				val fmt = DateTimeFormatter.ofPattern("EEE dd MMM, HH:mm")
				if (event.allDay) "${event.start.toLocalDate()}" else "${event.start.format(fmt)} - ${event.end.format(fmt)}"
			}
			AlertDialog(
				onDismissRequest = { viewModel.timetableItemDetailsDialog = null },
				title = { Text(title) },
				text = {
					Column {
						if (timeText.isNotBlank()) Text(timeText)
						if (!location.isNullOrBlank()) Text(location)
						if (!description.isNullOrBlank()) {
							Text("\n$description")
						}
					}
				},
				confirmButton = {
					TextButton(onClick = { viewModel.timetableItemDetailsDialog = null }) {
						Text(stringResource(android.R.string.ok))
					}
				}
			)
		}
	}

	AnimatedVisibility(
		visible = viewModel.profileManagementDialog,
		enter = fullscreenDialogAnimationEnter(),
		exit = fullscreenDialogAnimationExit()
	) {
		ProfileManagementDialog(
			userRepository = viewModel.userRepository,
			onEdit = {
				viewModel.editUser(it)
			},
			onDismiss = {
				viewModel.profileManagementDialog = false
			}
		)
	}
}

/** Marks a lesson as missed when it overlaps one of the given absence intervals. */
private fun Event<TimetableItem>.markAbsence(
	absences: List<StudentAbsence>,
	absenceReasonNames: Map<Long, String> = emptyMap(),
): Event<TimetableItem> {
	if (absenceReason != null) return this
	val reason = absences.firstOrNull { absence ->
		absence.startDateTime.toJavaLocalDateTime() < end &&
			absence.endDateTime.toJavaLocalDateTime() > start
	}?.let { absence ->
		absence.absenceReason.trim().ifBlank { absenceReasonNames[absence.absenceReasonId] }
	}?.trim()
	return if (reason.isNullOrEmpty()) this else copy(absenceReason = reason)
}

@Composable
private fun TimetableHeaderSubtitle(
	info: TimetableHeaderInfo,
	onLinkClick: (PeriodElement) -> Unit,
) {
	Row(
		horizontalArrangement = Arrangement.Center,
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier.fillMaxWidth()
	) {
		info.prefixRes?.let {
			Text(
				stringResource(it) + " ",
				style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
				color = LocalContentColor.current.copy(alpha = 0.7f),
				maxLines = 1,
			)
		}
		info.links.forEachIndexed { index, link ->
			if (index > 0) {
				Text(
					" · ",
					style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
					color = LocalContentColor.current.copy(alpha = 0.7f),
				)
			}
			Text(
				text = link.label,
				style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
				color = LocalContentColor.current.copy(alpha = 0.85f),
				maxLines = 1,
				modifier = Modifier.clickable { onLinkClick(link.element) }
			)
		}
	}
}

@Composable
private fun formatTimeDiffMillis(diff: Long?): String {
	val MINUTE_MILLIS: Int = 60 * 1000
	val HOUR_MILLIS: Int = 60 * MINUTE_MILLIS
	val DAY_MILLIS: Int = 24 * HOUR_MILLIS

	if (diff == null) return stringResource(R.string.main_last_refreshed_never)

	return when {
		diff < MINUTE_MILLIS -> stringResource(R.string.main_time_diff_just_now)
		diff < HOUR_MILLIS -> pluralStringResource(
			R.plurals.main_time_diff_minutes, ((diff / MINUTE_MILLIS).toInt()), diff / MINUTE_MILLIS
		)

		diff < DAY_MILLIS -> pluralStringResource(
			R.plurals.main_time_diff_hours, ((diff / HOUR_MILLIS).toInt()), diff / HOUR_MILLIS
		)

		else -> pluralStringResource(
			R.plurals.main_time_diff_days, ((diff / DAY_MILLIS).toInt()), diff / DAY_MILLIS
		)
	}
}
