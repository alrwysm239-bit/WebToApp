package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.GeminiConfig
import com.example.ai.configureAppCheck
import com.example.data.model.AppExportConfig
import com.example.data.model.AppOrientation
import com.example.data.model.AppSourceMode
import com.example.domain.ZipArchiveManager
import com.example.domain.apk.OnDeviceApkBuilder
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue(appName == "WebForge" || appName == "ويب فورج")
    }

    @Test
    fun `configureAppCheck initializes default FirebaseApp without throwing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        configureAppCheck(context, null)
        assertTrue("FirebaseApp should initialize cleanly with Context", FirebaseApp.getApps(context).isNotEmpty())
    }

    @Test
    fun `geminiConfig uses DEFAULT_PROXY_URL automatically and enforces https admin override`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        GeminiConfig.init(context)
        GeminiConfig.resetCustomSettings(context)

        assertEquals(
            "https://late-feather-3c04webforge-ai.alrwysm239.workers.dev",
            GeminiConfig.DEFAULT_PROXY_URL,
        )
        assertEquals(GeminiConfig.DEFAULT_PROXY_URL, GeminiConfig.resolveProxyUrl(context))

        val invalidHttp = GeminiConfig.validateProxyUrl("http://example.workers.dev")
        assertTrue(invalidHttp.isFailure)

        val invalidPlainText = GeminiConfig.validateProxyUrl("not a url")
        assertTrue(invalidPlainText.isFailure)

        val savedCustom = GeminiConfig.saveCustomProxyUrl("  https://custom-proxy.example.workers.dev/  ", context)
        assertTrue(savedCustom.isSuccess)
        assertEquals("https://custom-proxy.example.workers.dev", GeminiConfig.resolveProxyUrl(context))

        assertEquals(
            "https://custom-proxy.example.workers.dev/v1beta/models/gemini-3.7-flash:generateContent",
            com.example.ai.GeminiRest.buildEndpointUrl(
                GeminiConfig.resolveProxyUrl(context),
                GeminiConfig.MODEL,
                stream = false,
            ),
        )
        assertEquals(
            "https://custom-proxy.example.workers.dev/v1beta/models/gemini-3.7-flash:streamGenerateContent?alt=sse",
            com.example.ai.GeminiRest.buildEndpointUrl(
                GeminiConfig.resolveProxyUrl(context),
                GeminiConfig.MODEL,
                stream = true,
            ),
        )

        GeminiConfig.saveCustomProxyUrl("", context)
        assertEquals(GeminiConfig.DEFAULT_PROXY_URL, GeminiConfig.resolveProxyUrl(context))
    }

    @Test
    fun `onDeviceApkBuilder produces valid installable apk with persistent signing certificate`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bigArabicHtml = buildString {
            append("<!DOCTYPE html><html lang='ar' dir='rtl'><head><meta charset='UTF-8'>")
            append("<meta name='viewport' content='width=device-width,initial-scale=1.0'><title>وهج TV</title></head><body>")
            repeat(2000) { idx -> append("<div class='ch'>قناة مباشرة $idx — بث مستقر</div>") }
            append("</body></html>")
        }
        val config = AppExportConfig(
            appName = "وهج TV",
            packageName = "com.wahgtv",
            sourceMode = AppSourceMode.HTML,
            orientation = AppOrientation.AUTO,
            ads = com.example.data.model.AppAdsConfig(adsEnabled = true),
            webToApp = com.example.data.model.WebToAppExtrasConfig(
                appLockEnabled = true,
                appLockPassword = "1234",
                bottomNavBarEnabled = true,
            ),
        )

        val apk1 = OnDeviceApkBuilder.buildSignedApk(
            context = context,
            projectName = "وهج TV",
            html = bigArabicHtml,
            assets = emptyList(),
            config = config,
        )
        val apk2 = OnDeviceApkBuilder.buildSignedApk(
            context = context,
            projectName = "وهج TV",
            html = bigArabicHtml,
            assets = emptyList(),
            config = config,
        )

        // Verify persistent signing certificate matches across rebuilds
        fun extractEntry(apk: ByteArray, entryName: String): ByteArray {
            ZipInputStream(ByteArrayInputStream(apk)).use { zis ->
                var e = zis.nextEntry
                while (e != null) {
                    if (e.name == entryName) return zis.readBytes()
                    e = zis.nextEntry
                }
            }
            error("Missing $entryName")
        }
        assertArrayEquals(
            "Signing certificate must persist across rebuilds",
            extractEntry(apk1, "META-INF/CERT.RSA"),
            extractEntry(apk2, "META-INF/CERT.RSA"),
        )

        val sdkRoot = System.getenv("ANDROID_SDK_ROOT") ?: System.getenv("ANDROID_HOME")
        if (sdkRoot != null) {
            val buildTools = File(sdkRoot, "build-tools").listFiles()?.filter { it.isDirectory }?.maxByOrNull { it.name }
            if (buildTools != null) {
                val outApk = File.createTempFile("ondevice-builder-", ".apk")
                outApk.writeBytes(apk1)
                try {
                    val aapt2 = File(buildTools, "aapt2").absolutePath
                    val badging = ProcessBuilder(aapt2, "dump", "badging", outApk.absolutePath)
                        .redirectErrorStream(true).start()
                    val badgingOut = badging.inputStream.bufferedReader().readText()
                    assertEquals("aapt2 dump badging failed:\n$badgingOut", 0, badging.waitFor())
                    assertTrue(badgingOut.contains("name='com.wahgtv'"))
                    assertTrue(badgingOut.contains("وهج TV"))

                    val apksigner = File(buildTools, "apksigner").absolutePath
                    val verify = ProcessBuilder(apksigner, "verify", "--verbose", "--min-sdk-version", "24", outApk.absolutePath)
                        .redirectErrorStream(true).start()
                    val verifyOut = verify.inputStream.bufferedReader().readText()
                    assertEquals("apksigner verify failed:\n$verifyOut", 0, verify.waitFor())
                } finally {
                    outApk.delete()
                }
            }
        }
    }

    @Test
    fun `website deploy map includes manifest sw and head registration links`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val files = ZipArchiveManager.buildWebsiteFileMap(
            context = context,
            projectName = "MyPwaSite",
            html = "<html><head><title>Hi</title></head><body>Hello</body></html>",
            assets = emptyList(),
            config = AppExportConfig(appName = "MyPwaSite", themeColorHex = "#5B3DF5"),
            includePwa = true,
        )
        assertTrue(files.containsKey("manifest.webmanifest"))
        assertTrue(files.containsKey("sw.js"))
        assertTrue(files.containsKey("icon-192.png"))
        assertTrue(files.containsKey("icon-512.png"))

        val indexHtml = files["index.html"]!!.toString(Charsets.UTF_8)
        val headEnd = indexHtml.indexOf("</head>", ignoreCase = true)
        assertTrue(headEnd > 0)
        val headPart = indexHtml.substring(0, headEnd)
        assertTrue(headPart.contains("manifest.webmanifest"))
        assertTrue(headPart.contains("serviceWorker.register"))
    }

    @Test
    fun `aiIconRenderer generates 4 offline icons across all 6 styles adaptive foreground and all sizes`() {
        com.example.data.model.AiIconStyle.entries.forEach { style ->
            val options = com.example.ai.AiIconRenderer.generateOfflineFallbackIcons(
                appName = "متجر النور",
                style = style,
                primaryColorHex = "#5B3DF5",
                count = 4,
            )
            assertEquals("Expected 4 icon options for ${style.name}", 4, options.size)
            assertTrue(options.all { it.isNotBlank() })
        }

        val sample = com.example.ai.AiIconRenderer.generateOfflineFallbackIcons(
            appName = "WebForge",
            style = com.example.data.model.AiIconStyle.GRADIENT,
        ).first()
        val adaptive = com.example.ai.AiIconRenderer.renderAdaptiveForegroundPngBytes(sample, 512)
        assertTrue(adaptive != null && adaptive.isNotEmpty())

        val allSizes = com.example.ai.AiIconRenderer.exportAllIconSizes(sample)
        listOf(
            "mdpi",
            "hdpi",
            "xhdpi",
            "xxhdpi",
            "xxxhdpi",
            "play_512",
            "pwa_192",
            "pwa_512",
            "favicon_32",
            "favicon_64",
            "adaptive_foreground_1024",
            "master_1024",
        ).forEach { key ->
            assertTrue("Missing size key $key", allSizes[key]?.isNotEmpty() == true)
        }

        val bigBitmap = android.graphics.Bitmap.createBitmap(1600, 1200, android.graphics.Bitmap.Config.ARGB_8888)
        val encodedVision = com.example.ai.AiIconRenderer.encodeBitmapForVision(bigBitmap)
        bigBitmap.recycle()
        assertTrue(encodedVision != null)
        val decodedBytes = android.util.Base64.decode(encodedVision!!.base64, android.util.Base64.DEFAULT)
        assertTrue(decodedBytes.size <= com.example.ai.AiIconRenderer.MAX_VISION_BYTES)
    }

    @Test
    fun `room aiChatRepository creates conversations persists patches updates text and cascades delete`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.WebForgeDatabase::class.java,
        ).allowMainThreadQueries().build()
        try {
            val dao = db.aiChatDao()
            val repo = com.example.data.local.AiChatRepository(dao)

            val convId = repo.createConversation("اختبار جيميني")
            val userMsgId = repo.appendMessage(
                conversationId = convId,
                msg = com.example.data.model.AiChatMessage(isUser = true, text = "عدّل ملف CSS"),
            )
            val assistantMsgId = repo.appendMessage(
                conversationId = convId,
                msg = com.example.data.model.AiChatMessage(
                    isUser = false,
                    text = "تم التحديث",
                    proposedCode = "<html><body>OK</body></html>",
                    filePatches = listOf(com.example.data.model.AiFilePatch("styles/main.css", "body{color:#fff}")),
                ),
            )
            assertTrue(userMsgId > 0L && assistantMsgId > 0L)

            repo.updateMessageText(userMsgId, "عدّل ملفات CSS و HTML")
            val observed = repo.observeMessages(convId).first()
            assertEquals(2, observed.size)
            assertEquals("عدّل ملفات CSS و HTML", observed[0].text)
            assertEquals("styles/main.css", observed[1].filePatches.firstOrNull()?.path)
            assertEquals("body{color:#fff}", observed[1].filePatches.firstOrNull()?.content)

            repo.deleteConversation(convId)
            assertTrue(dao.getMessagesOnce(convId).isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `crashReporter saves reads clears full diagnostic report`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        CrashReporter.clearSavedReport(context)
        assertEquals(null, CrashReporter.readSavedReport(context))

        val sampleError = IllegalStateException("Simulated startup crash", RuntimeException("Root DB failure"))
        val report = CrashReporter.buildDiagnosticReport(context, Thread.currentThread(), sampleError)
        assertTrue(report.contains("WebForge Crash Report"))
        assertTrue(report.contains("Simulated startup crash"))
        assertTrue(report.contains("Root DB failure"))
        assertTrue(report.contains("SDK"))

        CrashReporter.saveReportSync(context, report)
        val restored = CrashReporter.readSavedReport(context)
        assertEquals(report, restored)

        CrashReporter.clearSavedReport(context)
        assertEquals(null, CrashReporter.readSavedReport(context))
    }

    @Test
    fun `webForgeDatabase verifyOrResetOnBackground opens cleanly and handles v7 schema`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = com.example.data.local.WebForgeDatabase.verifyOrResetOnBackground(context)
        assertTrue(db.openHelper.writableDatabase.isOpen)
        assertEquals(7, db.openHelper.writableDatabase.version)
    }

    @Test
    fun `stringsFor loads all 13 json assets cleanly without large constructor`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.data.model.AppLanguage.entries.forEach { lang ->
            val s = com.example.ui.i18n.stringsFor(context, lang)
            assertTrue("appName blank for ${lang.code}", s.appName.isNotBlank())
            assertTrue("navHome blank for ${lang.code}", s.navHome.isNotBlank())
            assertTrue("crashReportTitle blank for ${lang.code}", s.crashReportTitle.isNotBlank())
        }
        val ar = com.example.ui.i18n.stringsFor(context, com.example.data.model.AppLanguage.AR)
        val en = com.example.ui.i18n.stringsFor(context, com.example.data.model.AppLanguage.EN)
        val id = com.example.ui.i18n.stringsFor(context, com.example.data.model.AppLanguage.ID)
        assertEquals("الرئيسية", ar.navHome)
        assertEquals("Home", en.navHome)
        assertEquals("Beranda", id.navHome)
        assertTrue(com.example.ui.i18n.WebForgeStrings::class.java.declaredConstructors.maxOf { it.parameterCount } <= 3)
    }

    @Test
    fun `webForgeColorSchemes provide high contrast text tokens across dark amoled and light modes`() {
        val darkScheme = com.example.ui.theme.buildWebForgeColorScheme(
            useDark = true,
            isAmoled = false,
            primarySeed = com.example.ui.theme.WebForgePrimary,
            secondarySeed = com.example.ui.theme.WebForgeAccent,
            tertiarySeed = com.example.ui.theme.WebForgeSuccess,
        )
        assertTrue(com.example.ui.theme.relativeLuminance(darkScheme.onBackground) > 0.7f)
        assertTrue(com.example.ui.theme.relativeLuminance(darkScheme.onSurface) > 0.7f)
        assertTrue(com.example.ui.theme.contrastRatio(darkScheme.onBackground, darkScheme.background) >= 7.0f)
        assertTrue(com.example.ui.theme.contrastRatio(darkScheme.onSurface, darkScheme.surface) >= 7.0f)

        val amoledScheme = com.example.ui.theme.buildWebForgeColorScheme(
            useDark = true,
            isAmoled = true,
            primarySeed = com.example.ui.theme.WebForgePrimary,
            secondarySeed = com.example.ui.theme.WebForgeAccent,
            tertiarySeed = com.example.ui.theme.WebForgeSuccess,
        )
        assertTrue(com.example.ui.theme.relativeLuminance(amoledScheme.onBackground) > 0.7f)
        assertTrue(com.example.ui.theme.contrastRatio(amoledScheme.onSurface, amoledScheme.surface) >= 7.0f)

        val lightScheme = com.example.ui.theme.buildWebForgeColorScheme(
            useDark = false,
            isAmoled = false,
            primarySeed = com.example.ui.theme.WebForgePrimary,
            secondarySeed = com.example.ui.theme.WebForgeAccent,
            tertiarySeed = com.example.ui.theme.WebForgeSuccess,
        )
        assertTrue(com.example.ui.theme.relativeLuminance(lightScheme.onBackground) < 0.1f)
        assertTrue(com.example.ui.theme.contrastRatio(lightScheme.onSurface, lightScheme.surface) >= 7.0f)
    }

    @Test
    fun `built apk embeds exact user html sha256 and projectRepository cleans up thumbnails`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val customHtml = "<!DOCTYPE html><html lang='ar'><body><h1>مشروعي الخاص 9876</h1></body></html>"
        val cfg = AppExportConfig(
            appName = "مشروعي",
            packageName = "com.test.mycustomapp",
            sourceMode = AppSourceMode.HTML,
        )
        val expectedSha = com.example.domain.ExportIntegrityVerifier.sha256Hex(customHtml)
        val apkBytes = OnDeviceApkBuilder.buildSignedApk(
            context = context,
            projectName = "مشروعي",
            html = customHtml,
            assets = emptyList(),
            config = cfg,
        )
        val verified = com.example.domain.ExportIntegrityVerifier.verifyArchiveEntrySha256(
            archiveBytes = apkBytes,
            entryPath = "assets/www/index.html",
            expectedHtml = customHtml,
            label = "APK",
        )
        assertTrue(verified.isSuccess)
        assertEquals(expectedSha, verified.getOrNull())

        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.WebForgeDatabase::class.java,
        ).allowMainThreadQueries().build()
        try {
            val repo = com.example.data.repository.ProjectRepository(db.projectDao(), context)
            val id = repo.saveProject(
                id = 0L,
                name = "Test Thumb Project",
                htmlContent = customHtml,
                assets = emptyList(),
                config = cfg,
                publishedUrl = null,
                lastProvider = null,
                isFavorite = false,
            )
            val thumb = com.example.domain.ProjectThumbnailGenerator.thumbnailFile(context, id)
            thumb.parentFile?.mkdirs()
            thumb.writeBytes(byteArrayOf(1, 2, 3, 4))
            assertTrue(thumb.exists())

            val list = repo.allProjects.first()
            val summary = list.first { it.id == id }
            assertEquals(customHtml.toByteArray(Charsets.UTF_8).size, summary.htmlSizeBytes)
            assertEquals(thumb.absolutePath, summary.thumbnailPath)

            repo.deleteProject(id)
            assertTrue("Deleting project must delete its thumbnail file", !thumb.exists())
        } finally {
            db.close()
        }
    }

    @Test
    fun `multiProjectBackupZip shareZip projectStatsWithPdf and externalPdfOpener fallback work safely`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val p1 = com.example.data.local.ProjectEntity(
            id = 10L,
            name = "Alpha Site",
            htmlContent = "<h1>Alpha</h1>",
            assetsJson = "[]",
            appConfigJson = """{"appName":"Alpha"}""",
            publishedUrl = null,
            lastProviderKey = null,
            updatedAt = 1_700_000_000_000L,
        )
        val snap = com.example.data.local.ProjectHistoryEntity(
            id = 1L,
            projectId = 10L,
            label = "Snap 1",
            htmlContent = "<h1>Old Alpha</h1>",
            assetsJson = "[]",
            createdAt = 1_700_000_000_000L,
        )
        val backupZip = ZipArchiveManager.buildMultiProjectBackupZip(
            projects = listOf(p1),
            historyByProject = mapOf(10L to listOf(snap)),
            decodeAssetsFn = { emptyList() },
        )
        val parsed = ZipArchiveManager.parseBackupOrProjectZip(backupZip)
        assertEquals(1, parsed.size)
        assertEquals("Alpha Site", parsed[0].name)
        assertEquals("<h1>Alpha</h1>", parsed[0].htmlContent)
        assertEquals(1, parsed[0].history.size)

        val shareZip = ZipArchiveManager.buildSingleProjectShareZip(
            name = "Beta",
            htmlContent = "<h1>Beta</h1>",
            assets = listOf(com.example.data.model.ProjectAsset("app.js", "application/javascript", textContent = "console.log(1)")),
            assetsJson = "[]",
            appConfigJson = "{}",
        )
        val parsedShare = ZipArchiveManager.parseBackupOrProjectZip(shareZip)
        assertEquals(1, parsedShare.size)
        assertEquals("Beta", parsedShare[0].name)
        assertTrue(parsedShare[0].assets.any { it.path == "app.js" })

        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.WebForgeDatabase::class.java,
        ).allowMainThreadQueries().build()
        try {
            val repo = com.example.data.repository.ProjectRepository(db.projectDao(), context)
            val pdfBytes = "%PDF-1.4\n%%EOF".toByteArray()
            val pid = repo.saveProject(
                id = 0L,
                name = "PDF Catalog",
                htmlContent = "<h1>Docs</h1>",
                assets = listOf(
                    com.example.data.model.ProjectAsset(
                        path = "docs/guide.pdf",
                        mimeType = "application/pdf",
                        base64Content = android.util.Base64.encodeToString(pdfBytes, android.util.Base64.NO_WRAP),
                        sizeBytes = pdfBytes.size,
                    ),
                ),
                config = AppExportConfig(appName = "PDF Catalog"),
                publishedUrl = null,
                lastProvider = null,
                isFavorite = false,
            )
            val summary = repo.allProjects.first().first { it.id == pid }
            assertEquals(1, summary.pdfCount)
            assertEquals("<h1>Docs</h1>".toByteArray().size + pdfBytes.size, summary.totalSizeBytes)
            assertTrue(summary.createdAt > 0L)
        } finally {
            db.close()
        }

        val payload = ZipArchiveManager.encodeProjectSharePayload("Gamma", "<h1>Gamma</h1>", "{}")
        val decoded = ZipArchiveManager.decodeProjectSharePayload(payload)
        assertEquals("Gamma", decoded?.name)
        assertEquals("<h1>Gamma</h1>", decoded?.htmlContent)

        // Verify ExternalPdfOpener writes cache file, checks installed apps, and opens/chooses safely without crashing
        val cachedPdf = com.example.domain.pdf.ExternalPdfOpener.writePdfToCacheFile(
            context,
            "docs/my report.pdf",
            "%PDF-1.4\n%%EOF".toByteArray(),
        )
        assertTrue(cachedPdf.exists())
        assertTrue(!com.example.domain.pdf.ExternalPdfOpener.isPackageInstalled(context, "cn.wps.moffice_eng"))
        val apps = com.example.domain.pdf.ExternalPdfOpener.queryInstalledPdfApps(context)
        assertTrue(apps.isEmpty())
        val chooserResult = com.example.domain.pdf.ExternalPdfOpener.openPdfExternal(
            context = context,
            pdfFile = cachedPdf,
            packageName = null,
        )
        assertTrue(chooserResult.isSuccess)
    }

    @Test
    fun `biometricCapability mainActivityHost and settingsRepository lock pin persistence work cleanly`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // BiometricPrompt requires MainActivity to extend FragmentActivity
        assertTrue(
            "MainActivity must extend FragmentActivity for BiometricPrompt",
            androidx.fragment.app.FragmentActivity::class.java.isAssignableFrom(MainActivity::class.java),
        )

        val capability = com.example.domain.security.BiometricAuthHelper.checkBiometricCapability(context)
        assertTrue(capability.status in com.example.domain.security.BiometricStatus.entries)

        val repo = com.example.data.local.SettingsRepository(context)
        repo.setBiometricLockConfig(
            enabled = true,
            lockOnBackground = false,
            inactivityMinutes = 15,
            allowDeviceCredential = false,
        )
        repo.setBackupPin("4829")

        val saved = repo.settingsFlow.first()
        assertTrue(saved.biometricLockEnabled)
        assertTrue(!saved.lockOnBackground)
        assertEquals(15, saved.inactivityLockMinutes)
        assertTrue(!saved.allowDeviceCredentialFallback)
        assertTrue(saved.hasBackupPin)
        assertTrue("Raw PIN must never be stored in DataStore", saved.backupPinHash != "4829")
        assertTrue(
            com.example.domain.security.PinSecurityHelper.verifyPin(
                "4829",
                saved.backupPinHash,
                saved.backupPinSalt,
            ),
        )
        assertTrue(
            !com.example.domain.security.PinSecurityHelper.verifyPin(
                "0000",
                saved.backupPinHash,
                saved.backupPinSalt,
            ),
        )

        repo.setBackupPin(null)
        repo.setBiometricLockConfig(enabled = false)
        val cleared = repo.settingsFlow.first()
        assertTrue(!cleared.biometricLockEnabled)
        assertTrue(!cleared.hasBackupPin)
    }

    @Test
    fun `adMobValidator adsManager surface rules and webAdHtmlInjector work accurately`() {
        val validApp = com.example.domain.ads.AdMobValidator.validateAppId(com.example.domain.ads.GoogleTestAdIds.APP_ID)
        assertTrue(validApp.isValid)
        val swappedApp = com.example.domain.ads.AdMobValidator.validateAppId("ca-app-pub-3940256099942544/3347511713")
        assertTrue(!swappedApp.isValid)
        assertEquals(com.example.domain.ads.AdIdValidationStatus.WRONG_SEPARATOR_USE_TILDE, swappedApp.status)

        val validBanner = com.example.domain.ads.AdMobValidator.validateUnitId("ca-app-pub-5508872831954152/6177787619")
        assertTrue(validBanner.isValid)
        val swappedUnit = com.example.domain.ads.AdMobValidator.validateUnitId("ca-app-pub-5508872831954152~6177787619")
        assertTrue(!swappedUnit.isValid)
        assertEquals(com.example.domain.ads.AdIdValidationStatus.WRONG_SEPARATOR_USE_SLASH, swappedUnit.status)

        // Surface exclusion rules: never in Editor, PDF reader, or Biometric Lock
        assertTrue(!com.example.domain.ads.AdsManager.canShowAnyAdOnSurface("editor", hasOpenPdf = false, isLocked = false))
        assertTrue(!com.example.domain.ads.AdsManager.canShowAnyAdOnSurface("home", hasOpenPdf = true, isLocked = false))
        assertTrue(!com.example.domain.ads.AdsManager.canShowAnyAdOnSurface("export", hasOpenPdf = false, isLocked = true))
        assertTrue(com.example.domain.ads.AdsManager.canShowAnyAdOnSurface("home", hasOpenPdf = false, isLocked = false))

        // Interstitial frequency & cooldown rules
        val cfg = com.example.domain.ads.GlobalMonetizationConfig(
            adsEnabled = true,
            admobEnabled = true,
            interstitialEnabled = true,
            useTestAds = true,
            interstitialCooldownSec = 120,
            interstitialActionThreshold = 3,
        )
        assertTrue(
            !com.example.domain.ads.AdsManager.shouldTriggerInterstitial(
                config = cfg,
                route = "home",
                hasOpenPdf = false,
                isLocked = false,
                nowMs = 200_000L,
                lastShownMs = 0L,
                actionCount = 2,
            ),
        )
        assertTrue(
            !com.example.domain.ads.AdsManager.shouldTriggerInterstitial(
                config = cfg,
                route = "home",
                hasOpenPdf = false,
                isLocked = false,
                nowMs = 150_000L,
                lastShownMs = 100_000L,
                actionCount = 5,
            ),
        )
        assertTrue(
            com.example.domain.ads.AdsManager.shouldTriggerInterstitial(
                config = cfg,
                route = "export",
                hasOpenPdf = false,
                isLocked = false,
                nowMs = 250_000L,
                lastShownMs = 100_000L,
                actionCount = 3,
            ),
        )

        // WebAdHtmlInjector round-trip
        val baseHtml = "<!DOCTYPE html><html><head><title>App</title></head><body><h1>Hi</h1></body></html>"
        val injected = com.example.domain.ads.WebAdHtmlInjector.injectIntoHtml(
            baseHtml,
            com.example.domain.ads.WebAdProvider.ADSENSE,
            "<script async src=\"https://example.com/ad.js\"></script>",
        )
        assertTrue(injected.contains("WEBFORGE_WEB_AD_START"))
        assertTrue(injected.contains("https://example.com/ad.js"))
        val cleaned = com.example.domain.ads.WebAdHtmlInjector.removeInjectedWebAd(injected)
        assertTrue(!cleaned.contains("WEBFORGE_WEB_AD_START"))
        assertTrue(cleaned.contains("<h1>Hi</h1>"))
    }

    @Test
    fun `softDelete restore rename purge settingsPersistence and proToolkit work endToEnd`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.local.WebForgeDatabase::class.java,
        ).allowMainThreadQueries().build()
        try {
            val repo = com.example.data.repository.ProjectRepository(db.projectDao(), context)
            val id = repo.saveProject(
                id = 0L,
                name = "Original Name",
                htmlContent = "<!DOCTYPE html><html><body><p>Hello</p></body></html>",
                assets = emptyList(),
                config = AppExportConfig(appName = "Original Name"),
                publishedUrl = null,
                lastProvider = null,
                isFavorite = false,
            )
            repo.renameProject(id, "Renamed Site")
            assertEquals("Renamed Site", repo.allProjects.first().first { it.id == id }.name)

            repo.softDeleteProject(id)
            assertTrue(repo.allProjects.first().none { it.id == id })
            assertTrue(repo.trashedProjects.first().any { it.id == id && it.isDeleted })

            repo.restoreProject(id)
            assertTrue(repo.allProjects.first().any { it.id == id && !it.isDeleted })
            assertTrue(repo.trashedProjects.first().none { it.id == id })

            repo.softDeleteProject(id)
            repo.emptyTrash()
            assertTrue(repo.trashedProjects.first().isEmpty())
            assertTrue(repo.allProjects.first().isEmpty())
        } finally {
            db.close()
        }

        val settingsRepo = com.example.data.local.SettingsRepository(context)
        settingsRepo.setMonetizationConfig(
            com.example.domain.ads.GlobalMonetizationConfig(
                adsEnabled = true,
                admobAppId = "ca-app-pub-5508872831954152~7762330000",
                admobBannerId = "ca-app-pub-5508872831954152/6177787619",
                useTestAds = false,
                interstitialCooldownSec = 180,
                interstitialActionThreshold = 4,
            ),
        )
        settingsRepo.setBuildDefaults("com.custom.studio", "rtl")
        settingsRepo.setEnabledPlugins(setOf("smooth_scroll", "back_to_top"))

        val loaded = settingsRepo.settingsFlow.first()
        assertTrue(loaded.monetization.adsEnabled)
        assertEquals("ca-app-pub-5508872831954152/6177787619", loaded.monetization.admobBannerId)
        assertEquals(180, loaded.monetization.interstitialCooldownSec)
        assertEquals(4, loaded.monetization.interstitialActionThreshold)
        assertEquals("com.custom.studio", loaded.defaultPackagePrefix)
        assertEquals("rtl", loaded.defaultSiteDir)
        assertTrue("smooth_scroll" in loaded.enabledPlugins && "back_to_top" in loaded.enabledPlugins)

        // JSON / XML linting + ProToolkit
        val jsonIssues = com.example.domain.CodeLinterAndAudit.detectCodeIssues("{\"broken\": }", "config.json")
        assertTrue(jsonIssues.any { it.severity == "ERROR" })
        val xmlIssues = com.example.domain.CodeLinterAndAudit.detectCodeIssues("<root><child></root>", "layout.xml")
        assertTrue(xmlIssues.any { it.severity == "ERROR" })

        val htmlWithPlugins = com.example.domain.ProToolkit.applyPluginsToHtml(
            "<!DOCTYPE html><html><head></head><body><h1>Pro</h1></body></html>",
            setOf("smooth_scroll", "back_to_top", "reading_progress"),
            isRtl = true,
        )
        assertTrue(htmlWithPlugins.contains("scroll-behavior: smooth"))
        assertTrue(htmlWithPlugins.contains("wf-top-btn"))

        val fontCss = com.example.domain.ProToolkit.generateFontFaceCss(
            listOf(com.example.data.model.ProjectAsset("fonts/CairoCustom.ttf", "font/ttf", sizeBytes = 1024)),
        )
        assertTrue(fontCss.contains("@font-face") && fontCss.contains("CairoCustom"))

        // Exported Android Studio ZIP includes AdMob SDK when adsEnabled = true
        val adZip = ZipArchiveManager.buildAndroidWebViewProjectZip(
            context = context,
            projectName = "AdApp",
            html = "<!DOCTYPE html><html><body>Hi</body></html>",
            assets = emptyList(),
            config = AppExportConfig(
                appName = "AdApp",
                packageName = "com.test.adapp",
                ads = com.example.data.model.AppAdsConfig(
                    adsEnabled = true,
                    admobEnabled = true,
                    admobAppId = com.example.domain.ads.GoogleTestAdIds.APP_ID,
                    admobBannerId = com.example.domain.ads.GoogleTestAdIds.BANNER,
                    admobInterstitialId = com.example.domain.ads.GoogleTestAdIds.INTERSTITIAL,
                    bannerEnabled = true,
                    interstitialEnabled = true,
                ),
            ),
        )
        val zipEntries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(adZip)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && (entry.name.endsWith(".kts") || entry.name.endsWith(".xml") || entry.name.endsWith(".kt"))) {
                    zipEntries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        assertTrue(zipEntries["app/build.gradle.kts"]?.contains("play-services-ads") == true)
        assertTrue(zipEntries["app/src/main/AndroidManifest.xml"]?.contains("APPLICATION_ID") == true)
        val mainKt = zipEntries.entries.firstOrNull { it.key.endsWith("MainActivity.kt") }?.value.orEmpty()
        assertTrue(mainKt.contains("AdView") && mainKt.contains("InterstitialAd"))
    }

    @Test
    fun `webOfficePdfConverter visualBuilderCatalog and proToolkitAdditions work accurately`() {
        val htmlPdf = com.example.domain.pdf.WebOfficePdfConverter.convertHtmlToPdf(
            title = "تقرير المشروع",
            html = "<!DOCTYPE html><html><body><h1>مرحبا</h1><p>محتوى اختباري</p><ul><li>بند 1</li></ul></body></html>",
            isRtl = true,
        )
        assertTrue(htmlPdf.bytes.size > 100)
        assertTrue(htmlPdf.pageCount >= 1)
        assertTrue(String(htmlPdf.bytes.take(5).toByteArray(), Charsets.US_ASCII).startsWith("%PDF-"))

        val textPdf = com.example.domain.pdf.WebOfficePdfConverter.convertTextToPdf(
            title = "Manual",
            bodyText = "# Heading\n- Bullet item\nParagraph text",
            isRtl = false,
        )
        assertTrue(textPdf.bytes.size > 100)
        assertTrue(textPdf.pageCount >= 1)
        assertTrue(String(textPdf.bytes.take(5).toByteArray(), Charsets.US_ASCII).startsWith("%PDF-"))

        // 13 specialized builders + custom block assembler
        assertEquals(13, com.example.domain.VisualBuilderCatalog.specializedBuilders.size)
        com.example.domain.VisualBuilderCatalog.specializedBuilders.forEach { preset ->
            val rendered = preset.buildHtml("StudioApp", preset.accentHex, true)
            assertTrue("Preset ${preset.id} must produce valid HTML", rendered.contains("<html") && rendered.contains("StudioApp"))
        }
        val assembled = com.example.domain.VisualBuilderCatalog.assembleCustomBlocksHtml(
            projectTitle = "CustomApp",
            accentHex = "#5B3DF5",
            isRtl = false,
            blocks = listOf(
                com.example.domain.VisualBlockItem("1", com.example.domain.BuilderBlockKind.NAVBAR, "CustomApp", "", "Go"),
                com.example.domain.VisualBlockItem("2", com.example.domain.BuilderBlockKind.CRUD_LIST, "Tasks", "Manage", "Add"),
            ),
        )
        assertTrue(assembled.contains("CustomApp") && assembled.contains("vCrud1"))

        // ProToolkit toast_notify & lazy_images + CodeLinter ADD_LANG
        val pluginHtml = com.example.domain.ProToolkit.applyPluginsToHtml(
            html = "<!DOCTYPE html><html><head></head><body><img src=\"a.png\" alt=\"a\" /></body></html>",
            enabledIds = setOf("toast_notify", "lazy_images"),
            isRtl = false,
        )
        assertTrue(pluginHtml.contains("showToast") && pluginHtml.contains("loading=\"lazy\""))

        val fixedLang = com.example.domain.CodeLinterAndAudit.applyCodeFix(
            html = "<!DOCTYPE html><html><body><h1>مرحبا بكم</h1></body></html>",
            fixType = "ADD_LANG",
            appName = "TestApp",
        )
        assertTrue(fixedLang.contains("lang=\"ar\"") && fixedLang.contains("dir=\"rtl\""))
    }

    @Test
    fun `apkToHtmlEngine appLinkConverter developerToolbox and generatedAppBridge behave safely`() {
        // 1. Bundled web APK extracts index.html and detects Capacitor/Cordova/WebView
        val webApkBaos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(webApkBaos).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("AndroidManifest.xml"))
            zos.write("<manifest package=\"com.demo.cap\"><uses-permission android:name=\"android.permission.INTERNET\"/></manifest>".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(java.util.zip.ZipEntry("assets/capacitor.config.json"))
            zos.write("""{"appName":"CapDemo"}""".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(java.util.zip.ZipEntry("assets/www/index.html"))
            zos.write("<!DOCTYPE html><html><head><title>CapDemo</title></head><body><h1>Bundled Web App</h1></body></html>".toByteArray())
            zos.closeEntry()
        }
        val webResult = com.example.domain.converter.ApkToHtmlEngine.inspectApkBytes(
            apkBytes = webApkBaos.toByteArray(),
            fileName = "capdemo.apk",
            mode = com.example.domain.converter.ApkConversionMode.DIRECT_WEB_EXTRACTION,
            isRtl = false,
        ).getOrThrow()
        assertTrue(webResult.hasBundledWebAssets)
        assertTrue(webResult.framework.contains("Capacitor", ignoreCase = true))
        assertTrue(webResult.entryHtml.contains("Bundled Web App"))

        // 2. Native APK without assets/www produces honest UI reconstruction & detects Flutter
        val nativeApkBaos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(nativeApkBaos).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("AndroidManifest.xml"))
            zos.write("<manifest package=\"com.demo.flut\"><application android:label=\"FlutApp\"><activity android:name=\".MainActivity\"/></application></manifest>".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(java.util.zip.ZipEntry("lib/arm64-v8a/libflutter.so"))
            zos.write(byteArrayOf(0x7F, 0x45, 0x4C, 0x46))
            zos.closeEntry()
        }
        val nativeResult = com.example.domain.converter.ApkToHtmlEngine.inspectApkBytes(
            apkBytes = nativeApkBaos.toByteArray(),
            fileName = "flutapp.apk",
            mode = com.example.domain.converter.ApkConversionMode.UI_RECREATION,
            isRtl = false,
        ).getOrThrow()
        assertTrue(!nativeResult.hasBundledWebAssets)
        assertTrue(nativeResult.framework.contains("Flutter", ignoreCase = true))
        assertTrue(nativeResult.entryHtml.contains("<html"))

        // 3. Zip Slip traversal in APK fails with SecurityException
        val maliciousBaos = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(maliciousBaos).use { zos ->
            zos.putNextEntry(java.util.zip.ZipEntry("../../evil.sh"))
            zos.write("rm -rf".toByteArray())
            zos.closeEntry()
        }
        val zipSlipRes = com.example.domain.converter.ApkToHtmlEngine.inspectApkBytes(
            apkBytes = maliciousBaos.toByteArray(),
            fileName = "evil.apk",
            mode = com.example.domain.converter.ApkConversionMode.DIRECT_WEB_EXTRACTION,
            isRtl = false,
        )
        assertTrue(zipSlipRes.isFailure)
        assertTrue(zipSlipRes.exceptionOrNull() is SecurityException)

        // 4. AppLinkConverter classification, metadata parsing & showcase build
        assertEquals(
            com.example.domain.converter.AppLinkKind.GOOGLE_PLAY,
            com.example.domain.converter.AppLinkConverter.classifyUrl("https://play.google.com/store/apps/details?id=com.whatsapp"),
        )
        assertEquals(
            com.example.domain.converter.AppLinkKind.DIRECT_APK,
            com.example.domain.converter.AppLinkConverter.classifyUrl("https://cdn.example.com/builds/app-release.apk"),
        )
        assertEquals(
            com.example.domain.converter.AppLinkKind.PUBLIC_WEB_APP,
            com.example.domain.converter.AppLinkConverter.classifyUrl("https://example.org/webapp"),
        )
        val listingMeta = com.example.domain.converter.AppLinkConverter.parseHtmlListingMetadata(
            originalUrl = "https://play.google.com/store/apps/details?id=com.example.demo",
            normalizedUrl = "https://play.google.com/store/apps/details?id=com.example.demo",
            kind = com.example.domain.converter.AppLinkKind.GOOGLE_PLAY,
            packageId = "com.example.demo",
            html = """<html><head><meta property="og:title" content="Demo Store App - Apps on Google Play"/><meta property="og:description" content="Fast mobile utility"/></head></html>""",
            isRtl = false,
        )
        assertEquals("Demo Store App", listingMeta.appName)
        assertTrue(listingMeta.requiresLocalApkForCodeInspection)
        val showcaseHtml = com.example.domain.converter.AppLinkConverter.buildShowcaseWebsiteHtml(listingMeta, isRtl = false)
        assertTrue(showcaseHtml.contains("Demo Store App") && showcaseHtml.contains("com.example.demo"))

        // 5. DeveloperToolbox helpers
        val validJson = com.example.domain.DeveloperToolbox.formatAndValidate("""{"a":1}""", "json")
        assertTrue(validJson.isValid && validJson.output.contains("\"a\": 1"))
        val badJson = com.example.domain.DeveloperToolbox.formatAndValidate("""{"a":}""", "json")
        assertTrue(!badJson.isValid)
        val encoded = com.example.domain.DeveloperToolbox.base64Encode("WebForge Studio")
        assertEquals("WebForge Studio", com.example.domain.DeveloperToolbox.base64Decode(encoded).getOrNull())
        val hashes = com.example.domain.DeveloperToolbox.computeHashes("hello")
        assertEquals("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824", hashes["SHA-256"])
        val qrSvg = com.example.domain.DeveloperToolbox.generateQrSvg("https://webforge.app")
        assertTrue(qrSvg.startsWith("<svg") && qrSvg.contains("<path"))
        val rxRes = com.example.domain.DeveloperToolbox.testRegex("""\d+""", ignoreCase = false, multiline = false, sample = "v12 build 45")
        assertTrue(rxRes.isValid && rxRes.matches.size == 2)
        val mdHtml = com.example.domain.DeveloperToolbox.markdownToHtml("# Title\n**Bold** item")
        assertTrue(mdHtml.contains("<h1>Title</h1>") && mdHtml.contains("<strong>Bold</strong>"))
        val (_, robots, sitemap) = com.example.domain.DeveloperToolbox.generateSeoRobotsAndSitemap(
            siteTitle = "WebForge",
            description = "Studio",
            baseUrl = "https://webforge.app",
            allowCrawling = true,
            extraPaths = listOf("about"),
        )
        assertTrue(robots.contains("Sitemap: https://webforge.app/sitemap.xml") && sitemap.contains("https://webforge.app/about"))

        // 6. Generated app runtime bridge for Biometric (pages) + WebOffice PDF
        val rawPage = "<!DOCTYPE html><html><head></head><body><h1>Secure</h1></body></html>"
        val guarded = OnDeviceApkBuilder.prepareApkEntryHtml(
            projectName = "SecureApp",
            html = rawPage,
            config = AppExportConfig(
                appName = "SecureApp",
                webToApp = com.example.data.model.WebToAppExtrasConfig(
                    biometricLockEnabled = true,
                    biometricTriggerMode = "pages",
                    biometricProtectedPages = listOf("#vault"),
                    webOfficePdfEnabled = true,
                ),
            ),
        )
        assertTrue(guarded.contains("wf-biometric-page-guard") && guarded.contains("wf-weboffice-pdf-bar"))

        // Default config preserves exact user HTML without unrequested injection
        val cleanDefault = OnDeviceApkBuilder.prepareApkEntryHtml(
            projectName = "PlainApp",
            html = rawPage,
            config = AppExportConfig(appName = "PlainApp"),
        )
        assertEquals(rawPage, cleanDefault)
    }
}
