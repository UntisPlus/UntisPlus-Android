package com.deelabs.untisplus.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.deelabs.untisplus.R
import java.time.LocalDateTime

/** Compact current/next-lesson widget with countdown, free-now state and preview. */
class NextLessonWidget : GlanceAppWidget() {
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

class NextLessonWidgetReceiver : GlanceAppWidgetReceiver() {
	override val glanceAppWidget: GlanceAppWidget = NextLessonWidget()
}

@Composable
private fun WidgetContent(overview: WidgetDayOverview) {
	val context = LocalContext.current
	val state = buildWidgetNextLessonState(LocalDateTime.now(), overview)

	val badge = when (state.phase) {
		WidgetNextLessonPhase.CURRENT -> R.string.widget_overview_now
		WidgetNextLessonPhase.FREE_NOW -> R.string.widget_overview_free_now
		WidgetNextLessonPhase.NEXT -> R.string.widget_overview_next
		WidgetNextLessonPhase.TOMORROW -> R.string.widget_overview_tomorrow
		WidgetNextLessonPhase.EMPTY -> R.string.widget_next_lesson_short
	}
	WidgetShell(modifier = GlanceModifier.clickable(actionRunCallback<WidgetOpenActionCallback>())) {
		WidgetHeader(
			title = overview.title.ifBlank { context.getString(R.string.widget_next_lesson) },
			trailing = context.getString(badge),
		)

		if (state.message != null) {
			Text(
				text = state.message,
				style = WidgetStyles.detail,
				modifier = GlanceModifier.fillMaxWidth().padding(top = 10.dp),
			)
		} else {
			LessonContent(state, overview)
		}
	}
}

@Composable
private fun LessonContent(state: WidgetNextLessonState, overview: WidgetDayOverview) {
	val context = LocalContext.current

	Column {
		when (state.phase) {
			WidgetNextLessonPhase.CURRENT -> {
				StatusLine(
					text = context.getString(R.string.widget_overview_now),
					style = WidgetStyles.freeSlot,
				)
				state.lesson?.let { LessonBlock(it, countdown(context, state)) }
			}

			WidgetNextLessonPhase.FREE_NOW -> {
				StatusLine(
					text = listOfNotNull(
						context.getString(R.string.widget_overview_free_now),
						state.freeMinutes?.let { context.getString(R.string.widget_overview_free_for, it) },
					).joinToString(" · "),
					style = WidgetStyles.freeSlot,
				)
				state.lesson?.let { LessonBlock(it, countdown(context, state)) }
			}

			WidgetNextLessonPhase.NEXT, WidgetNextLessonPhase.TOMORROW -> {
				StatusLine(
					text = if (state.phase == WidgetNextLessonPhase.TOMORROW) {
						context.getString(R.string.widget_overview_tomorrow)
					} else {
						context.getString(R.string.widget_overview_next)
					},
					style = WidgetStyles.badge,
				)
				state.lesson?.let { LessonBlock(it, countdown(context, state)) }
			}

			WidgetNextLessonPhase.EMPTY -> {
				Text(
					text = context.getString(R.string.widget_overview_no_upcoming),
					style = WidgetStyles.body,
					modifier = GlanceModifier.fillMaxWidth().padding(top = 10.dp),
				)
			}
		}

		state.preview?.let { preview ->
			val prefix = if (state.previewIsTomorrow) {
				context.getString(R.string.widget_overview_tomorrow)
			} else {
				context.getString(R.string.widget_overview_next)
			}
			val summary = listOfNotNull(
				formatWidgetTimeRange(preview.start, preview.end),
				preview.subject,
				preview.detail.ifBlank { null },
			).joinToString(" · ")
			Text(
				text = context.getString(R.string.widget_overview_next_preview, prefix, summary),
				style = WidgetStyles.detail,
				modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp),
			)
		}

		overview.holiday?.let { WidgetHolidayFooter(it) }
	}
}

@Composable
private fun StatusLine(text: String, style: TextStyle) {
	Text(
		text = text,
		style = style,
		modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp),
	)
}

@Composable
private fun LessonBlock(lesson: WidgetOverviewLesson, countdown: String) {
	Column(modifier = GlanceModifier.fillMaxWidth().padding(top = 2.dp)) {
		Text(text = lesson.subject, style = WidgetStyles.title)
		val timeLine = listOfNotNull(
			formatWidgetTimeRange(lesson.start, lesson.end),
			countdown.ifBlank { null },
		).joinToString(" · ")
		Text(text = timeLine, style = WidgetStyles.detail)
		if (lesson.detail.isNotBlank()) {
			Text(text = lesson.detail, style = WidgetStyles.detail)
		}
	}
}

@Composable
private fun countdown(context: Context, state: WidgetNextLessonState): String = when {
	state.startsAt != null -> context.getString(R.string.widget_overview_at, state.startsAt)
	state.countdownMinutes != null && state.phase == WidgetNextLessonPhase.CURRENT ->
		context.getString(R.string.widget_overview_ends_in, state.countdownMinutes)
	state.countdownMinutes != null ->
		context.getString(R.string.widget_overview_in_minutes, state.countdownMinutes)
	else -> ""
}
