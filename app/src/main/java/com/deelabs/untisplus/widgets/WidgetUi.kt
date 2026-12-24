package com.deelabs.untisplus.widgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.deelabs.untisplus.R

internal object WidgetColors {
	val surface = ColorProvider(R.color.widget_surface)
	val onSurface = ColorProvider(R.color.widget_on_surface)
	val onSurfaceMuted = ColorProvider(R.color.widget_on_surface_muted)
	val header = ColorProvider(R.color.widget_header)
	val onHeader = ColorProvider(R.color.widget_on_header)
	val freeSlot = ColorProvider(R.color.widget_free_slot)
	val onFreeSlot = ColorProvider(R.color.widget_on_free_slot)
	val cancelled = ColorProvider(R.color.widget_cancelled)
	val onCancelled = ColorProvider(R.color.widget_on_cancelled)
	val accent = ColorProvider(R.color.widget_accent)
}

internal object WidgetStyles {
	val header = TextStyle(
		color = WidgetColors.onHeader,
		fontSize = 15.sp,
		fontWeight = FontWeight.Bold,
	)
	val hero = TextStyle(
		color = WidgetColors.accent,
		fontSize = 32.sp,
		fontWeight = FontWeight.Bold,
	)
	val title = TextStyle(
		color = WidgetColors.onSurface,
		fontSize = 17.sp,
		fontWeight = FontWeight.Bold,
	)
	val body = TextStyle(
		color = WidgetColors.onSurface,
		fontSize = 14.sp,
		fontWeight = FontWeight.Bold,
	)
	val detail = TextStyle(
		color = WidgetColors.onSurfaceMuted,
		fontSize = 12.sp,
	)
	val badge = TextStyle(
		color = WidgetColors.accent,
		fontSize = 12.sp,
		fontWeight = FontWeight.Bold,
	)
	val freeSlot = TextStyle(
		color = WidgetColors.onFreeSlot,
		fontSize = 12.sp,
		fontWeight = FontWeight.Bold,
	)
	val cancelled = TextStyle(
		color = WidgetColors.onCancelled,
		fontSize = 12.sp,
		fontWeight = FontWeight.Bold,
	)
	val cancelledSubject = TextStyle(
		color = WidgetColors.onCancelled,
		fontSize = 14.sp,
		fontWeight = FontWeight.Bold,
		textDecoration = TextDecoration.LineThrough,
	)
}

/** Shared card padding/background. Click handling is attached by each widget. */
@Composable
internal fun WidgetShell(
	modifier: GlanceModifier = GlanceModifier,
	content: @Composable () -> Unit,
) {
	Column(
		modifier = GlanceModifier
			.fillMaxSize()
			.background(WidgetColors.surface)
			.padding(12.dp)
			.then(modifier)
	) {
		content()
	}
}

@Composable
internal fun WidgetHeader(
	title: String,
	trailing: String? = null,
) {
	Row(
		modifier = GlanceModifier
			.fillMaxWidth()
			.background(WidgetColors.header)
			.padding(horizontal = 8.dp, vertical = 6.dp),
	) {
		Text(
			text = title,
			style = WidgetStyles.header,
			modifier = GlanceModifier.defaultWeight(),
		)
		if (!trailing.isNullOrBlank()) {
			Text(text = trailing, style = WidgetStyles.header)
		}
	}
}

/** Localized holiday footer shared by the daily overview and holiday widgets. */
@Composable
internal fun WidgetHolidayFooter(holiday: WidgetOverviewHoliday) {
	val context = LocalContext.current
	val text = if (holiday.currentName != null) {
		context.getString(
			R.string.widget_overview_holiday_now,
			holiday.currentName,
		)
	} else {
		context.getString(
			R.string.widget_overview_school_days_until,
			holiday.schoolDaysUntil,
			holiday.nextName,
		)
	}
	Text(
		text = text,
		style = WidgetStyles.detail,
		modifier = GlanceModifier
			.fillMaxWidth()
			.padding(top = 8.dp),
	)
}
