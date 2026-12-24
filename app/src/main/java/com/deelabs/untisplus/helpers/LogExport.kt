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

	/** Redacted logs from this app's process only, suitable for an issue report. */
	fun collectRedactedLogs(context: Context, maxLines: Int = 4000): String {
		val header = buildString {
			appendLine("UntisPlus log export")
			appendLine("package=${context.packageName}")
			appendLine("version=${com.deelabs.untisplus.BuildConfig.VERSION_NAME} (${com.deelabs.untisplus.BuildConfig.VERSION_CODE})")
			appendLine()
		}
		val body = runCatching {
			// Only capture this app's process, never device-wide logcat.
			val pid = Process.myPid()
			val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "--pid=$pid", "-t", "$maxLines"))
			val text = process.inputStream.bufferedReader().use { it.readText() }
			process.errorStream.close()
			val exit = process.waitFor()
			val scrubbed = if (exit == 0 && text.isNotBlank()) text else {
				Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", "$maxLines")).inputStream.bufferedReader().use { it.readText() }
					.lines().filter { it.contains(context.packageName) }.joinToString("\n")
			}
			scrubbed.redactSecrets()
		}.getOrElse { "Failed to read logcat: ${it.message}" }
		return header + body
	}

	fun createShareIntent(context: Context): Intent {
		val logsDir = File(context.cacheDir, "logs").apply { mkdirs() }
		val logFile = File(logsDir, "untisplus-log.txt")
		logFile.writeText(collectRedactedLogs(context))

		val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", logFile)
		return Intent(Intent.ACTION_SEND).apply {
			type = "text/plain"
			putExtra(Intent.EXTRA_STREAM, uri)
			putExtra(Intent.EXTRA_SUBJECT, "UntisPlus logs")
			addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
		}
	}

	/** Builds a prefilled GitHub web issue URL (no token, no automatic upload). */
	fun buildIssueUrl(context: Context): String {
		val logs = collectRedactedLogs(context, maxLines = 120).takeLast(3500)
		val body = buildString {
			appendLine("## What happened")
			appendLine("(Describe the bug, screen, and account type: student / parent / teacher)")
			appendLine()
			appendLine("## Expected behavior")
			appendLine()
			appendLine("## App information")
			appendLine("- Version: ${com.deelabs.untisplus.BuildConfig.VERSION_NAME} (${com.deelabs.untisplus.BuildConfig.VERSION_CODE})")
			appendLine("- Package: ${context.packageName}")
			appendLine("- Provider: official-direct / proxy (circle one)")
			appendLine()
			appendLine("## Redacted logs (secrets removed)")
			appendLine("```text")
			appendLine(logs.ifBlank { "(no logs captured)" })
			appendLine("```")
		}
		return android.net.Uri.parse("https://github.com/UntisPlus/UntisPlus-Android/issues/new")
			.buildUpon()
			.appendQueryParameter("title", "[Bug] ")
			.appendQueryParameter("body", body.take(8000))
			.build()
			.toString()
	}

	private fun String.redactSecrets(): String =
		SECRET_PATTERNS.fold(this) { text, pattern ->
			text.replace(pattern) { match ->
				val group = match.groupValues.getOrNull(1).orEmpty()
				group + "[REDACTED]" + match.groupValues.getOrNull(2).orEmpty()
			}
		}
}
