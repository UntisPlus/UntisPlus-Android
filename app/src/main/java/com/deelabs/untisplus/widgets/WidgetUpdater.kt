package com.deelabs.untisplus.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager

/** Maps manifest receivers to their Glance widgets so config/update paths stay widget-agnostic. */
internal object WidgetUpdater {
	private val WIDGET_FACTORIES: Map<String, () -> GlanceAppWidget> = mapOf(
		TimetableWidgetReceiver::class.java.name to ::TimetableWidget,
		MessagesWidgetReceiver::class.java.name to ::MessagesWidget,
		NextLessonWidgetReceiver::class.java.name to ::NextLessonWidget,
		DailyOverviewWidgetReceiver::class.java.name to ::DailyOverviewWidget,
		HolidayCountdownWidgetReceiver::class.java.name to ::HolidayCountdownWidget,
	)

	suspend fun updateConfiguredWidget(context: Context, appWidgetId: Int) {
		val provider = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)?.provider
			?: return
		val factory = WIDGET_FACTORIES[provider.className] ?: return
		val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
		factory().update(context, glanceId)
	}

	suspend fun updateAllWidgets(context: Context) {
		val manager = GlanceAppWidgetManager(context)
		WIDGET_FACTORIES.forEach { (_, factory) ->
			val widget = factory()
			manager.getGlanceIds(widget.javaClass).forEach { glanceId ->
				widget.update(context, glanceId)
			}
		}
	}
}
