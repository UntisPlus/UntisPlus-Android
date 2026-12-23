package com.deelabs.untisplus.activities.main

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.deelabs.untisplus.R
import com.deelabs.untisplus.api.model.untis.enumeration.ElementType
import com.deelabs.untisplus.api.model.untis.timetable.PeriodElement
import com.deelabs.untisplus.data.repository.CustomLink
import com.deelabs.untisplus.ui.navigation.AppRoutes

@Composable
fun DrawerItems(
	disableTypeSelection: Boolean = false,
	displayedElement: PeriodElement? = null,
	showTeacherAbsences: Boolean = false,
	showTeacherAbsencesLocal: Boolean = false,
	showClassTools: Boolean = false,
	showParentsDay: Boolean = false,
	showSubstitutionRequests: Boolean = false,
	showStudentTimetableOptions: Boolean = true,
	customLinks: List<CustomLink> = emptyList(),
	onTimetableClick: (item: NavItemTimetable) -> Unit,
	onNavigationClick: (item: NavItemNavigation) -> Unit,
	onCustomLinkClick: (link: CustomLink) -> Unit = {},
) {
	val navItemsElementTypes = buildList {
		add(
			NavItemTimetable(
				icon = painterResource(id = R.drawable.all_classes),
				label = stringResource(id = R.string.all_classes),
				elementType = ElementType.CLASS
			)
		)
		add(
			NavItemTimetable(
				icon = painterResource(id = R.drawable.all_teachers),
				label = stringResource(id = R.string.all_teachers),
				elementType = ElementType.TEACHER
			)
		)
		if (showStudentTimetableOptions) {
			add(
				NavItemTimetable(
					icon = painterResource(id = R.drawable.all_subject),
					label = stringResource(id = R.string.all_subjects),
					elementType = ElementType.SUBJECT
				)
			)
		}
		add(
			NavItemTimetable(
				icon = painterResource(id = R.drawable.all_rooms),
				label = stringResource(id = R.string.all_rooms),
				elementType = ElementType.ROOM
			)
		)
		if (showStudentTimetableOptions) {
			add(
				NavItemTimetable(
					icon = painterResource(id = R.drawable.all_students),
					label = stringResource(id = R.string.all_students),
					elementType = ElementType.STUDENT
				)
			)
		}
	}

	val navItemsNavigation = buildList {
		add(
			NavItemNavigation(
				icon = painterResource(id = R.drawable.all_infocenter),
				label = stringResource(id = R.string.activity_title_info_center),
				route = AppRoutes.InfoCenter
			)
		)
		add(
			NavItemNavigation(
				icon = painterResource(id = R.drawable.all_calendar),
				label = stringResource(id = R.string.activity_title_holidays),
				route = AppRoutes.Holidays
			)
		)
		add(
			NavItemNavigation(
				icon = painterResource(id = R.drawable.all_lessontopic),
				label = stringResource(id = R.string.activity_title_lesson_content),
				route = AppRoutes.LessonContent
			)
		)
		add(
			NavItemNavigation(
				icon = painterResource(id = R.drawable.all_search_rooms),
				label = stringResource(id = R.string.activity_title_free_rooms),
				route = AppRoutes.RoomFinder
			)
		)
		if (showClassTools) {
			add(
				NavItemNavigation(
					icon = painterResource(id = R.drawable.all_absences),
					label = stringResource(id = R.string.activity_title_student_absences),
					route = AppRoutes.StudentAbsences
				)
			)
			add(
				NavItemNavigation(
					icon = painterResource(id = R.drawable.all_classes),
					label = stringResource(id = R.string.activity_title_class_register),
					route = AppRoutes.ClassRegister
				)
			)
		}
		if (showTeacherAbsences) {
			add(
				NavItemNavigation(
					icon = painterResource(id = R.drawable.all_absences),
					label = stringResource(id = R.string.activity_title_teacher_absences),
					route = AppRoutes.TeacherAbsences
				)
			)
		}
		if (showTeacherAbsencesLocal) {
			add(
				NavItemNavigation(
					icon = painterResource(id = R.drawable.all_absences),
					label = stringResource(id = R.string.activity_title_teacher_absences_local),
					route = AppRoutes.TeacherAbsencesLocal
				)
			)
		}
		if (showParentsDay) {
			add(
				NavItemNavigation(
					icon = painterResource(id = R.drawable.all_infocenter),
					label = stringResource(id = R.string.activity_title_parents_day),
					route = AppRoutes.ParentDay
				)
			)
		}
		if (showSubstitutionRequests) {
			add(
				NavItemNavigation(
					icon = painterResource(id = R.drawable.all_absences),
					label = stringResource(id = R.string.activity_title_substitution_requests),
					route = AppRoutes.SubstitutionRequests
				)
			)
		}
		add(
			NavItemNavigation(
				icon = painterResource(id = R.drawable.all_settings),
				label = stringResource(id = R.string.activity_title_settings),
				route = AppRoutes.Settings
			)
		)
	}

	navItemsElementTypes.forEach { item ->
		NavigationDrawerItem(
			icon = { Icon(item.icon, contentDescription = null) },
			label = { Text(item.label) },
			selected = !disableTypeSelection && item.elementType == displayedElement?.type,
			onClick = { onTimetableClick(item) },
			modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
		)
	}

	DrawerDivider()

	navItemsNavigation.forEachIndexed { index, item ->
		if (item.route == AppRoutes.Settings && index > 0) {
			DrawerDivider()
		}
		NavigationDrawerItem(
			icon = { Icon(item.icon, contentDescription = null) },
			label = { Text(item.label) },
			selected = false,
			onClick = { onNavigationClick(item) },
			modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
		)
	}

	if (customLinks.isNotEmpty()) {
		DrawerDivider()
		DrawerText(stringResource(id = R.string.nav_custom_links))
		customLinks.forEach { link ->
			NavigationDrawerItem(
				icon = { Icon(painterResource(id = R.drawable.all_infocenter), contentDescription = null) },
				label = { Text(link.name) },
				selected = false,
				onClick = { onCustomLinkClick(link) },
				modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
			)
		}
	}
}

@Composable
fun DrawerDivider() {
	HorizontalDivider(
		color = MaterialTheme.colorScheme.outline,
		modifier = Modifier.padding(vertical = 8.dp)
	)
}

@Composable
fun DrawerText(text: String) {
	Text(
		text = text,
		style = MaterialTheme.typography.labelMedium,
		modifier = Modifier.padding(start = 28.dp, top = 16.dp, bottom = 8.dp)
	)
}

open class NavItem(
	open val icon: Painter,
	open val label: String
)

data class NavItemTimetable(
	override val icon: Painter,
	override val label: String,
	val elementType: ElementType
) : NavItem(icon, label)

data class NavItemNavigation(
	override val icon: Painter,
	override val label: String,
	val route: Any
) : NavItem(icon, label)
