package com.example.domain.pdf

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

data class ExternalPdfApp(
    val packageName: String,
    val appName: String,
    val isWps: Boolean,
    val isRecommended: Boolean,
)

object ExternalPdfOpener {

    val WPS_PACKAGES = listOf(
        "cn.wps.moffice_eng",
        "cn.wps.moffice_i18n",
        "cn.wps.moffice",
        "com.kingsoft.moffice_eng",
    )

    private val PRIORITIZED_PACKAGES = WPS_PACKAGES + listOf(
        "com.adobe.reader",
        "com.google.android.apps.pdfviewer",
        "com.google.android.apps.docs",
    )

    fun writePdfToCacheFile(context: Context, fileName: String, bytes: ByteArray): File {
        val dir = File(context.cacheDir, "pdf_cache").apply { mkdirs() }
        val cleanName = fileName
            .substringAfterLast('/')
            .ifBlank { "document.pdf" }
            .replace(Regex("[^A-Za-z0-9._\\-]"), "_")
            .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }
        val target = File(dir, cleanName)
        target.writeBytes(bytes)
        return target
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        if (packageName.isBlank()) return false
        return runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun findInstalledWpsPackage(context: Context): ExternalPdfApp? {
        return queryInstalledPdfApps(context).firstOrNull { it.isWps }
    }

    fun queryInstalledPdfApps(context: Context): List<ExternalPdfApp> {
        val pm = context.packageManager
        val dummyFile = File(File(context.cacheDir, "pdf_cache").apply { mkdirs() }, "__probe.pdf")
        val uri = runCatching {
            if (!dummyFile.exists()) dummyFile.writeBytes(byteArrayOf(0x25, 0x50, 0x44, 0x46))
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dummyFile)
        }.getOrNull() ?: return emptyList()

        val probeIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    probeIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(probeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }
        }.getOrDefault(emptyList())

        val seen = LinkedHashMap<String, ExternalPdfApp>()
        resolved.forEach { info ->
            val pkg = info.activityInfo?.packageName ?: return@forEach
            if (pkg == context.packageName) return@forEach
            if (!seen.containsKey(pkg)) {
                val label = runCatching { info.loadLabel(pm).toString() }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: friendlyFallbackName(pkg)
                val isWps = pkg in WPS_PACKAGES ||
                    label.contains("wps", ignoreCase = true) ||
                    label.contains("kingsoft", ignoreCase = true)
                val isRecommended = isWps || pkg in PRIORITIZED_PACKAGES
                seen[pkg] = ExternalPdfApp(
                    packageName = pkg,
                    appName = label,
                    isWps = isWps,
                    isRecommended = isRecommended,
                )
            }
        }

        // Also check explicitly queried prioritized packages in case OEM filtered MATCH_DEFAULT_ONLY
        PRIORITIZED_PACKAGES.forEach { pkg ->
            if (!seen.containsKey(pkg) && isPackageInstalled(context, pkg)) {
                val appName = runCatching {
                    val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getApplicationInfo(pkg, 0)
                    }
                    pm.getApplicationLabel(appInfo).toString()
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: friendlyFallbackName(pkg)
                seen[pkg] = ExternalPdfApp(
                    packageName = pkg,
                    appName = appName,
                    isWps = pkg in WPS_PACKAGES,
                    isRecommended = true,
                )
            }
        }

        return seen.values.sortedWith(
            compareByDescending<ExternalPdfApp> { it.isWps }
                .thenByDescending { it.isRecommended }
                .thenBy { it.appName.lowercase(Locale.ROOT) },
        )
    }

    fun openPdfExternal(
        context: Context,
        pdfFile: File,
        packageName: String? = null,
        chooserTitle: String = "Open PDF",
    ): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!packageName.isNullOrBlank()) {
                setPackage(packageName)
            }
        }
        val launchIntent = if (packageName.isNullOrBlank()) {
            Intent.createChooser(viewIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            viewIntent
        }
        context.startActivity(launchIntent)
    }

    fun sharePdfFile(
        context: Context,
        pdfFile: File,
        chooserTitle: String = "Share PDF",
    ): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun friendlyFallbackName(pkg: String): String = when {
        pkg in WPS_PACKAGES -> "WPS Office"
        pkg == "com.adobe.reader" -> "Adobe Acrobat"
        pkg == "com.google.android.apps.pdfviewer" -> "Google PDF Viewer"
        pkg == "com.google.android.apps.docs" -> "Google Drive PDF"
        else -> pkg.substringAfterLast('.')
    }
}
