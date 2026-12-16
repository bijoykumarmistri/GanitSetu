package com.ganitsetu.app.diagnostics

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import androidx.core.content.FileProvider
import com.ganitsetu.app.data.preferences.ThemePreferences
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Captures in-process Android Logcat logs and device diagnostics into a cache file
 * and exposes a FileProvider-backed share intent for user bug reports.
 */
object BugReportManager {

    private const val BUG_REPORTS_DIR = "bug_reports"
    private const val DEFAULT_MAX_LOG_LINES = 1000
    private val FILE_TIMESTAMP_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").withZone(ZoneOffset.UTC)

    suspend fun createBugReportFile(
        context: Context,
        themePreferences: ThemePreferences,
        maxLines: Int = DEFAULT_MAX_LOG_LINES,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): File = withContext(ioDispatcher) {
        val reportsDir = File(context.cacheDir, BUG_REPORTS_DIR).apply {
            if (!exists()) {
                mkdirs()
            } else {
                // Keep cache bounded by clearing previous report files before generating a new one.
                listFiles()?.forEach { oldFile ->
                    if (oldFile.isFile) oldFile.delete()
                }
            }
        }

        val timestamp = FILE_TIMESTAMP_FORMAT.format(Instant.now())
        val reportFile = File(reportsDir, "ganitsetu_bug_report_$timestamp.txt")
        val header = buildDiagnosticsHeader(context, themePreferences)
        val logLines = captureLogcatLines(maxLines = maxLines, pid = Process.myPid())
        val content = formatBugReport(header = header, logLines = logLines, maxLines = maxLines)

        reportFile.writeText(content, Charsets.UTF_8)
        reportFile
    }

    fun createShareIntent(
        context: Context,
        reportFile: File,
        chooserTitle: String,
        subject: String,
        bodyText: String,
    ): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            reportFile,
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, bodyText)
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(subject, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    internal fun buildDiagnosticsHeader(
        context: Context,
        themePreferences: ThemePreferences,
        now: Instant = Instant.now(),
    ): String {
        val pkgInfo = getPackageInfoCompat(context)
        val versionName = pkgInfo?.versionName ?: "unknown"
        val versionCode = if (pkgInfo != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }
        } else {
            -1L
        }

        return buildString {
            appendLine("=== GanitSetu Bug Report ===")
            appendLine("Timestamp (UTC): ${DateTimeFormatter.ISO_INSTANT.format(now)}")
            appendLine("Package: ${context.packageName}")
            appendLine("App Version: $versionName ($versionCode)")
            appendLine("Android OS: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("ABI: ${Build.SUPPORTED_ABIS.firstOrNull().orEmpty()}")
            appendLine("Language: ${themePreferences.appLanguage.languageTag}")
            appendLine("Bengali Foundational Numerals: ${themePreferences.useBengaliNumeralsInFoundational}")
            appendLine("Theme Mode: ${themePreferences.themeMode.name}")
            appendLine("Dynamic Color: ${themePreferences.useDynamicColor}")
            appendLine("Haptics Enabled: ${themePreferences.hapticsEnabled}")
        }.trimEnd()
    }

    internal fun formatBugReport(
        header: String,
        logLines: List<String>,
        maxLines: Int = DEFAULT_MAX_LOG_LINES,
    ): String {
        val boundedLogs = if (logLines.size > maxLines) {
            logLines.takeLast(maxLines)
        } else {
            logLines
        }
        return buildString {
            appendLine(header)
            appendLine()
            appendLine("=== Logcat Output (last ${boundedLogs.size} lines) ===")
            if (boundedLogs.isEmpty()) {
                appendLine("(No logcat entries captured for this process.)")
            } else {
                boundedLogs.forEach { appendLine(it) }
            }
        }
    }

    private fun captureLogcatLines(maxLines: Int, pid: Int): List<String> {
        val pidAttempt = runLogcatCommand(
            listOf("logcat", "-d", "-v", "threadtime", "--pid=$pid", "-t", maxLines.toString()),
        )
        if (pidAttempt.isNotEmpty()) return pidAttempt

        return runLogcatCommand(
            listOf("logcat", "-d", "-v", "threadtime", "-t", maxLines.toString()),
        )
    }

    private fun runLogcatCommand(command: List<String>): List<String> {
        return runCatching {
            val process = ProcessBuilder(command)
                .redirectErrorStream(true)
                .start()
            val lines = process.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                reader.readLines()
            }
            process.waitFor()
            lines.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun getPackageInfoCompat(context: Context): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
    }.getOrNull()
}
