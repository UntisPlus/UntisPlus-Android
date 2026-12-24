package com.deelabs.untisplus.workers

import android.content.Context
import android.util.Log
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.CoroutineWorker
import com.deelabs.untisplus.widgets.WidgetUpdater

/**
 * Refreshes all configured widgets (timetable, daily messages, next lesson,
 * daily overview and holiday countdown). Each widget loads its own persisted
 * profile, so this worker only asks Glance to re-render.
 */
class WidgetUpdateWorker constructor(
	context: Context,
	params: WorkerParameters,
) : CoroutineWorker(context, params) {
	companion object {
		private const val LOG_TAG = "WidgetUpdate"

		fun enqueue(workManager: WorkManager) {
			workManager.enqueue(
				OneTimeWorkRequestBuilder<WidgetUpdateWorker>()
					.addTag("WidgetUpdateWork")
					.build()
			)
		}
	}

	override suspend fun doWork(): Result = try {
		WidgetUpdater.updateAllWidgets(applicationContext)
		Result.success()
	} catch (e: Exception) {
		Log.w(LOG_TAG, "Widget refresh failed", e)
		Result.retry()
	}
}
