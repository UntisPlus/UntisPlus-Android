package com.deelabs.untisplus.receivers

import android.Manifest
import android.app.PendingIntent
import android.app.PendingIntent.FLAG_IMMUTABLE
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.deelabs.untisplus.R
import com.deelabs.untisplus.activities.MainActivity
import com.deelabs.untisplus.data.repository.UserSettingsRepository
import com.deelabs.untisplus.workers.NotificationSetupWorker.Companion.CHANNEL_ID_WAKEUP
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class WakeUpAlarmReceiver : BroadcastReceiver(), KoinComponent {
	private val userSettingsRepository: UserSettingsRepository by inject()

	companion object {
		private const val LOG_TAG = "WakeUpAlarmReceiver"
		const val EXTRA_LONG_USER_ID = "com.deelabs.untisplus.wakeup.userId"
		const val EXTRA_STRING_FIRST_LESSON_TIME = "com.deelabs.untisplus.wakeup.firstLessonTime"
		const val EXTRA_STRING_NEXT_SUBJECT = "com.deelabs.untisplus.wakeup.nextSubject"
		const val EXTRA_STRING_NEXT_ROOM = "com.deelabs.untisplus.wakeup.nextRoom"
		const val EXTRA_INT_ID = "com.deelabs.untisplus.wakeup.id"
	}

	override fun onReceive(context: Context, intent: Intent) = runBlocking {
		val userId = intent.getLongExtra(EXTRA_LONG_USER_ID, -1)
		val settings = userSettingsRepository.getSettings(userId).first()
		if (!settings.wakeUpAlarmEnable) return@runBlocking

		val lessonTime = intent.getStringExtra(EXTRA_STRING_FIRST_LESSON_TIME) ?: return@runBlocking
		val subject = intent.getStringExtra(EXTRA_STRING_NEXT_SUBJECT).orEmpty()
		val room = intent.getStringExtra(EXTRA_STRING_NEXT_ROOM).orEmpty()
		val id = intent.getIntExtra(EXTRA_INT_ID, 200001)

		val details = listOf(subject, room).filter { it.isNotBlank() }.joinToString(" • ")
		val text = if (details.isBlank())
			context.getString(R.string.notifications_text_wakeup_message, lessonTime)
		else
			context.getString(R.string.notifications_text_wakeup_message_details, lessonTime, details)

		val openIntent = PendingIntent.getActivity(
			context,
			id + 10,
			Intent(context, MainActivity::class.java),
			FLAG_IMMUTABLE
		)

		val builder = NotificationCompat.Builder(context, CHANNEL_ID_WAKEUP)
			.setSmallIcon(R.drawable.notification_clock)
			.setContentTitle(context.getString(R.string.notifications_text_wakeup_title))
			.setContentText(text)
			.setStyle(NotificationCompat.BigTextStyle().bigText(text))
			.setCategory(NotificationCompat.CATEGORY_ALARM)
			.setPriority(NotificationCompat.PRIORITY_MAX)
			.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
			.setContentIntent(openIntent)
			.setAutoCancel(true)
			.setOngoing(false)

		if (settings.wakeUpAlarmSound) {
			val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
				?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
			builder.setSound(alarmSound)
		} else {
			builder.setSilent(true)
		}
		if (settings.wakeUpAlarmVibrate) {
			builder.setVibrate(longArrayOf(0, 500, 250, 500, 250, 500))
		}

		with(NotificationManagerCompat.from(context)) {
			if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
				Log.w(LOG_TAG, "No notification permission")
				return@runBlocking
			}
			notify(id, builder.build())
		}
		Log.d(LOG_TAG, "Wake-up alarm delivered for $lessonTime")
	}
}
