package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.os.Build
import android.os.Process
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

object CrashReporter {
    const val EXTRA_CRASH_REPORT = "extra_crash_report"
    private const val CRASH_PREFS = "webforge_crash_prefs"
    private const val KEY_LAST_CRASH_TRACE = "last_crash_stacktrace"
    private const val CRASH_FILE_NAME = "webforge_crash_report.txt"
    private const val MAX_REPORT_CHARS = 32_000

    @Volatile
    private var installed = false

    fun install(application: Application) {
        if (installed) return
        installed = true
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val report = runCatching {
                buildDiagnosticReport(application, thread, throwable)
            }.getOrElse {
                "Thread: ${thread.name}\n${throwable.stackTraceToString()}"
            }

            runCatching { saveReportSync(application, report) }

            val launchedIsolated = runCatching {
                val intent = Intent(application, CrashReportActivity::class.java).apply {
                    putExtra(EXTRA_CRASH_REPORT, report.take(MAX_REPORT_CHARS))
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION,
                    )
                }
                application.startActivity(intent)
                true
            }.getOrDefault(false)

            if (launchedIsolated) {
                runCatching { Thread.sleep(180L) }
                Process.killProcess(Process.myPid())
                exitProcess(10)
            } else if (previousHandler != null) {
                previousHandler.uncaughtException(thread, throwable)
            } else {
                Process.killProcess(Process.myPid())
                exitProcess(10)
            }
        }
    }

    fun buildDiagnosticReport(
        context: Context,
        thread: Thread,
        throwable: Throwable,
    ): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())
        val pkgInfo = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        val versionName = pkgInfo?.versionName ?: "?"
        val versionCode = pkgInfo?.let { getCompatVersionCode(it) } ?: -1L
        val abis = runCatching { Build.SUPPORTED_ABIS?.joinToString(", ").orEmpty() }.getOrDefault("")

        val sw = StringWriter()
        val pw = PrintWriter(sw)
        pw.println("=== WebForge Crash Report ===")
        pw.println("Time: $timestamp")
        pw.println("App: ${context.packageName} v$versionName ($versionCode)")
        pw.println("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        pw.println("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.BRAND} / ${Build.DEVICE})")
        if (abis.isNotBlank()) pw.println("ABIs: $abis")
        pw.println("Thread: ${thread.name} (id=${thread.id})")
        pw.println("-----------------------------")
        throwable.printStackTrace(pw)
        pw.flush()
        return sw.toString().take(MAX_REPORT_CHARS)
    }

    @Suppress("DEPRECATION")
    private fun getCompatVersionCode(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }
    }

    fun saveReportSync(context: Context, report: String) {
        val clipped = report.take(MAX_REPORT_CHARS)
        runCatching {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            file.writeText(clipped, Charsets.UTF_8)
        }
        runCatching {
            context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_CRASH_TRACE, clipped)
                .commit()
        }
    }

    fun readSavedReport(context: Context): String? {
        val fromFile = runCatching {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            if (file.exists()) file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() } else null
        }.getOrNull()
        if (!fromFile.isNullOrBlank()) return fromFile

        return runCatching {
            context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_LAST_CRASH_TRACE, null)
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun clearSavedReport(context: Context) {
        runCatching {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            if (file.exists()) file.delete()
        }
        runCatching {
            context.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_LAST_CRASH_TRACE)
                .commit()
        }
    }
}
