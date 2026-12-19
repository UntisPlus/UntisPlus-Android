package com.deelabs.untisplus.ui.pages.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deelabs.untisplus.data.repository.DeviceCalendarInfo
import com.deelabs.untisplus.data.repository.DeviceCalendarRepository
import com.deelabs.untisplus.data.repository.UserSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DeviceCalendarsViewModel constructor(
	private val deviceCalendarRepository: DeviceCalendarRepository,
	private val userSettingsRepository: UserSettingsRepository,
) : ViewModel() {
	private val _calendars = MutableStateFlow<List<DeviceCalendarInfo>>(emptyList())
	val calendars: StateFlow<List<DeviceCalendarInfo>> = _calendars

	private val _hasPermission = MutableStateFlow(deviceCalendarRepository.hasPermission())
	val hasPermission: StateFlow<Boolean> = _hasPermission

	val selectedIds: StateFlow<Set<Long>> = userSettingsRepository.getSettings()
		.map { it.timetableDeviceCalendarIdsList.toSet() }
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

	val colorOverrides: StateFlow<Map<Long, Int>> = userSettingsRepository.getSettings()
		.map { settings ->
			val values = settings.timetableDeviceCalendarColorOverridesList
			if (values.size % 2 != 0) emptyMap()
			else values.chunked(2).associate { (id, color) -> id to color.toInt() }
		}
		.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

	init {
		refresh()
	}

	fun refresh() {
		val granted = deviceCalendarRepository.hasPermission()
		_hasPermission.value = granted
		if (!granted) {
			_calendars.value = emptyList()
			return
		}
		viewModelScope.launch {
			_calendars.value = deviceCalendarRepository.listCalendars()
		}
	}

	fun setSelected(calendarId: Long, selected: Boolean) {
		viewModelScope.launch {
			userSettingsRepository.updateSettings {
				val current = timetableDeviceCalendarIdsList.toMutableSet()
				if (selected) current.add(calendarId) else current.remove(calendarId)
				clearTimetableDeviceCalendarIds()
				addAllTimetableDeviceCalendarIds(current.sorted())
			}
		}
	}

	fun setColor(calendarId: Long, color: Int) {
		viewModelScope.launch {
			userSettingsRepository.updateSettings {
				val current = timetableDeviceCalendarColorOverridesList
					.chunked(2)
					.filter { it.size == 2 }
					.associate { it[0] to it[1].toInt() }
					.toMutableMap()
				current[calendarId] = color
				clearTimetableDeviceCalendarColorOverrides()
				current.forEach { (id, value) ->
					addTimetableDeviceCalendarColorOverrides(id)
					addTimetableDeviceCalendarColorOverrides(value.toLong() and 0xFFFFFFFFL)
				}
			}
		}
	}
}
