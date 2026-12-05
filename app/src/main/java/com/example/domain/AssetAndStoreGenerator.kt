package com.example.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import com.example.ai.StoreDescriptionsResult
import com.example.data.model.AppExportConfig
import com.example.data.model.ProjectAsset
import java.io.ByteArrayOutputStream

data class WebPConversionResult(
    val fileName: String,
    val originalBytes: Int,
    val compressedBytes: Int,
    val webpData: ByteArray,
)

object AssetAndStoreGenerator {

    fun compressImageToWebP(
        context: Context,
        uri: Uri,
        quality: Int = 80,
    ): WebPConversionResult {
        val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read image")
        val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size)
            ?: error("Invalid image format")
        val out = ByteArrayOutputStream()
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        bmp.compress(format, quality.coerceIn(10, 100), out)
        val compressed = out.toByteArray()
        return WebPConversionResult(
            fileName = "optimized_${System.currentTimeMillis() % 10000}.webp",
            originalBytes = raw.size,
            compressedBytes = compressed.size,
            webpData = compressed,
        )
    }

    fun generateIconAndSplashPackZip(
        context: Context,
        config: AppExportConfig,
    ): ByteArray {
        val iconSource = ZipArchiveManager.resolveIconPngBytes(context, config.customIconBase64)
        val iconB64 = android.util.Base64.encodeToString(iconSource, android.util.Base64.NO_WRAP)
        val files = linkedMapOf<String, ByteArray>()

        val exported = com.example.ai.AiIconRenderer.exportAllIconSizes(iconB64)
        exported["mdpi"]?.let { files["android/mipmap-mdpi/ic_launcher.png"] = it }
        exported["hdpi"]?.let { files["android/mipmap-hdpi/ic_launcher.png"] = it }
        exported["xhdpi"]?.let { files["android/mipmap-xhdpi/ic_launcher.png"] = it }
        exported["xxhdpi"]?.let { files["android/mipmap-xxhdpi/ic_launcher.png"] = it }
        exported["xxxhdpi"]?.let { files["android/mipmap-xxxhdpi/ic_launcher.png"] = it }
        exported["adaptive_foreground_1024"]?.let { files["android/adaptive-foreground-1024.png"] = it }
        exported["play_512"]?.let { files["play-store-512.png"] = it }
        exported["pwa_192"]?.let { files["pwa/icon-192.png"] = it }
        exported["pwa_512"]?.let { files["pwa/icon-512.png"] = it }
        exported["favicon_32"]?.let { files["web/favicon-32.png"] = it }
        exported["favicon_64"]?.let { files["web/favicon-64.png"] = it }
        exported["master_1024"]?.let { files["icon-1024x1024.png"] = it }

        listOf(48, 72, 96, 128, 144, 152, 192, 384, 512).forEach { sz ->
            files["icons/icon-${sz}x${sz}.png"] = ZipArchiveManager.resizePng(iconSource, sz)
        }
        files["splash/splash-1080x1920.png"] = renderSplashGraphic(iconSource, config)
        return ZipArchiveManager.zipFileMap(files)
    }

    fun generateFeatureGraphicPng(context: Context, config: AppExportConfig): ByteArray {
        val iconBytes = ZipArchiveManager.resolveIconPngBytes(context, config.customIconBase64)
        val iconBmp = BitmapFactory.decodeByteArray(iconBytes, 0, iconBytes.size)
        val w = 1024
        val h = 500
        val outBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.parseColor("#0C0A20"), Color.parseColor("#1C1840"), Color.parseColor("#5B3DF5")),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // Subtle glowing cyan orb
        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(48, 0, 198, 255)
        }
        canvas.drawCircle(860f, 110f, 180f, orbPaint)

        if (iconBmp != null) {
            val scaledIcon = Bitmap.createScaledBitmap(iconBmp, 176, 176, true)
            canvas.drawBitmap(scaledIcon, 84f, 162f, null)
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 58f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(config.appName.take(24), 300f, 238f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00C6FF")
            textSize = 28f
        }
        canvas.drawText(config.seoDescription.take(48), 300f, 294f, subPaint)

        val out = ByteArrayOutputStream()
        outBmp.compress(Bitmap.CompressFormat.PNG, 95, out)
        return out.toByteArray()
    }

    fun generateScreenshotGraphicPng(context: Context, config: AppExportConfig): ByteArray {
        val iconBytes = ZipArchiveManager.resolveIconPngBytes(context, config.customIconBase64)
        return renderSplashGraphic(iconBytes, config)
    }

    fun generateFramedDeviceScreenshotPng(
        context: Context,
        config: AppExportConfig,
        headlineText: String = config.appName,
    ): ByteArray {
        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val parsedBg = runCatching { Color.parseColor(config.themeColorHex) }.getOrDefault(Color.parseColor("#5B3DF5"))
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.parseColor("#0B091D"), parsedBg, Color.parseColor("#13102B")),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val headPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 68f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(headlineText.ifBlank { config.appName }.take(22), w / 2f, 190f, headPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4DCFF")
            textSize = 34f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(config.seoDescription.ifBlank { config.packageName }.take(40), w / 2f, 252f, subPaint)

        // Device Bezel
        val bezelRect = RectF(130f, 330f, w - 130f, h - 110f)
        val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B1E36")
        }
        canvas.drawRoundRect(bezelRect, 64f, 64f, bezelPaint)

        val screenRect = RectF(158f, 360f, w - 158f, h - 140f)
        val screenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0E1024")
        }
        canvas.drawRoundRect(screenRect, 48f, 48f, screenPaint)

        // Notch pill
        val notchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#050611") }
        canvas.drawRoundRect(RectF(w / 2f - 85f, 378f, w / 2f + 85f, 404f), 14f, 14f, notchPaint)

        // Inside screen preview card
        val iconSource = ZipArchiveManager.resolveIconPngBytes(context, config.customIconBase64)
        val iconBmp = BitmapFactory.decodeByteArray(iconSource, 0, iconSource.size)
        if (iconBmp != null) {
            val scaled = Bitmap.createScaledBitmap(iconBmp, 200, 200, true)
            canvas.drawBitmap(scaled, (w - 200) / 2f, 520f, null)
        }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(38, 255, 255, 255) }
        canvas.drawRoundRect(RectF(210f, 800f, w - 210f, 1140f), 32f, 32f, cardPaint)
        canvas.drawRoundRect(RectF(210f, 1180f, w - 210f, 1460f), 32f, 32f, cardPaint)

        val insideTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(config.appName.take(20), w / 2f, 885f, insideTitlePaint)

        val accentBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = parsedBg }
        canvas.drawRoundRect(RectF(280f, 990f, w - 280f, 1085f), 26f, 26f, accentBtnPaint)

        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 92, out)
        return out.toByteArray()
    }

    fun generateAsoKeywordSuggestions(
        appName: String,
        html: String,
        isRtl: Boolean,
    ): String {
        val h1 = Regex("""<h1[^>]*>([\s\S]*?)</h1>""", RegexOption.IGNORE_CASE).find(html)
            ?.groupValues?.get(1)?.replace(Regex("""<[^>]+>"""), "")?.trim().orEmpty()
        val title = Regex("""<title[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE).find(html)
            ?.groupValues?.get(1)?.trim().orEmpty()
        val words = (appName + " " + title + " " + h1)
            .split(Regex("""[\s,.;:|/\\_-]+"""))
            .map { it.trim() }
            .filter { it.length >= 3 }
            .distinct()
            .take(10)
        val defaultTags = if (isRtl) {
            listOf("تطبيق", "سريع", "أوفلاين", "ذكي", "موبايل")
        } else {
            listOf("app", "fast", "offline", "mobile", "modern")
        }
        val finalTags = (words + defaultTags).distinct().take(12).joinToString(", ")
        return if (isRtl) {
            """
            اسم مقترح للمتجر: ${appName.take(30)}
            عنوان تعريفي: ${(h1.ifBlank { title }.ifBlank { appName }).take(80)}
            الكلمات المفتاحية (ASO): $finalTags
            """.trimIndent()
        } else {
            """
            Store Title: ${appName.take(30)}
            Short Hook: ${(h1.ifBlank { title }.ifBlank { appName }).take(80)}
            ASO Keywords: $finalTags
            """.trimIndent()
        }
    }

    fun generateStorePackZip(
        context: Context,
        config: AppExportConfig,
        descriptions: StoreDescriptionsResult?,
    ): ByteArray {
        val iconSource = ZipArchiveManager.resolveIconPngBytes(context, config.customIconBase64)
        val files = linkedMapOf<String, ByteArray>()
        files["store-icon-512x512.png"] = ZipArchiveManager.resizePng(iconSource, 512)
        files["feature-graphic-1024x500.png"] = generateFeatureGraphicPng(context, config)
        files["promo-screenshot-1080x1920.png"] = generateScreenshotGraphicPng(context, config)
        files["framed-device-screenshot-1080x1920.png"] = generateFramedDeviceScreenshotPng(context, config)
        files["privacy-policy.html"] = buildPrivacyPolicyHtml(config.appName).toByteArray(Charsets.UTF_8)
        files["terms-of-use.html"] = buildTermsHtml(config.appName).toByteArray(Charsets.UTF_8)

        val descText = if (descriptions != null) {
            """
            === ${config.appName} Store Listings (Generated by Gemini AI) ===

            [Arabic / العربية]
            ${descriptions.ar}

            [English]
            ${descriptions.en}

            [Français]
            ${descriptions.fr}

            [Español]
            ${descriptions.es}
            """.trimIndent()
        } else {
            """
            === ${config.appName} Store Listing ===
            Description: ${config.seoDescription}
            """.trimIndent()
        }
        files["store-descriptions.txt"] = descText.toByteArray(Charsets.UTF_8)
        return ZipArchiveManager.zipFileMap(files)
    }

    fun generateKeystoreGuideZip(config: AppExportConfig): ByteArray {
        val alias = HtmlToolkit.slugify(config.appName).take(16)
        val files = linkedMapOf<String, ByteArray>()
        files["generate-keystore.sh"] = """
            #!/usr/bin/env bash
            # Run locally with JDK keytool to generate your Play Store upload keystore
            keytool -genkeypair -v \
              -keystore release-keystore.jks \
              -keyalg RSA -keysize 2048 -validity 10000 \
              -alias $alias
            echo "Base64 for GitHub Secrets (KEYSTORE_BASE64):"
            base64 -w 0 release-keystore.jks
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["signing-gradle-snippet.kts"] = """
            signingConfigs {
                create("release") {
                    storeFile = file("release-keystore.jks")
                    storePassword = System.getenv("KEYSTORE_PASSWORD")
                    keyAlias = "$alias"
                    keyPassword = System.getenv("KEY_PASSWORD")
                }
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["KEYSTORE_GUIDE.md"] = """
            # Android App Signing Keystore Guide (${config.appName})

            1. Run `bash generate-keystore.sh` on your machine (requires Java JDK `keytool`).
            2. Keep `release-keystore.jks` and passwords strictly private—never commit them to Git.
            3. Add `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` (`$alias`), and `KEY_PASSWORD` to GitHub Repository Secrets for automated Play Store AAB signing.
        """.trimIndent().toByteArray(Charsets.UTF_8)
        return ZipArchiveManager.zipFileMap(files)
    }

    fun buildIosCapacitorZip(
        context: Context,
        projectName: String,
        html: String,
        assets: List<ProjectAsset>,
        config: AppExportConfig,
    ): ByteArray {
        val safeName = config.appName.ifBlank { projectName }.trim().ifBlank { "WebForgeApp" }
        val targetSlug = HtmlToolkit.slugify(safeName).replace("-", "").ifBlank { "WebForgeApp" }
        val pkg = config.packageName.ifBlank { "com.webforge.$targetSlug" }
        val isUrlMode = config.sourceMode == com.example.data.model.AppSourceMode.URL && config.sourceUrl.isNotBlank()
        val serverBlock = if (isUrlMode) {
            val cleanUrl = config.sourceUrl.trim().let { if (it.startsWith("http")) it else "https://$it" }
            """
              "server": {
                "url": "$cleanUrl",
                "cleartext": true
              },
            """.trimIndent()
        } else ""
        val files = linkedMapOf<String, ByteArray>()
        files["capacitor.config.json"] = """
            {
              "appId": "$pkg",
              "appName": "$safeName",
              "webDir": "www",
              $serverBlock
              "ios": {
                "contentInset": "automatic",
                "backgroundColor": "${config.themeColorHex}"
              }
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)
        files["package.json"] = """
            {
              "name": "${HtmlToolkit.slugify(safeName)}",
              "version": "${config.versionName}",
              "scripts": {
                "ios:sync": "npx cap add ios && npx cap sync ios && npx cap open ios"
              },
              "dependencies": {
                "@capacitor/core": "^6.0.0",
                "@capacitor/ios": "^6.0.0"
              },
              "devDependencies": {
                "@capacitor/cli": "^6.0.0"
              }
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)
        val orientationList = when (config.orientation) {
            com.example.data.model.AppOrientation.PORTRAIT -> "<string>UIInterfaceOrientationPortrait</string>"
            com.example.data.model.AppOrientation.LANDSCAPE -> "<string>UIInterfaceOrientationLandscapeLeft</string><string>UIInterfaceOrientationLandscapeRight</string>"
            com.example.data.model.AppOrientation.AUTO -> "<string>UIInterfaceOrientationPortrait</string><string>UIInterfaceOrientationLandscapeLeft</string><string>UIInterfaceOrientationLandscapeRight</string>"
        }
        val admobKeyXml = if (config.admobAppId.isNotBlank()) {
            "\n  <key>GADApplicationIdentifier</key><string>${config.admobAppId.trim()}</string>"
        } else ""
        files["ios_native/Info.plist"] = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
            <plist version="1.0">
            <dict>
              <key>CFBundleDisplayName</key><string>$safeName</string>
              <key>CFBundleIdentifier</key><string>$pkg</string>
              <key>CFBundleShortVersionString</key><string>${config.versionName}</string>
              <key>CFBundleVersion</key><string>${config.versionCode}</string>
              <key>UIStatusBarHidden</key><${config.fullscreen}/>
              <key>NSCameraUsageDescription</key><string>Used by web content</string>
              <key>NSMicrophoneUsageDescription</key><string>Used by web content</string>
              <key>NSLocationWhenInUseUsageDescription</key><string>Used by web content</string>
              <key>UISupportedInterfaceOrientations</key><array>$orientationList</array>$admobKeyXml
            </dict>
            </plist>
        """.trimIndent().toByteArray(Charsets.UTF_8)
        files["ios_native/WebForgeViewController.swift"] = """
            import UIKit
            import WebKit

            class WebForgeViewController: UIViewController, WKNavigationDelegate {
                var webView: WKWebView!
                var refreshControl: UIRefreshControl!
                let appLockEnabled: Bool = ${config.appLockEnabled && config.appLockPassword.isNotBlank()}
                let appLockPassword: String = "${config.appLockPassword.replace("\"", "\\\"")}"
                let pullToRefresh: Bool = ${config.pullToRefresh}

                override var prefersStatusBarHidden: Bool { return ${config.fullscreen} }

                override func viewDidLoad() {
                    super.viewDidLoad()
                    let cfg = WKWebViewConfiguration()
                    cfg.allowsInlineMediaPlayback = true
                    webView = WKWebView(frame: view.bounds, configuration: cfg)
                    webView.autoresizingMask = [.flexibleWidth, .flexibleHeight]
                    webView.navigationDelegate = self
                    ${if (config.customUserAgent.isNotBlank()) "webView.customUserAgent = \"${config.customUserAgent.replace("\"", "\\\"")}\"" else ""}
                    view.addSubview(webView)

                    if pullToRefresh {
                        refreshControl = UIRefreshControl()
                        refreshControl.addTarget(self, action: #selector(reloadPage), for: .valueChanged)
                        webView.scrollView.addSubview(refreshControl)
                    }

                    ${if (isUrlMode) "if let u = URL(string: \"${config.sourceUrl.trim()}\") { webView.load(URLRequest(url: u)) }" else "if let url = Bundle.main.url(forResource: \"index\", withExtension: \"html\", subdirectory: \"www\") { webView.loadFileURL(url, allowingReadAccessTo: url.deletingLastPathComponent()) }"}

                    if appLockEnabled {
                        presentLockPrompt()
                    }
                }

                @objc func reloadPage() {
                    webView.reload()
                    refreshControl?.endRefreshing()
                }

                func presentLockPrompt() {
                    let alert = UIAlertController(title: "$safeName", message: "Enter App Password", preferredStyle: .alert)
                    alert.addTextField { tf in
                        tf.isSecureTextEntry = true
                        tf.placeholder = "Password / PIN"
                    }
                    alert.addAction(UIAlertAction(title: "Unlock", style: .default) { _ in
                        let entered = alert.textFields?.first?.text ?? ""
                        if entered != self.appLockPassword {
                            self.presentLockPrompt()
                        }
                    })
                    DispatchQueue.main.async { self.present(alert, animated: true) }
                }
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["project.yml"] = """
            name: $targetSlug
            options:
              bundleIdPrefix: com.webforge
            targets:
              $targetSlug:
                type: application
                platform: iOS
                deploymentTarget: "14.0"
                sources:
                  - path: ios_native
                  - path: www
                    type: folder
                settings:
                  base:
                    PRODUCT_BUNDLE_IDENTIFIER: $pkg
                    INFOPLIST_FILE: ios_native/Info.plist
                    CODE_SIGNING_ALLOWED: "NO"
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files[".github/workflows/build-ios-ipa.yml"] = """
            name: Build iOS IPA (Free macOS Runner)
            on:
              push:
                branches: [ main, master ]
              workflow_dispatch:
            jobs:
              build-ipa:
                runs-on: macos-latest
                steps:
                  - uses: actions/checkout@v4
                  - name: Install XcodeGen
                    run: brew install xcodegen
                  - name: Generate Xcode Project
                    run: xcodegen generate
                  - name: Build Unsigned .app & Package .ipa
                    run: |
                      xcodebuild -project $targetSlug.xcodeproj -scheme $targetSlug -configuration Release -sdk iphoneos CODE_SIGNING_ALLOWED=NO build SYMROOT=build
                      mkdir -p Payload
                      cp -R build/Release-iphoneos/$targetSlug.app Payload/
                      zip -r $targetSlug.ipa Payload
                  - uses: actions/upload-artifact@v4
                    with:
                      name: $targetSlug-ios-ipa
                      path: $targetSlug.ipa
        """.trimIndent().toByteArray(Charsets.UTF_8)

        files["www/index.html"] = prepareIosCapacitorEntryHtml(safeName, html, config).toByteArray(Charsets.UTF_8)
        val iconBytes = ZipArchiveManager.resolveIconPngBytes(context, config.customIconBase64)
        files["www/favicon.png"] = ZipArchiveManager.resizePng(iconBytes, 64)
        files["ios_native/AppIcon-1024.png"] = ZipArchiveManager.resizePng(iconBytes, 1024)
        assets.forEach { asset ->
            ZipArchiveManager.assetToBytes(asset)?.let { files["www/${asset.path}"] = it }
        }
        files["README_IOS.md"] = """
            # $safeName — iOS App & Cloud .ipa Builder
            - Bundle ID: `$pkg`
            - Includes `ios_native/WebForgeViewController.swift`, `project.yml`, and `.github/workflows/build-ios-ipa.yml`.
            - Push to GitHub to build an installable `.ipa` artifact automatically on GitHub's free `macos-latest` runners (no Mac needed!).
            - Install the generated `.ipa` using AltStore, Sideloadly, or Xcode Organizer.
        """.trimIndent().toByteArray(Charsets.UTF_8)
        return ZipArchiveManager.zipFileMap(files)
    }

    fun prepareIosCapacitorEntryHtml(
        projectName: String,
        html: String,
        config: AppExportConfig,
    ): String {
        val safeName = config.appName.ifBlank { projectName }.trim().ifBlank { "WebForge App" }
        require(html.isNotBlank()) { "لا يمكن تصدير مشروع iOS فارغ بدون كود HTML." }
        return com.example.domain.apk.OnDeviceApkBuilder.injectIosRuntimeShellHtml(html, safeName, config)
    }

    fun buildElectronDesktopZip(
        context: Context,
        projectName: String,
        html: String,
        assets: List<ProjectAsset>,
        config: AppExportConfig,
    ): ByteArray {
        require(html.isNotBlank()) { "لا يمكن تصدير مشروع فارغ بدون كود HTML." }
        val safeName = config.appName.ifBlank { projectName }
        val files = linkedMapOf<String, ByteArray>()
        files["package.json"] = """
            {
              "name": "${HtmlToolkit.slugify(safeName)}",
              "productName": "$safeName",
              "version": "${config.versionName}",
              "main": "main.js",
              "scripts": {
                "start": "electron .",
                "build": "electron-builder"
              },
              "devDependencies": {
                "electron": "^32.0.0",
                "electron-builder": "^25.0.0"
              }
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)
        files["main.js"] = """
            const { app, BrowserWindow } = require('electron');
            const path = require('path');

            function createWindow() {
              const win = new BrowserWindow({
                width: 1200,
                height: 800,
                backgroundColor: '${config.themeColorHex}',
                icon: path.join(__dirname, 'icon.png'),
                webPreferences: { contextIsolation: true, nodeIntegration: false }
              });
              win.loadFile(path.join(__dirname, 'www', 'index.html'));
            }

            app.whenReady().then(createWindow);
            app.on('window-all-closed', () => { if (process.platform !== 'darwin') app.quit(); });
        """.trimIndent().toByteArray(Charsets.UTF_8)
        val iconBytes = ZipArchiveManager.resolveIconPngBytes(context, config.customIconBase64)
        files["icon.png"] = ZipArchiveManager.resizePng(iconBytes, 256)
        files["www/index.html"] = html.toByteArray(Charsets.UTF_8)
        assets.forEach { asset ->
            ZipArchiveManager.assetToBytes(asset)?.let { files["www/${asset.path}"] = it }
        }
        return ZipArchiveManager.zipFileMap(files)
    }

    private fun renderSplashGraphic(iconSource: ByteArray, config: AppExportConfig): ByteArray {
        val w = 1080
        val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val parsedBg = runCatching { Color.parseColor(config.themeColorHex) }.getOrDefault(Color.parseColor("#0C0A20"))
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.parseColor("#0C0A20"), parsedBg),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val iconBmp = BitmapFactory.decodeByteArray(iconSource, 0, iconSource.size)
        if (iconBmp != null) {
            val scaled = Bitmap.createScaledBitmap(iconBmp, 260, 260, true)
            canvas.drawBitmap(scaled, (w - 260) / 2f, (h - 260) / 2f - 80f, null)
        }

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(40, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(180f, 1140f, 900f, 1260f), 28f, 28f, cardPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(config.appName.take(22), w / 2f, 1220f, textPaint)

        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 92, out)
        return out.toByteArray()
    }

    fun buildPrivacyPolicyHtml(
        appName: String,
        langCode: String = "ar",
        contactEmail: String = "",
    ): String {
        val contactLine = if (contactEmail.isNotBlank()) " ($contactEmail)" else ""
        val cleanLang = langCode.lowercase().ifBlank { "ar" }
        val isRtl = cleanLang == "ar" || cleanLang == "ur" || cleanLang == "fa"
        val (title, h1, bodyP, dataP) = when (cleanLang) {
            "en" -> listOf(
                "Privacy Policy - $appName",
                "Privacy Policy — $appName",
                "$appName respects your privacy. Content runs locally or in a secure web view without collecting sensitive personal information without consent.",
                "If any preferences or data are stored, they remain on your device unless explicitly synced by you. Contact: ${appName}$contactLine.",
            )
            "fr" -> listOf(
                "Politique de confidentialité - $appName",
                "Politique de confidentialité — $appName",
                "$appName respecte votre vie privée et ne vend ni ne partage aucune donnée personnelle avec des tiers non autorisés.",
                "Vos paramètres locaux restent sur votre appareil. Contact : ${appName}$contactLine.",
            )
            "es" -> listOf(
                "Política de Privacidad - $appName",
                "Política de Privacidad — $appName",
                "$appName respeta tu privacidad y no recopila ni vende información personal sin tu consentimiento.",
                "Las preferencias se guardan localmente en tu dispositivo. Contacto: ${appName}$contactLine.",
            )
            "tr" -> listOf(
                "Gizlilik Politikası - $appName",
                "Gizlilik Politikası — $appName",
                "$appName gizliliğinize saygı duyar ve izniniz olmadan kişisel verilerinizi üçüncü taraflarla paylaşmaz.",
                "Tercihler cihazınızda güvenle saklanır. İletişim: ${appName}$contactLine.",
            )
            "de" -> listOf(
                "Datenschutzerklärung - $appName",
                "Datenschutzerklärung — $appName",
                "$appName schützt Ihre Privatsphäre und gibt ohne Ihre Zustimmung keine personenbezogenen Daten an Dritte weiter.",
                "Einstellungen werden lokal auf Ihrem Gerät gespeichert. Kontakt: ${appName}$contactLine.",
            )
            "id" -> listOf(
                "Kebijakan Privasi - $appName",
                "Kebijakan Privasi — $appName",
                "$appName menghormati privasi Anda dan tidak menjual atau membagikan data pribadi tanpa izin Anda.",
                "Preferensi disimpan secara lokal di perangkat Anda. Kontak: ${appName}$contactLine.",
            )
            "ur" -> listOf(
                "رازداری کی پالیسی - $appName",
                "رازداری کی پالیسی — $appName",
                "$appName آپ کی رازداری کا مکمل احترام کرتا ہے اور آپ کی اجازت کے بغیر کوئی ذاتی معلومات جمع یا شیئر نہیں کرتا۔",
                "ترجیحات آپ کے آلے پر مقامی طور پر محفوظ رہتی ہیں۔ رابطہ: ${appName}$contactLine۔",
            )
            else -> listOf(
                "سياسة الخصوصية - $appName",
                "سياسة الخصوصية — $appName",
                "يحترم تطبيق $appName خصوصيتك بالكامل. يتم تشغيل المحتوى محلياً أو عبر متصفح آمن دون جمع أو بيع بيانات شخصية حساسة بدون موافقتك الصريحة.",
                "تُحفظ تفضيلاتك على جهازك ولا تُشارك مع أطراف غير مخوّلة. للتواصل بخصوص الخصوصية: ${appName}$contactLine.",
            )
        }
        return """
        <!DOCTYPE html>
        <html lang="$cleanLang" dir="${if (isRtl) "rtl" else "ltr"}">
        <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1.0"><title>$title</title></head>
        <body style="font-family:system-ui,sans-serif;max-width:760px;margin:40px auto;padding:24px;line-height:1.85;background:#0F1123;color:#F3F5FF;border-radius:16px;">
          <h1>$h1</h1>
          <p>$bodyP</p>
          <p>$dataP</p>
        </body>
        </html>
        """.trimIndent()
    }

    fun buildTermsHtml(
        appName: String,
        langCode: String = "ar",
        contactEmail: String = "",
    ): String {
        val contactLine = if (contactEmail.isNotBlank()) " ($contactEmail)" else ""
        val cleanLang = langCode.lowercase().ifBlank { "ar" }
        val isRtl = cleanLang == "ar" || cleanLang == "ur" || cleanLang == "fa"
        val (title, h1, bodyP, extraP) = when (cleanLang) {
            "en" -> listOf(
                "Terms of Use - $appName",
                "Terms of Use — $appName",
                "By using $appName, you agree to use it only for lawful purposes and respect applicable intellectual property rights.",
                "The service is provided as-is without warranties. Support contact: ${appName}$contactLine.",
            )
            "fr" -> listOf(
                "Conditions d'utilisation - $appName",
                "Conditions d'utilisation — $appName",
                "En utilisant $appName, vous acceptez de l'utiliser uniquement à des fins légales et de respecter les droits de propriété intellectuelle.",
                "Contact support : ${appName}$contactLine.",
            )
            "es" -> listOf(
                "Términos de Uso - $appName",
                "Términos de Uso — $appName",
                "Al usar $appName aceptas utilizarlo únicamente con fines legales y respetar los derechos de propiedad intelectual.",
                "Contacto de soporte: ${appName}$contactLine.",
            )
            "tr" -> listOf(
                "Kullanım Koşulları - $appName",
                "Kullanım Koşulları — $appName",
                "$appName uygulamasını kullanarak yalnızca yasal amaçlarla kullanmayı ve fikri mülkiyet haklarına uymayı kabul edersiniz.",
                "Destek: ${appName}$contactLine.",
            )
            "de" -> listOf(
                "Nutzungsbedingungen - $appName",
                "Nutzungsbedingungen — $appName",
                "Mit der Nutzung von $appName erklären Sie sich einverstanden, die App ausschließlich rechtmäßig zu verwenden.",
                "Support-Kontakt: ${appName}$contactLine.",
            )
            "id" -> listOf(
                "Ketentuan Penggunaan - $appName",
                "Ketentuan Penggunaan — $appName",
                "Dengan menggunakan $appName, Anda setuju untuk memakainya secara sah dan menghormati hak kekayaan intelektual.",
                "Kontak dukungan: ${appName}$contactLine.",
            )
            "ur" -> listOf(
                "استعمال کی شرائط - $appName",
                "استعمال کی شرائط — $appName",
                "$appName استعمال کر کے آپ اسے صرف قانونی مقاصد کے لیے استعمال کرنے اور حقوقِ ملکیت کا احترام کرنے پر رضامند ہوتے ہیں۔",
                "سپورٹ رابطہ: ${appName}$contactLine۔",
            )
            else -> listOf(
                "شروط الاستخدام - $appName",
                "شروط الاستخدام — $appName",
                "باستخدامك لتطبيق $appName فإنك توافق على استخدامه للأغراض المشروعة فقط واحترام حقوق الملكية الفكرية.",
                "تُقدّم الخدمة كما هي، وللاستفسار أو الدعم يمكنك التواصل مع فريق ${appName}$contactLine.",
            )
        }
        return """
        <!DOCTYPE html>
        <html lang="$cleanLang" dir="${if (isRtl) "rtl" else "ltr"}">
        <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1.0"><title>$title</title></head>
        <body style="font-family:system-ui,sans-serif;max-width:760px;margin:40px auto;padding:24px;line-height:1.85;background:#0F1123;color:#F3F5FF;border-radius:16px;">
          <h1>$h1</h1>
          <p>$bodyP</p>
          <p>$extraP</p>
        </body>
        </html>
        """.trimIndent()
    }
}
