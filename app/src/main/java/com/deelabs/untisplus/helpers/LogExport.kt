package com.deelabs.untisplus.helpers

import android.content.Context
import android.content.Intent
import android.os.Process
import androidx.core.content.FileProvider
import java.io.File

object LogExport {
	private val SECRET_PATTERNS = listOf(
		Regex("""("(?:key|secret|password|token)"\s*:\s*")[^"]*(")"""),
		Regex("""(\b(?:key|password|token|JSESSIONID)=)[^\s&;""]+"""),
		Regex("""(Bearer\s+)[A-Za-z0-9._\-+/=]+"""),
	)

	fun createShareIntent(context: Context): Intent {
		val logsDir = File(context.cacheDir, "logs").apply { mkdirs() }
		val logFile = File(logsDir, "untisplus-log.txt")
		logFile.bufferedWriter().use { out ->
			out.appendLine("UntisPlus log export")
			out.appendLine("package=${context.packageName}")
			out.appendLine("version=${com.deelabs.untisplus.BuildConfig.VERSION_NAME} (${com.deelabs.untisplus.BuildConfig.VERSION_CODE})")
			out.appendLine()
			runCatching {
				// Only capture this app's process, never device-wide logcat.
				val pid = Process.myPid()
				val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "--pid=$pid", "-t", "4000"))
				val text = process.inputStream.bufferedReader().use { it.readText() }
				process.errorStream.close()
				val exit = process.waitFor()
				val scrubbed = if (exit == 0 && text.isNotBlank()) text else {
					Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "4000")).inputStream.bufferedReader().use { it.readText() }
						.lines().filter { it.contains(context.packageName) }.joinToString("\n")
				}
				out.appendLine(scrubbed.redactSecrets())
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

	private fun String.redactSecrets(): String =
		SECRET_PATTERNS.fold(this) { text, pattern ->
			text.replace(pattern) { match ->
				val group = match.groupValues.getOrNull(1).orEmpty()
				group + "[REDACTED]" + match.groupValues.getOrNull(2).orEmpty()
			}
		}
}
