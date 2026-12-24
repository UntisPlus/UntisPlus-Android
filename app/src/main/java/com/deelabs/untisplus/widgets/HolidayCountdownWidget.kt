package com.deelabs.untisplus.widgets

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.Text
import com.deelabs.untisplus.R
import com.deelabs.untisplus.activities.MainActivity

/** Counts school days until the next holiday using synced official master data. */
class HolidayCountdownWidget : GlanceAppWidget() {
	override suspend fun provideGlance(context: Context, id: GlanceId) {
		val configuration = WidgetConfigurationStore.read(context, id)
		val state = if (configuration == null) {
			WidgetHolidayState(message = context.getString(R.string.widget_timetable_configure))
		} else {
			runCatching { WidgetOverviewLoader().loadHoliday(context, configuration) }
				.getOrDefault(WidgetHolidayState(message = context.getString(R.string.widget_overview_holidays_unavailable)))
		}

		provideContent { WidgetContent(state) }
	}
}

class HolidayCountdownWidgetReceiver : GlanceAppWidgetReceiver() {
	override val glanceAppWidget: GlanceAppWidget = HolidayCountdownWidget()
}

/** Opens the Holidays screen for the configured profile when the widget is tapped. */
class WidgetOpenHolidaysActionCallback : ActionCallback {
	override suspend fun onAction(
		context: Context,
		glanceId: GlanceId,
		parameters: ActionParameters,
	) {
		val configuration = WidgetConfigurationStore.read(context, glanceId)
		val intent = Intent(context, MainActivity::class.java).apply {
			flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
			putExtra(MainActivity.EXTRA_BOOLEAN_WIDGET_HOLIDAYS, true)
			if (configuration != null) {
				putExtra(MainActivity.EXTRA_LONG_USER_ID, configuration.userId)
			}
		}
		context.startActivity(intent)
	}
}

@Composable
private fun WidgetContent(state: WidgetHolidayState) {
	val context = LocalContext.current
	val holiday = state.holiday

	WidgetShell(modifier = GlanceModifier.clickable(actionRunCallback<WidgetOpenHolidaysActionCallback>())) {
		WidgetHeader(title = context.getString(R.string.widget_overview_holiday_countdown))

		if (state.message != null || holiday == null) {
			Text(
				text = state.message ?: context.getString(R.string.widget_overview_holidays_unavailable),
				style = WidgetStyles.detail,
				modifier = GlanceModifier.fillMaxWidth().padding(top = 10.dp),
			)
		} else {
			HolidayContent(holiday, context)
		}
	}
}

@Composable
private fun HolidayContent(holiday: WidgetOverviewHoliday, context: Context) {
	Column {
		if (holiday.currentName != null) {
			Text(
				text = context.getString(R.string.widget_overview_holiday_now),
				style = WidgetStyles.freeSlot,
				modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp),
			)
			Text(text = holiday.currentName, style = WidgetStyles.title)
			val currentInfo = listOfNotNull(
				context.getString(R.string.widget_overview_days_left, holiday.currentDaysLeft),
				holiday.currentEnd?.let {
					context.getString(R.string.widget_overview_until, formatWidgetDateRange(it, it))
				},
			).joinToString(" · ")
			Text(text = currentInfo, style = WidgetStyles.detail)
		}

		Text(
			text = holiday.schoolDaysUntil.toString(),
			style = WidgetStyles.hero,
			modifier = GlanceModifier.fillMaxWidth().padding(top = 10.dp),
		)
		Text(
			text = context.getString(
				R.string.widget_overview_school_days_until,
				holiday.schoolDaysUntil,
				holiday.nextName,
			),
			style = WidgetStyles.body,
			modifier = GlanceModifier.fillMaxWidth(),
		)
		Text(
			text = context.getString(
				R.string.widget_overview_holiday_length,
				formatWidgetDateRange(holiday.nextStart, holiday.nextEnd),
				holiday.lengthDays,
			),
			style = WidgetStyles.detail,
			modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp),
		)
		Text(
			text = context.getString(R.string.widget_overview_calendar_days, holiday.calendarDaysUntil),
			style = WidgetStyles.detail,
			modifier = GlanceModifier.fillMaxWidth().padding(top = 2.dp),
		)
	}
}
