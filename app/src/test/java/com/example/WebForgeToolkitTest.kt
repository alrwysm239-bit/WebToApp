package com.example

import com.example.data.model.AppExportConfig
import com.example.data.model.AppOrientation
import com.example.data.model.DiffType
import com.example.data.model.ProjectAsset
import com.example.domain.CodeLinterAndAudit
import com.example.domain.ExportIntegrityVerifier
import com.example.domain.HtmlToolkit
import com.example.domain.QrCodeGenerator
import com.example.domain.TemplateCatalog
import com.example.domain.ZipArchiveManager
import com.example.domain.apk.OnDeviceApkBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebForgeToolkitTest {

    @Test
    fun `formatHtml formats nested tags with indentation`() {
        val raw = "<div><h1>Hello</h1><p>World</p></div>"
        val formatted = HtmlToolkit.formatHtml(raw)
        assertTrue(formatted.contains("  <h1>"))
        assertTrue(formatted.contains("  <p>"))
    }

    @Test
    fun `minifyHtml reduces size and strips comments`() {
        val raw = """
            <!-- comment -->
            <html>
              <head>
                <style>
                  body { color: red;  margin: 0; }
                </style>
              </head>
              <body>   <h1> Hi </h1>   </body>
            </html>
        """.trimIndent()
        val result = HtmlToolkit.minifyHtml(raw)
        assertTrue(result.minifiedBytes < result.originalBytes)
        assertTrue(!result.code.contains("<!-- comment -->"))
        assertTrue(result.code.contains("body{color:red;margin:0}"))
    }

    @Test
    fun `fixRelativeLinks normalizes dot-slash and parent paths`() {
        val raw = """<link rel="stylesheet" href="./css/style.css"><img src="../assets/logo.png">"""
        val (fixed, count) = HtmlToolkit.fixRelativeLinks(raw, listOf("css/style.css", "assets/logo.png"))
        assertEquals(2, count)
        assertTrue(fixed.contains("""href="css/style.css""""))
        assertTrue(fixed.contains("""src="assets/logo.png""""))
    }

    @Test
    fun `injectViewportSeoAndIcon adds missing meta tags`() {
        val raw = "<html><head></head><body><h1>Test</h1></body></html>"
        val enhanced = HtmlToolkit.injectViewportSeoAndIcon(
            rawHtml = raw,
            title = "My Site",
            description = "Site Desc",
            themeColorHex = "#5B3DF5",
            hasFavicon = true,
        )
        assertTrue(enhanced.contains("name=\"viewport\""))
        assertTrue(enhanced.contains("<title>My Site</title>"))
        assertTrue(enhanced.contains("name=\"description\""))
        assertTrue(enhanced.contains("rel=\"icon\""))
    }

    @Test
    fun `qrCodeGenerator produces valid square matrix`() {
        val matrix = QrCodeGenerator.encodeMatrix("https://webforge.app")
        assertTrue(matrix.size >= 21)
        assertEquals(matrix.size * matrix.size, matrix.bits.size)
    }

    @Test
    fun `buildPwaManifest includes app name color and orientation`() {
        val manifest = ZipArchiveManager.buildPwaManifest(
            config = AppExportConfig(
                appName = "ForgeApp",
                themeColorHex = "#00C6FF",
                orientation = AppOrientation.PORTRAIT,
            ),
            projectName = "ForgeApp",
        )
        assertTrue(manifest.contains("\"name\": \"ForgeApp\""))
        assertTrue(manifest.contains("\"theme_color\": \"#00C6FF\""))
        assertTrue(manifest.contains("\"orientation\": \"portrait\""))
    }

    @Test
    fun `templateCatalog contains at least 20 templates`() {
        assertTrue(TemplateCatalog.allTemplates.size >= 20)
        assertTrue(TemplateCatalog.allTemplates.all { it.html.contains("<html", ignoreCase = true) })
    }

    @Test
    fun `emmet expansion builds nested html and repeated items`() {
        val card = CodeLinterAndAudit.expandEmmet("div.card>h2+p")
        assertTrue(card.contains("<div class=\"card\">"))
        assertTrue(card.contains("<h2></h2>"))
        val list = CodeLinterAndAudit.expandEmmet("ul>li*3")
        assertTrue(list.contains("<ul>"))
        assertEquals(3, Regex("<li>").findAll(list).count())
    }

    @Test
    fun `lint and audit detect and fix issues cleanly`() {
        val broken = "<html><body><img src=\"http://cdn.site/pic.png\"></body></html>"
        val issues = CodeLinterAndAudit.detectCodeIssues(broken)
        assertTrue(issues.any { it.fixType == "ADD_ALT" })
        assertTrue(issues.any { it.fixType == "UPGRADE_HTTPS" })

        val fixedHttps = CodeLinterAndAudit.applyCodeFix(broken, "UPGRADE_HTTPS", "App")
        assertTrue(fixedHttps.contains("https://cdn.site/pic.png"))

        val report = CodeLinterAndAudit.auditWebsite(broken, emptyList())
        assertTrue(report.overallScore in 0..100)
        assertEquals(6, report.findings.size)
    }

    @Test
    fun `single self contained html inlines css and js assets`() {
        val html = """<html><head><link rel="stylesheet" href="app.css"></head><body><script src="app.js"></script></body></html>"""
        val assets = listOf(
            ProjectAsset(path = "app.css", mimeType = "text/css", textContent = "body{color:#fff}", sizeBytes = 15),
            ProjectAsset(path = "app.js", mimeType = "application/javascript", textContent = "console.log(1);", sizeBytes = 15),
        )
        val bundled = CodeLinterAndAudit.bundleSingleSelfContainedHtml(html, assets)
        assertTrue(bundled.contains("<style>\nbody{color:#fff}\n</style>"))
        assertTrue(bundled.contains("<script>\nconsole.log(1);\n</script>"))
    }

    @Test
    fun `computeLineDiff marks added and removed lines`() {
        val diff = CodeLinterAndAudit.computeLineDiff("<h1>Old</h1>\n<p>Keep</p>", "<h1>New</h1>\n<p>Keep</p>")
        assertTrue(diff.any { it.type == DiffType.REMOVED && it.text.contains("Old") })
        assertTrue(diff.any { it.type == DiffType.ADDED && it.text.contains("New") })
        assertTrue(diff.any { it.type == DiffType.UNCHANGED && it.text.contains("Keep") })
    }

    @Test
    fun `freeInstantHostingProvider is first and resolves without token`() {
        assertEquals(
            com.example.data.model.HostingProvider.FREE_INSTANT,
            com.example.data.model.HostingProvider.entries.first(),
        )
        assertEquals(
            com.example.data.model.HostingProvider.FREE_INSTANT,
            com.example.data.model.HostingProvider.fromKey("free_instant"),
        )
    }

    @Test
    fun `effectiveEntryHtml falls back to html asset when entry is starter or blank`() {
        val assetHtml = ProjectAsset(
            path = "index (1).html",
            mimeType = "text/html",
            textContent = "<!DOCTYPE html><html><title>Wahg TV</title><body>Custom App</body></html>",
            sizeBytes = 75,
        )
        val stateWithStarter = com.example.ui.WebForgeUiState(
            htmlContent = HtmlToolkit.defaultStarterHtml(isArabic = true),
            assets = listOf(assetHtml),
        )
        assertEquals(assetHtml.textContent, stateWithStarter.effectiveEntryHtml)

        val customEntry = "<html><body>Edited Entry</body></html>"
        val stateWithCustom = com.example.ui.WebForgeUiState(
            htmlContent = customEntry,
            assets = listOf(assetHtml),
        )
        assertEquals(customEntry, stateWithCustom.effectiveEntryHtml)
    }

    @Test
    fun `extractNameByPriority respects manifest application-name og-site-name title h1 filename`() {
        val htmlFull = """
            <html><head>
              <meta name="application-name" content="AppMetaName">
              <meta property="og:site_name" content="OgSiteName">
              <title>PageTitleName</title>
            </head><body><h1>HeadingName</h1></body></html>
        """.trimIndent()
        val manifestAsset = ProjectAsset(
            path = "manifest.json",
            mimeType = "application/json",
            textContent = """{"short_name":"ShortManifest","name":"ManifestWinner"}""",
            sizeBytes = 50,
        )
        assertEquals("ManifestWinner", HtmlToolkit.extractNameByPriority(htmlFull, listOf(manifestAsset), "file_fallback.html"))
        assertEquals("AppMetaName", HtmlToolkit.extractNameByPriority(htmlFull, emptyList(), "file_fallback.html"))

        val noAppMeta = htmlFull.replace("""<meta name="application-name" content="AppMetaName">""", "")
        assertEquals("OgSiteName", HtmlToolkit.extractNameByPriority(noAppMeta, emptyList(), "file_fallback.html"))

        val noOg = noAppMeta.replace("""<meta property="og:site_name" content="OgSiteName">""", "")
        assertEquals("PageTitleName", HtmlToolkit.extractNameByPriority(noOg, emptyList(), "file_fallback.html"))

        val noTitle = noOg.replace("""<title>PageTitleName</title>""", "")
        assertEquals("HeadingName", HtmlToolkit.extractNameByPriority(noTitle, emptyList(), "file_fallback.html"))

        val noH1 = noTitle.replace("""<h1>HeadingName</h1>""", "")
        assertEquals("file fallback", HtmlToolkit.extractNameByPriority(noH1, emptyList(), "file_fallback.html"))
    }

    @Test
    fun `extractExistingPackageName reads AndroidManifest buildGradle and capacitorConfig`() {
        val manifest = ProjectAsset("AndroidManifest.xml", "text/xml", textContent = """<manifest package="com.studio.existingapp">""")
        assertEquals("com.studio.existingapp", HtmlToolkit.extractExistingPackageName(listOf(manifest)))

        val gradle = ProjectAsset("app/build.gradle.kts", "text/plain", textContent = """defaultConfig { applicationId = "com.dev.shopapp" }""")
        assertEquals("com.dev.shopapp", HtmlToolkit.extractExistingPackageName(listOf(gradle)))

        val cap = ProjectAsset("capacitor.config.json", "application/json", textContent = """{"appId":"io.ionic.starter","appName":"CapApp"}""")
        assertEquals("io.ionic.starter", HtmlToolkit.extractExistingPackageName(listOf(cap)))
    }

    @Test
    fun `generateAutoPackageName handles Arabic transliteration and validatePackageName rejects reserved words`() {
        val pkg = HtmlToolkit.generateAutoPackageName("متجر الأمل", developerSegment = "class", addRandomSuffix = true)
        assertEquals(null, HtmlToolkit.validatePackageName(pkg, isRtl = false))
        assertTrue(pkg.startsWith("com."))
        assertTrue(!pkg.split('.').any { it == "class" })

        assertTrue(HtmlToolkit.validatePackageName("com.mydev.new", isRtl = true) != null)
        assertTrue(HtmlToolkit.validatePackageName("com.MyDev.app", isRtl = false) != null)
        assertTrue(HtmlToolkit.validatePackageName("single", isRtl = false) != null)
        assertEquals(null, HtmlToolkit.validatePackageName("com.webforge.valid_app2", isRtl = false))
    }

    @Test
    fun `buildTenFreeDomains spans 5 platforms and applyFullWebsiteSettingsToHtml injects all metadata`() {
        val domains = HtmlToolkit.buildTenFreeDomains("wahg-tv")
        assertEquals(10, domains.size)
        assertTrue(domains.any { it.endsWith(".pages.dev") })
        assertTrue(domains.any { it.endsWith(".netlify.app") })
        assertTrue(domains.any { it.endsWith(".vercel.app") })
        assertTrue(domains.any { it.endsWith(".web.app") })
        assertTrue(domains.any { it.endsWith(".github.io") })

        val updated = HtmlToolkit.applyFullWebsiteSettingsToHtml(
            rawHtml = "<html><head></head><body>Hi</body></html>",
            title = "وهج",
            siteUrlOrDomain = "wahg.pages.dev",
            description = "بث مباشر",
            shareImageUrl = "https://wahg.pages.dev/og.png",
            lang = "ar",
            dir = "rtl",
            faviconHref = "favicon.png",
            themeColorHex = "#34E0A1",
        )
        assertTrue(updated.contains("""lang="ar""""))
        assertTrue(updated.contains("""dir="rtl""""))
        assertTrue(updated.contains("<title>وهج</title>"))
        assertTrue(updated.contains("""name="description" content="بث مباشر""""))
        assertTrue(updated.contains("""property="og:image" content="https://wahg.pages.dev/og.png""""))
        assertTrue(updated.contains("""href="favicon.png""""))
        assertTrue(updated.contains("""content="#34E0A1""""))
    }

    @Test
    fun `exportIntegrityVerifier and entry html preparation preserve user code without starter fallback`() {
        val customHtml = "<!DOCTYPE html><html><head><title>Custom User App</title></head><body><main>Real Content</main></body></html>"
        val cfg = AppExportConfig(appName = "Custom User App", packageName = "com.example.customapp")
        val preparedApk = OnDeviceApkBuilder.prepareApkEntryHtml("Custom User App", customHtml, cfg)
        val preparedWeb = ZipArchiveManager.prepareWebsiteEntryHtml("Custom User App", customHtml, cfg, includePwa = false)
        assertEquals(customHtml, preparedApk)
        assertTrue(preparedWeb.contains("<main>Real Content</main>"))

        var threwOnBlank = false
        try {
            OnDeviceApkBuilder.prepareApkEntryHtml("Empty", "   ", cfg)
        } catch (_: IllegalArgumentException) {
            threwOnBlank = true
        }
        assertTrue("Blank HTML must be rejected before APK build", threwOnBlank)

        val expectedSha = ExportIntegrityVerifier.sha256Hex(preparedApk)
        val zipBytes = ZipArchiveManager.zipFileMap(
            mapOf("assets/www/index.html" to preparedApk.toByteArray(Charsets.UTF_8)),
        )
        val verified = ExportIntegrityVerifier.verifyArchiveEntrySha256(
            archiveBytes = zipBytes,
            entryPath = "assets/www/index.html",
            expectedHtml = preparedApk,
            label = "APK Test",
        )
        assertTrue(verified.isSuccess)
        assertEquals(expectedSha, verified.getOrNull())

        val mismatched = ExportIntegrityVerifier.verifyArchiveEntrySha256(
            archiveBytes = zipBytes,
            entryPath = "assets/www/index.html",
            expectedHtml = "<html><body>Starter Template</body></html>",
            label = "APK Test",
        )
        assertTrue("SHA-256 mismatch must fail export verification", mismatched.isFailure)
    }

    @Test
    fun `templateCatalog has 30 distinct templates`() {
        assertTrue(TemplateCatalog.allTemplates.size >= 30)
        assertEquals(TemplateCatalog.allTemplates.size, TemplateCatalog.allTemplates.map { it.id }.toSet().size)
        assertTrue(TemplateCatalog.allTemplates.all { it.html.contains("<html", ignoreCase = true) && it.titleEn.isNotBlank() })
    }

    @Test
    fun `exportReadinessChecker detects issues and reports pass metrics`() {
        val badCfg = AppExportConfig(appName = "WebForge", packageName = "InvalidPkg", versionCode = 0, versionName = "")
        val badReport = com.example.domain.ExportReadinessChecker.evaluate(
            projectName = "WebForge",
            html = "<div>No viewport or title <img src=\"http://cdn.site/a.png\"></div>",
            assets = emptyList(),
            config = badCfg,
            keystoreInfo = com.example.domain.apk.CustomKeystoreManager.SavedKeystoreInfo(),
        )
        assertTrue(badReport.failCount >= 2)
        assertTrue(badReport.warnCount >= 2)
        assertTrue(!badReport.isReadyForStore)

        val goodCfg = AppExportConfig(appName = "ShopPulse", packageName = "com.shop.pulse", customIconBase64 = "abc")
        val goodReport = com.example.domain.ExportReadinessChecker.evaluate(
            projectName = "ShopPulse",
            html = "<html><head><meta name=\"viewport\" content=\"width=device-width\"><title>ShopPulse</title></head><body>Hi</body></html>",
            assets = emptyList(),
            config = goodCfg,
            keystoreInfo = com.example.domain.apk.CustomKeystoreManager.SavedKeystoreInfo(
                hasCustomKeystore = true,
                useCustomSigning = true,
                alias = "release",
                sha1 = "AA:BB",
            ),
        )
        assertEquals(0, goodReport.failCount)
        assertEquals(0, goodReport.warnCount)
        assertTrue(goodReport.isReadyForStore)
    }

    @Test
    fun `multiFileSearchReplace folding and deterministicAuditFixes preserve code structure`() {
        val assets = listOf(
            ProjectAsset("styles/app.css", "text/css", textContent = ".hero { color: #111; } .btn { color: #111; }", sizeBytes = 42),
        )
        val matches = CodeLinterAndAudit.searchAcrossFiles(
            entryHtml = "<html><head><style>.x{color:#111;}</style></head><body><script>const a = '#111';</script></body></html>",
            assets = assets,
            query = "#111",
            ignoreCase = true,
        )
        assertEquals(4, matches.size)

        val (newHtml, newAssets, replacedCount) = CodeLinterAndAudit.replaceAcrossFiles(
            entryHtml = "<html><head><style>.x{color:#111;}</style></head><body><script>const a = '#111';</script></body></html>",
            assets = assets,
            find = "#111",
            replace = "#5B3DF5",
            ignoreCase = true,
        )
        assertEquals(4, replacedCount)
        assertTrue(newHtml.contains("#5B3DF5"))
        assertTrue(newAssets.first().textContent!!.contains("#5B3DF5"))

        val sampleCode = "<head>\n  <meta charset=\"utf-8\">\n  <title>Test</title>\n</head>\n<main>\n  <h1>Hi</h1>\n</main>"
        val blocks = CodeLinterAndAudit.extractCodeBlocks(sampleCode)
        assertTrue(blocks.any { it.label.startsWith("<head>") })
        assertTrue(blocks.any { it.label.startsWith("<main>") })

        val headBlock = blocks.first { it.label.startsWith("<head>") }
        val folded = CodeLinterAndAudit.applyFolding(sampleCode, blocks, setOf(headBlock.id))
        assertTrue(folded.displayText.contains("FOLDED:${headBlock.id}"))
        val editedDisplay = folded.displayText.replace("<h1>Hi</h1>", "<h1>Edited</h1>")
        val restored = CodeLinterAndAudit.restoreFoldedText(editedDisplay, folded.markerToOriginal)
        assertTrue(restored.contains("<title>Test</title>"))
        assertTrue(restored.contains("<h1>Edited</h1>"))

        val fixedHtml = CodeLinterAndAudit.applyAllDeterministicAuditFixes(
            rawHtml = "<body><img src=\"http://ex.com/a.png\"><script src=\"http://ex.com/a.js\"></script></body>",
            appName = "AuditTest",
            seoDescription = "Desc",
            themeColorHex = "#5B3DF5",
        )
        assertTrue(fixedHtml.contains("https://ex.com/a.png"))
        assertTrue(fixedHtml.contains("alt=\""))
        assertTrue(fixedHtml.contains("viewport"))
    }

    @Test
    fun `unusedAssetDetection multiProjectBackupZip and sharePayloadRoundTrip work properly`() {
        val html = """<html><link href="styles/main.css"><body><img src="images/logo.png"></body></html>"""
        val assets = listOf(
            ProjectAsset("styles/main.css", "text/css", textContent = "body{background:url('../fonts/inter.woff2')}"),
            ProjectAsset("images/logo.png", "image/png", base64Content = "AAAA"),
            ProjectAsset("fonts/inter.woff2", "font/woff2", base64Content = "BBBB"),
            ProjectAsset("images/orphan.png", "image/png", base64Content = "CCCC"),
        )
        val unused = ZipArchiveManager.findUnusedAssetPaths(html, assets)
        assertEquals(setOf("images/orphan.png"), unused)

        val (rewrittenHtml, _) = ZipArchiveManager.rewriteAssetPathReferences(
            entryHtml = html,
            assets = assets,
            oldPath = "images/logo.png",
            newPath = "images/logo.webp",
        )
        assertTrue(rewrittenHtml.contains("images/logo.webp"))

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
            assets = listOf(ProjectAsset("app.js", "application/javascript", textContent = "console.log(1)")),
            assetsJson = "[]",
            appConfigJson = "{}",
        )
        val parsedShare = ZipArchiveManager.parseBackupOrProjectZip(shareZip)
        assertEquals(1, parsedShare.size)
        assertEquals("Beta", parsedShare[0].name)
        assertTrue(parsedShare[0].assets.any { it.path == "app.js" })

        val payload = ZipArchiveManager.encodeProjectSharePayload("Gamma", "<h1>Gamma</h1>", "{}")
        val decoded = ZipArchiveManager.decodeProjectSharePayload(payload)
        assertEquals("Gamma", decoded?.name)
        assertEquals("<h1>Gamma</h1>", decoded?.htmlContent)
    }
}
