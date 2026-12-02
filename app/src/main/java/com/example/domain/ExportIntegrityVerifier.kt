package com.example.domain

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Cryptographic integrity checks executed immediately after building any APK/ZIP/HTML
 * artifact to guarantee the exported bundle's entry file matches the prepared editor content.
 */
object ExportIntegrityVerifier {

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(text: String): String =
        sha256Hex(text.toByteArray(Charsets.UTF_8))

    fun extractZipEntry(archiveBytes: ByteArray, entryPath: String): ByteArray? {
        val normalizedTarget = entryPath.trimStart('/')
        ZipInputStream(ByteArrayInputStream(archiveBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.trimStart('/') == normalizedTarget) {
                    return zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return null
    }

    fun verifyArchiveEntrySha256(
        archiveBytes: ByteArray,
        entryPath: String,
        expectedHtml: String,
        label: String,
    ): Result<String> {
        val actualBytes = extractZipEntry(archiveBytes, entryPath)
            ?: return Result.failure(
                IllegalStateException(
                    "فشل التحقق بعد البناء ($label): الملف $entryPath غير موجود داخل الحزمة المُصدَّرة.",
                ),
            )
        val actualHash = sha256Hex(actualBytes)
        val expectedHash = sha256Hex(expectedHtml)
        if (actualHash != expectedHash) {
            return Result.failure(
                IllegalStateException(
                    "فشل التحقق من تطابق SHA-256 ($label): محتوى $entryPath (${actualHash.take(12)}) لا يطابق المشروع (${expectedHash.take(12)}). تم إلغاء التصدير.",
                ),
            )
        }
        return Result.success(actualHash)
    }

    fun verifyApkUrlConfig(apkBytes: ByteArray, expectedStartUrl: String): Result<Unit> {
        val configBytes = extractZipEntry(apkBytes, "assets/app_config.json")
            ?: return Result.failure(
                IllegalStateException("فشل التحقق بعد بناء APK: ملف app_config.json غير موجود."),
            )
        return runCatching {
            val obj = JSONObject(configBytes.toString(Charsets.UTF_8))
            val actualUrl = obj.optString("startUrl", "").trim()
            if (actualUrl != expectedStartUrl.trim()) {
                error("فشل التحقق من رابط التطبيق داخل APK ($actualUrl != ${expectedStartUrl.trim()}).")
            }
        }
    }
}
