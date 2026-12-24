package com.deelabs.untisplus.activities

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.data.database.entities.ImportedCalendarEntity
import com.deelabs.untisplus.data.repository.ImportedCalendarRepository
import com.deelabs.untisplus.data.repository.UserRepository
import com.deelabs.untisplus.data.repository.UserSettingsRepository
import com.deelabs.untisplus.notifications.InfoCenterNotifications
import com.deelabs.untisplus.services.TimetableChangeService
import com.deelabs.untisplus.ui.navigation.AppNavigator
import com.deelabs.untisplus.ui.navigation.AppRoutes
import com.deelabs.untisplus.ui.pages.main.MainAppContent
import com.deelabs.untisplus.ui.pages.main.MainViewModel
import com.deelabs.untisplus.workers.TimetableChangeWorker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.koin.androidx.compose.koinViewModel
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class MainActivity : ComponentActivity(), KoinComponent {
	companion object {
		const val MESSENGER_PACKAGE_NAME = "com.untis.chat"

		const val EXTRA_STRING_PERIOD_ELEMENT = "com.deelabs.untisplus.activities.main.element"
		const val EXTRA_LONG_USER_ID = "com.deelabs.untisplus.activities.main.userId"
		const val EXTRA_BOOLEAN_WIDGET_MESSAGES = "com.deelabs.untisplus.activities.main.widgetMessages"
		const val EXTRA_BOOLEAN_WIDGET_HOLIDAYS = "com.deelabs.untisplus.activities.main.widgetHolidays"
		const val EXTRA_STRING_ELEMENT_TYPE = "com.deelabs.untisplus.activities.main.elementType"
		const val EXTRA_LONG_ELEMENT_ID = "com.deelabs.untisplus.activities.main.elementId"
	}

	private val appNavigator: AppNavigator by inject()

	private val userRepository: UserRepository by inject()

	private val importedCalendarRepository: ImportedCalendarRepository by inject()

	private val userSettingsRepository: UserSettingsRepository by inject()

	override fun onCreate(savedInstanceState: Bundle?) {
		enableEdgeToEdge()
		super.onCreate(savedInstanceState)

		// Re-arm live timetable change detection when the app is opened, since a
		// foreground service can't be (re)started from the background on Android 12+.
		lifecycleScope.launch {
			val user = userRepository.currentUser
			val settings = userSettingsRepository.getSettings().first()
			if (user?.usesUntisPlusProxy == true && settings.notificationsEnable && settings.timetableChangeNotifications) {
				TimetableChangeWorker.schedule(this@MainActivity)
				TimetableChangeService.start(this@MainActivity)
			}
		}

		// Handle deep link (login data) BEFORE you setContent
		handleIntent(intent)

		setContent {
			// ViewModel (or other injector) that exposes current userState + settings
			val viewModel: MainViewModel = koinViewModel()
			val userState by viewModel.userState.collectAsState()
			val currentIntentData by viewModel.pendingIntentData.collectAsState()

			// If there was a “loginData” in the Intent, navigate once:
			LaunchedEffect(currentIntentData) {
				currentIntentData?.let { dataString ->
					// send this into your NavController or AppNavigator
					viewModel.consumeIntentData()
					viewModel.appNavigator.navigate(AppRoutes.LoginDataInput(autoLoginData = dataString))
				}
			}

			MainAppContent(
				userState = userState,
				settingsFlow = viewModel.userSettingsFlow,
				navigator = viewModel.appNavigator
			)
		}

		/*val action: String? = intent?.action
		val data: Uri? = intent?.data
		when {
			Intent.ACTION_VIEW == action && data?.host == "setschool" -> {
				appNavigator.navigate(AppRoutes.LoginDataInput(autoLoginData = data.toString()))
			}
		}

		setContent {
			// TODO: Sooo... this doesn't change the theme when the user is switched...
			val userSettingsRepository = userSettingsRepositoryFactory.create(MaterialTheme.colorScheme)

			val darkTheme by userSettingsRepository.getSettings().map {
				when (it.darkTheme) {
					"on" -> ThemeMode.AlwaysDark
					"off" -> ThemeMode.AlwaysLight
					else -> ThemeMode.FollowSystem
				}
			}.collectAsState(ThemeMode.FollowSystem)

			val darkThemeOled by userSettingsRepository.getSettings().map {
				it.darkThemeOled.takeIf { _ -> it.hasDarkThemeOled() }
			}.collectAsState(null)

			val themeColor by userSettingsRepository.getSettings().map {
				if (it.customThemeColor) Color(it.themeColor) else null
			}.collectAsState(null)

			AppTheme(darkTheme, darkThemeOled, themeColor) {
				Surface(
					modifier = Modifier.fillMaxSize()
				) {
					val userState by userRepository.userState.collectAsState()

					when (userState) {
						is UserState.Loading -> Box(
							modifier = Modifier.fillMaxSize(),
							contentAlignment = Alignment.Center
						) {
							CircularProgressIndicator()
						}

						is UserState.NoUsers -> {
							AppNavHost(
								navigator = appNavigator,
								startDestination = AppRoutes.Login
							)
						}

						is UserState.User -> {
							AppNavHost(
								navigator = appNavigator,
								startDestination = AppRoutes.Timetable()
							)

							// Re-create the view when the user changes
							LaunchedEffect(Unit) {
								snapshotFlow { userState }
									.drop(1)
									.collect {
										appNavigator.navigate(AppRoutes.Timetable()) {
											popUpTo(0) // Clear backstack
										}
									}
							}
						}
					}
				}
			}
		}*/
	}


	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		handleIntent(intent)
	}

	private fun handleIntent(intent: Intent) {
		when {
			Intent.ACTION_VIEW == intent.action && intent.data?.host == "setschool" -> {
				appNavigator.navigate(AppRoutes.LoginDataInput(autoLoginData = intent.data.toString()))
			}
			isCalendarImport(intent) -> handleCalendarImport(intent)
			intent.getBooleanExtra(EXTRA_BOOLEAN_WIDGET_MESSAGES, false) -> handleMessagesWidgetShortcut(intent)
			intent.getBooleanExtra(EXTRA_BOOLEAN_WIDGET_HOLIDAYS, false) -> handleHolidaysWidgetShortcut(intent)
			isTimetableShortcut(intent) -> handleTimetableShortcut(intent)
		}
	}

	private fun handleMessagesWidgetShortcut(intent: Intent) {
		val userId = intent.getLongExtra(EXTRA_LONG_USER_ID, -1L)
		lifecycleScope.launch {
			if (userId != -1L) userRepository.switchUser(userId)
			appNavigator.navigate(AppRoutes.InfoCenter)
		}
	}

	private fun handleHolidaysWidgetShortcut(intent: Intent) {
		val userId = intent.getLongExtra(EXTRA_LONG_USER_ID, -1L)
		lifecycleScope.launch {
			if (userId != -1L) userRepository.switchUser(userId)
			appNavigator.navigate(AppRoutes.Holidays)
		}
	}

	private fun isTimetableShortcut(intent: Intent): Boolean =
		intent.hasExtra(EXTRA_LONG_USER_ID)
			|| intent.hasExtra(EXTRA_STRING_ELEMENT_TYPE)
			|| intent.hasExtra(EXTRA_STRING_PERIOD_ELEMENT)

	private fun handleTimetableShortcut(intent: Intent) {
		val element = runCatching {
			val serialized = intent.getStringExtra(EXTRA_STRING_PERIOD_ELEMENT)
			if (!serialized.isNullOrBlank()) {
				Json.decodeFromString(PeriodElement.serializer(), serialized)
			} else {
				val typeName = intent.getStringExtra(EXTRA_STRING_ELEMENT_TYPE)
					?: return@runCatching null
				val elementId = intent.getLongExtra(EXTRA_LONG_ELEMENT_ID, -1L)
				if (elementId < 0) return@runCatching null
				PeriodElement(ElementType.valueOf(typeName), elementId)
			}
		}.getOrNull()

		val userId = intent.getLongExtra(EXTRA_LONG_USER_ID, -1L)
		lifecycleScope.launch {
			if (userId != -1L) {
				InfoCenterNotifications.cancel(this@MainActivity)
				userRepository.switchUser(userId)
			}
			appNavigator.navigate(AppRoutes.Timetable(element))
		}
	}

	private fun isCalendarImport(intent: Intent): Boolean {
		if (intent.action != Intent.ACTION_VIEW && intent.action != Intent.ACTION_SEND) return false
		if (intent.type == "text/calendar") return true
		val raw = calendarUri(intent)?.toString() ?: return false
		return raw.startsWith("webcal", ignoreCase = true) || raw.endsWith(".ics", ignoreCase = true)
	}

	@Suppress("DEPRECATION")
	private fun calendarUri(intent: Intent): Uri? =
		intent.data ?: intent.clipData?.getItemAt(0)?.uri ?: intent.getParcelableExtra(Intent.EXTRA_STREAM)

	private fun handleCalendarImport(intent: Intent) {
		val uri = calendarUri(intent) ?: return
		val raw = uri.toString()
		val name = intent.getStringExtra(Intent.EXTRA_SUBJECT)
			?: raw.substringAfterLast('/').substringBefore('?').ifBlank { raw }
		lifecycleScope.launch {
			if (raw.startsWith("http", ignoreCase = true) || raw.startsWith("webcal", ignoreCase = true)) {
				importedCalendarRepository.addUrl(name, raw, ImportedCalendarEntity.DEFAULT_COLOR)
			} else {
				importedCalendarRepository.importFile(name, uri, ImportedCalendarEntity.DEFAULT_COLOR)
			}
		}
	}
}
