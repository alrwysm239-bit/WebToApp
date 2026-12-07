package com.example

import com.example.domain.converter.AdvancedWebScraper
import com.example.domain.converter.AndroidBinaryResParser
import com.example.domain.converter.ApkConversionMode
import com.example.domain.converter.ApkErrorKind
import com.example.domain.converter.ApkInspectException
import com.example.domain.converter.ApkToHtmlEngine
import com.example.domain.converter.AppImportTier
import com.example.domain.converter.AppLinkConverter
import com.example.domain.converter.AxmlAttrValue
import com.example.domain.converter.AxmlNode
import com.example.domain.converter.ParsedResourceTable
import com.example.domain.converter.RobotsRuleSet
import java.io.File
import java.io.FileOutputStream
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.net.ssl.SSLHandshakeException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppImportAndLinkConverterTest {

    @Test
    fun urlValidationRequiresHttpOrHttpsWithHost() {
        assertTrue(AppLinkConverter.isValidHttpUrl("https://example.com"))
        assertTrue(AppLinkConverter.isValidHttpUrl("  http://play.google.com/store/apps/details?id=com.foo  "))
        assertTrue(AppLinkConverter.isValidHttpUrl("http://localhost:8080/app"))

        assertFalse(AppLinkConverter.isValidHttpUrl(""))
        assertFalse(AppLinkConverter.isValidHttpUrl("   "))
        assertFalse(AppLinkConverter.isValidHttpUrl("example.com"))
        assertFalse(AppLinkConverter.isValidHttpUrl("ftp://example.com/file.apk"))
        assertFalse(AppLinkConverter.isValidHttpUrl("https://"))
        assertFalse(AppLinkConverter.isValidHttpUrl("http://nodot"))
    }

    @Test
    fun networkErrorsAndHttpStatusesProduceClearDiagnostics() {
        val dnsErr = AppLinkConverter.classifyNetworkThrowable(UnknownHostException("no host"), "https://x.test", isRtl = true)
        assertTrue(dnsErr.message.contains("DNS"))
        assertTrue(dnsErr.technicalDetails.contains("UnknownHostException"))

        val sslErr = AppLinkConverter.classifyNetworkThrowable(SSLHandshakeException("cert"), "https://x.test", isRtl = true)
        assertTrue(sslErr.message.contains("SSL"))

        val timeoutErr = AppLinkConverter.classifyNetworkThrowable(SocketTimeoutException("timed out"), "https://x.test", isRtl = true)
        assertTrue(timeoutErr.message.contains("Timeout") || timeoutErr.message.contains("مهلة"))

        val e403 = AppLinkConverter.buildHttpStatusException(403, "Forbidden", "https://x.test", isRtl = true)
        assertEquals(403, e403.httpStatusCode)
        assertTrue(e403.message.contains("403"))

        val e429 = AppLinkConverter.buildHttpStatusException(429, "Too Many", "https://x.test", isRtl = false)
        assertEquals(429, e429.httpStatusCode)
        assertTrue(e429.message.contains("429"))
    }

    @Test
    fun robotsRulesAndCssUrlRewritingWorkCorrectly() {
        val rules = RobotsRuleSet.parse(
            """
            User-agent: *
            Disallow: /private/
            Allow: /private/public-page
            """.trimIndent(),
        )
        assertTrue(rules.isPathAllowed("/index.html"))
        assertFalse(rules.isPathAllowed("/private/secret"))
        assertTrue(rules.isPathAllowed("/private/public-page"))

        val rewrittenCss = AdvancedWebScraper.rewriteCssAssetUrls(
            css = "body { background-image: url('/img/hero.png'); }",
            urlToRelPath = mapOf("https://example.com/img/hero.png" to "assets/hero.png"),
        )
        assertTrue(rewrittenCss.contains("../assets/hero.png"))
    }

    @Test
    fun vectorDrawableConvertsToSvgAndMultiScreenUiReconstructs() {
        val resTable = ParsedResourceTable(
            stringsById = mapOf(0x7f010001 to "Welcome Home"),
            colorsById = mapOf(0x7f020001 to "#5B3DF5"),
        )
        val vectorNode = AxmlNode(
            tag = "vector",
            attributes = mapOf(
                "viewportWidth" to AxmlAttrValue("viewportWidth", 0, "24", 0x03, 0),
                "viewportHeight" to AxmlAttrValue("viewportHeight", 0, "24", 0x03, 0),
            ),
            children = listOf(
                AxmlNode(
                    tag = "path",
                    attributes = mapOf(
                        "pathData" to AxmlAttrValue("pathData", 0, "M10 10 H 90 V 90 Z", 0x03, 0),
                        "fillColor" to AxmlAttrValue("fillColor", 0, "", 0x01, 0x7f020001),
                    ),
                ),
            ),
        )
        val svg = AndroidBinaryResParser.vectorDrawableToSvg(vectorNode, resTable)
        assertNotNull(svg)
        assertTrue(svg!!.contains("<svg"))
        assertTrue(svg.contains("fill=\"#5B3DF5\""))

        val layoutNode = AxmlNode(
            tag = "LinearLayout",
            attributes = mapOf("orientation" to AxmlAttrValue("orientation", 0, "vertical", 0x03, 0)),
            children = listOf(
                AxmlNode(
                    tag = "TextView",
                    attributes = mapOf("text" to AxmlAttrValue("text", 0, "", 0x01, 0x7f010001)),
                ),
                AxmlNode(
                    tag = "Button",
                    attributes = mapOf("text" to AxmlAttrValue("text", 0, "Continue", 0x03, 0)),
                ),
            ),
        )
        val output = AndroidBinaryResParser.reconstructMultiScreenUi(
            appName = "SampleApp",
            packageName = "com.example.sample",
            versionName = "1.2",
            versionCode = 2,
            framework = "Android Native (XML Layouts + Resources)",
            permissions = listOf("android.permission.INTERNET"),
            activities = listOf("com.example.sample.MainActivity"),
            iconBase64 = null,
            layouts = listOf("activity_main" to layoutNode),
            resTable = resTable,
            mediaAssetPaths = emptyList(),
            svgAssetPaths = listOf("icons/ic_logo.svg"),
            fontAssetPaths = emptyList(),
            isRtl = false,
        )
        assertEquals(1, output.screensCount)
        assertTrue(output.assets.any { it.path == "styles/reconstructed_ui.css" })
        assertTrue(output.assets.any { it.path == "screens/activity-main.html" })
        assertTrue(output.assets.any { it.path == "resources/strings_arsc.json" })
        val screenHtml = output.assets.first { it.path == "screens/activity-main.html" }.textContent!!
        assertTrue(screenHtml.contains("Welcome Home"))
        assertTrue(screenHtml.contains("Continue"))
    }

    @Test
    fun apkEngineDetectsCorruptArchiveTier1AndTier3() {
        val corruptFile = File.createTempFile("corrupt_", ".apk")
        try {
            corruptFile.writeText("NOT_A_ZIP_ARCHIVE")
            val res = ApkToHtmlEngine.inspectApkFile(null, corruptFile, "corrupt.apk", ApkConversionMode.UI_RECREATION, isRtl = true)
            assertTrue(res.isFailure)
            val err = res.exceptionOrNull() as? ApkInspectException
            assertEquals(ApkErrorKind.CORRUPT_ARCHIVE, err?.kind)
        } finally {
            corruptFile.delete()
        }

        val webApk = File.createTempFile("web_", ".apk")
        try {
            ZipOutputStream(FileOutputStream(webApk)).use { zos ->
                zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                zos.write("<manifest package=\"com.web.app\"/>".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("assets/www/index.html"))
                zos.write("<html><body><h1>Bundled WebApp</h1></body></html>".toByteArray())
                zos.closeEntry()
            }
            val res = ApkToHtmlEngine.inspectApkFile(null, webApk, "web.apk", ApkConversionMode.DIRECT_WEB_EXTRACTION, isRtl = false)
            assertTrue(res.isSuccess)
            val inspected = res.getOrThrow()
            assertEquals(AppImportTier.TIER_1_WEB, inspected.importTier)
            assertTrue(inspected.entryHtml.contains("Bundled WebApp"))
        } finally {
            webApk.delete()
        }

        val flutterApk = File.createTempFile("flutter_", ".apk")
        try {
            ZipOutputStream(FileOutputStream(flutterApk)).use { zos ->
                zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                zos.write("<manifest package=\"com.flutter.app\"/>".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("assets/flutter_assets/AssetManifest.json"))
                zos.write("{}".toByteArray())
                zos.closeEntry()
            }
            val res = ApkToHtmlEngine.inspectApkFile(null, flutterApk, "flutter.apk", ApkConversionMode.UI_RECREATION, isRtl = false)
            assertTrue(res.isSuccess)
            val inspected = res.getOrThrow()
            assertEquals(AppImportTier.TIER_3_AI_SCREENSHOTS, inspected.importTier)
        } finally {
            flutterApk.delete()
        }
    }
}
