package com.deelabs.untisplus.helpers

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

object LogExport {
	fun createShareIntent(context: Context): Intent {
		val logsDir = File(context.cacheDir, "logs").apply { mkdirs() }
		val logFile = File(logsDir, "untisplus-log.txt")
		logFile.bufferedWriter().use { out ->
			out.appendLine("UntisPlus log export")
			out.appendLine("package=${context.packageName}")
			out.appendLine("version=${com.deelabs.untisplus.BuildConfig.VERSION_NAME} (${com.deelabs.untisplus.BuildConfig.VERSION_CODE})")
			out.appendLine()
			runCatching {
				val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "4000"))
				process.inputStream.bufferedReader().use { it.copyTo(out) }
				process.errorStream.close()
				process.waitFor()
			}.onFailure {
				out.appendLine("Failed to read logcat: ${it.message}")
			}
		}

		val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", logFile)
		return Intent(Intent.ACTION_SEND).apply {
			type = "text/plain"
			putExtra(Intent.EXTRA_STREAM, uri)
			putExtra(Intent.EXTRA_SUBJECT, "UntisPlus logs")
			addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
		}
	}
}
