package com.deelabs.untisplus.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.background
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.Text
import com.deelabs.untisplus.R
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Daily timetable overview with highlighted free slots, cancellations and holiday countdown. */
class DailyOverviewWidget : GlanceAppWidget() {
	override suspend fun provideGlance(context: Context, id: GlanceId) {
		val configuration = WidgetConfigurationStore.read(context, id)
		val overview = if (configuration == null) {
			WidgetDayOverview(message = context.getString(R.string.widget_timetable_configure))
		} else {
			runCatching { WidgetOverviewLoader().load(context, configuration) }
				.getOrDefault(WidgetDayOverview(message = context.getString(R.string.widget_timetable_load_error)))
		}

		provideContent { WidgetContent(overview) }
	}
}

class DailyOverviewWidgetReceiver : GlanceAppWidgetReceiver() {
	override val glanceAppWidget: GlanceAppWidget = DailyOverviewWidget()
}

private val TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_FORMATTER = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)

@Composable
private fun WidgetContent(overview: WidgetDayOverview) {
	val context = LocalContext.current
	val state = buildWidgetDailyOverviewState(overview)

	WidgetShell(modifier = GlanceModifier.clickable(actionRunCallback<WidgetOpenActionCallback>())) {
		WidgetHeader(
			title = overview.title.ifBlank { context.getString(R.string.widget_overview_daily) },
			trailing = LocalDateTime.now().format(DATE_FORMATTER),
		)

		if (state.message != null) {
			Text(
				text = state.message,
				style = WidgetStyles.detail,
				modifier = GlanceModifier.fillMaxWidth().padding(top = 10.dp),
			)
			state.holiday?.let { WidgetHolidayFooter(it) }
		} else {
			DailyContent(state, context)
		}
	}
}

@Composable
private fun DailyContent(state: WidgetDailyOverviewState, context: Context) {
	Column {
		val summaryParts = mutableListOf<String>()
		if (state.lessonCount > 0) {
			summaryParts.add(context.getString(R.string.widget_overview_lessons_count, state.lessonCount))
		}
		if (state.freeSlotCount > 0) {
			summaryParts.add(context.getString(R.string.widget_overview_free_count, state.freeSlotCount))
		}
		if (state.cancellationCount > 0) {
			summaryParts.add(context.getString(R.string.widget_overview_cancelled_count, state.cancellationCount))
		}
		if (summaryParts.isNotEmpty()) {
			Text(
				text = summaryParts.joinToString(" · "),
				style = WidgetStyles.detail,
				modifier = GlanceModifier.fillMaxWidth().padding(top = 6.dp),
			)
		}

		if (state.isFreeToday) {
			Text(
				text = context.getString(R.string.widget_overview_free_today),
				style = WidgetStyles.freeSlot,
				modifier = GlanceModifier.fillMaxWidth().padding(top = 10.dp),
			)
		}

		state.entries.forEach { entry ->
			when (entry.kind) {
				WidgetDailyEntryKind.LESSON -> LessonRow(entry)
				WidgetDailyEntryKind.CANCELLED -> CancelledRow(entry, context.getString(R.string.widget_overview_cancelled))
				WidgetDailyEntryKind.FREE_SLOT -> FreeSlotRow(entry, context)
			}
		}

		if (state.hiddenCount > 0) {
			Text(
				text = context.getString(R.string.widget_overview_more, state.hiddenCount),
				style = WidgetStyles.detail,
				modifier = GlanceModifier.fillMaxWidth().padding(top = 6.dp),
			)
		}

		state.holiday?.let { WidgetHolidayFooter(it) }
	}
}

@Composable
private fun LessonRow(entry: WidgetDailyEntry) {
	Row(
		modifier = GlanceModifier
			.fillMaxWidth()
			.padding(vertical = 4.dp),
	) {
		Text(text = entry.start.format(TIME_FORMATTER), style = WidgetStyles.detail)
		Column(modifier = GlanceModifier.fillMaxWidth().padding(start = 10.dp)) {
			Text(text = entry.subject, style = WidgetStyles.body)
			if (entry.detail.isNotBlank()) {
				Text(text = entry.detail, style = WidgetStyles.detail)
			}
		}
	}
}

@Composable
private fun CancelledRow(entry: WidgetDailyEntry, cancelledLabel: String) {
	Row(
		modifier = GlanceModifier
			.fillMaxWidth()
			.background(WidgetColors.cancelled)
			.padding(horizontal = 4.dp, vertical = 4.dp),
	) {
		Text(text = entry.start.format(TIME_FORMATTER), style = WidgetStyles.cancelled)
		Column(modifier = GlanceModifier.fillMaxWidth().padding(start = 10.dp)) {
			Text(text = entry.subject, style = WidgetStyles.cancelledSubject)
			Text(text = cancelledLabel, style = WidgetStyles.cancelled)
			if (entry.detail.isNotBlank()) {
				Text(text = entry.detail, style = WidgetStyles.detail)
			}
		}
	}
}

@Composable
private fun FreeSlotRow(entry: WidgetDailyEntry, context: Context) {
	Row(
		modifier = GlanceModifier
			.fillMaxWidth()
			.background(WidgetColors.freeSlot)
			.padding(horizontal = 4.dp, vertical = 4.dp),
	) {
		Text(text = formatWidgetTimeRange(entry.start, entry.end), style = WidgetStyles.freeSlot)
		Text(
			text = context.getString(R.string.widget_overview_free_slot, entry.minutes),
			style = WidgetStyles.freeSlot,
			modifier = GlanceModifier.fillMaxWidth().padding(start = 10.dp),
		)
	}
}
