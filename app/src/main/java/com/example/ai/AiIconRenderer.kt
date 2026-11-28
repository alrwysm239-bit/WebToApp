package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.data.model.AiIconStyle
import com.example.data.model.AttachedDocumentPayload
import com.example.data.model.PendingVisionAttachment
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.min
import org.json.JSONArray
import org.json.JSONObject

data class AiIconLayer(
    val type: String, // "circle", "roundRect", "path", "line", "text"
    val colorHex: String,
    val opacity: Float = 1f,
    val strokeWidth: Float = 0f,
    val isStroke: Boolean = false,
    val cx: Float = 50f,
    val cy: Float = 50f,
    val r: Float = 20f,
    val x: Float = 20f,
    val y: Float = 20f,
    val width: Float = 60f,
    val height: Float = 60f,
    val cornerRadius: Float = 12f,
    val x2: Float = 80f,
    val y2: Float = 80f,
    val pathData: String = "",
    val text: String = "",
    val fontSize: Float = 38f,
)

data class AiIconBlueprint(
    val bgStartHex: String,
    val bgEndHex: String,
    val glowHex: String,
    val badgeShape: String, // "squircle" | "circle" | "rounded"
    val layers: List<AiIconLayer>,
)

object AiIconRenderer {

    private const val ICON_SIZE_PX = 1024
    private const val VISION_MAX_DIM_PX = 1280
    internal const val MAX_VISION_BYTES = 3_500_000

    fun encodeVisionImageFromUri(context: Context, uri: Uri): PendingVisionAttachment? {
        return runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            val maxRaw = max(bounds.outWidth, bounds.outHeight)
            while (maxRaw / sampleSize > VISION_MAX_DIM_PX * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            encodeBitmapForVision(decoded, uri.toString()).also {
                if (!decoded.isRecycled) decoded.recycle()
            }
        }.getOrNull()
    }

    fun encodeBitmapForVision(
        bitmap: Bitmap,
        uriString: String = "preview://capture",
    ): PendingVisionAttachment? {
        return runCatching {
            var working = if (max(bitmap.width, bitmap.height) > VISION_MAX_DIM_PX) {
                val ratio = VISION_MAX_DIM_PX.toFloat() / max(bitmap.width, bitmap.height).toFloat()
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
            }

            var quality = 86
            var bytes = compressJpeg(working, quality)
            while (bytes.size > MAX_VISION_BYTES && quality > 30) {
                quality -= 14
                bytes = compressJpeg(working, quality)
            }
            while (bytes.size > MAX_VISION_BYTES && max(working.width, working.height) > 480) {
                val smaller = Bitmap.createScaledBitmap(
                    working,
                    (working.width * 0.7f).toInt().coerceAtLeast(240),
                    (working.height * 0.7f).toInt().coerceAtLeast(240),
                    true,
                )
                if (smaller !== working) working.recycle()
                working = smaller
                bytes = compressJpeg(working, quality.coerceAtLeast(35))
            }
            if (!working.isRecycled) working.recycle()

            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            PendingVisionAttachment(
                uriString = uriString,
                base64 = b64,
                mimeType = "image/jpeg",
            )
        }.getOrNull()
    }

    private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(20, 100), out)
        return out.toByteArray()
    }

    fun extractDocumentAttachment(context: Context, uri: Uri): AttachedDocumentPayload? {
        return runCatching {
            val resolver = context.contentResolver
            val fileName = resolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "document"

            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)

            if (ext == "pdf" || mimeType.equals("application/pdf", ignoreCase = true)) {
                val pfd = resolver.openFileDescriptor(uri, "r") ?: return null
                return@runCatching pfd.use { fd ->
                    PdfRenderer(fd).use { renderer ->
                        val pageCount = renderer.pageCount
                        if (pageCount <= 0) {
                            AttachedDocumentPayload(
                                fileName = fileName,
                                mimeType = "application/pdf",
                                textSnippet = "[PDF: $fileName — 0 pages]",
                            )
                        } else {
                            renderer.openPage(0).use { page ->
                                val targetW = (page.width * 2).coerceIn(720, 1280)
                                val targetH = (page.height * (targetW.toFloat() / page.width.coerceAtLeast(1))).toInt().coerceAtLeast(1)
                                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val encoded = encodeBitmapForVision(bmp, uri.toString())
                                if (!bmp.isRecycled) bmp.recycle()
                                AttachedDocumentPayload(
                                    fileName = fileName,
                                    mimeType = "application/pdf",
                                    textSnippet = "[PDF Document: $fileName — $pageCount page(s), page 1 attached as image]",
                                    imageBase64 = encoded?.base64,
                                    imageMimeType = encoded?.mimeType,
                                )
                            }
                        }
                    }
                }
            }

            if (ext == "zip" || mimeType.contains("zip")) {
                val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
                val paths = mutableListOf<String>()
                val snippets = StringBuilder()
                val textExts = setOf("html", "htm", "css", "js", "json", "txt", "md", "xml", "webmanifest")
                var includedFiles = 0
                ZipInputStream(rawBytes.inputStream()).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val p = entry.name
                            if (paths.size < 40) paths.add(p)
                            val entryExt = p.substringAfterLast('.', "").lowercase(Locale.US)
                            if (entryExt in textExts && includedFiles < 4 && snippets.length < 16_000) {
                                val text = zis.readBytes().toString(Charsets.UTF_8).take(4000)
                                snippets.appendLine("--- FILE: $p ---").appendLine(text)
                                includedFiles++
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                val summary = buildString {
                    appendLine("[ZIP Archive: $fileName (${paths.size} files listed)]")
                    appendLine(paths.joinToString("\n") { " • $it" })
                    if (snippets.isNotEmpty()) {
                        appendLine()
                        append(snippets.toString().take(18_000))
                    }
                }
                return@runCatching AttachedDocumentPayload(
                    fileName = fileName,
                    mimeType = "application/zip",
                    textSnippet = summary.take(22_000),
                )
            }

            val raw = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val text = raw.toString(Charsets.UTF_8).take(24_000)
            AttachedDocumentPayload(
                fileName = fileName,
                mimeType = mimeType,
                textSnippet = text,
            )
        }.getOrNull()
    }

    fun decodeBase64Bitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return runCatching {
            val raw = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(raw, 0, raw.size)
        }.getOrNull()
    }

    fun parseIconBlueprint(rawJson: String): AiIconBlueprint? {
        return runCatching {
            val cleaned = rawJson.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start < 0 || end <= start) return null
            val obj = JSONObject(cleaned.substring(start, end + 1))

            val bgStart = normalizeHexColor(obj.optString("bgStartHex"), "#1A1446")
            val bgEnd = normalizeHexColor(obj.optString("bgEndHex"), "#5B3DF5")
            val glow = normalizeHexColor(obj.optString("glowHex"), "#00C6FF")
            val shape = obj.optString("badgeShape", "squircle").lowercase().ifBlank { "squircle" }
            val layersArr = obj.optJSONArray("layers") ?: JSONArray()
            val layers = buildList {
                for (i in 0 until layersArr.length()) {
                    val l = layersArr.optJSONObject(i) ?: continue
                    val type = l.optString("type").trim()
                    if (type.isBlank()) continue
                    add(
                        AiIconLayer(
                            type = type,
                            colorHex = normalizeHexColor(l.optString("colorHex"), "#FFFFFF"),
                            opacity = l.optDouble("opacity", 1.0).toFloat().coerceIn(0.05f, 1f),
                            strokeWidth = l.optDouble("strokeWidth", 0.0).toFloat().coerceIn(0f, 24f),
                            isStroke = l.optBoolean("isStroke", false),
                            cx = l.optDouble("cx", 50.0).toFloat(),
                            cy = l.optDouble("cy", 50.0).toFloat(),
                            r = l.optDouble("r", 20.0).toFloat(),
                            x = l.optDouble("x", 20.0).toFloat(),
                            y = l.optDouble("y", 20.0).toFloat(),
                            width = l.optDouble("width", 60.0).toFloat(),
                            height = l.optDouble("height", 60.0).toFloat(),
                            cornerRadius = l.optDouble("cornerRadius", 12.0).toFloat(),
                            x2 = l.optDouble("x2", 80.0).toFloat(),
                            y2 = l.optDouble("y2", 80.0).toFloat(),
                            pathData = l.optString("pathData", ""),
                            text = l.optString("text", ""),
                            fontSize = l.optDouble("fontSize", 38.0).toFloat().coerceIn(10f, 80f),
                        ),
                    )
                }
            }
            AiIconBlueprint(
                bgStartHex = bgStart,
                bgEndHex = bgEnd,
                glowHex = glow,
                badgeShape = shape,
                layers = layers,
            )
        }.getOrNull()
    }

    fun parseAndRenderAiIconToBase64Png(rawJson: String, fallbackLabel: String = "WF"): String? {
        val blueprint = parseIconBlueprint(rawJson) ?: return null
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scale = ICON_SIZE_PX / 100f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, ICON_SIZE_PX.toFloat(), ICON_SIZE_PX.toFloat(),
                safeParseColor(blueprint.bgStartHex, 0xFF1A1446.toInt()),
                safeParseColor(blueprint.bgEndHex, 0xFF5B3DF5.toInt()),
                Shader.TileMode.CLAMP,
            )
        }

        val clipPath = Path()
        val rect = RectF(0f, 0f, ICON_SIZE_PX.toFloat(), ICON_SIZE_PX.toFloat())
        when (blueprint.badgeShape) {
            "circle" -> clipPath.addOval(rect, Path.Direction.CW)
            "rounded" -> clipPath.addRoundRect(rect, 96f, 96f, Path.Direction.CW)
            else -> clipPath.addRoundRect(rect, 118f, 118f, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawRect(rect, bgPaint)

        // Soft ambient radial glow highlight
        val glowColor = safeParseColor(blueprint.glowHex, 0xFF00C6FF.toInt())
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                ICON_SIZE_PX * 0.28f,
                ICON_SIZE_PX * 0.22f,
                ICON_SIZE_PX * 0.72f,
                intArrayOf(withAlpha(glowColor, 110), withAlpha(glowColor, 0)),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(rect, glowPaint)

        var drewVisibleLayer = false
        for (layer in blueprint.layers) {
            val baseColor = safeParseColor(layer.colorHex, Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(baseColor, (layer.opacity * 255).toInt().coerceIn(10, 255))
                val useStroke = layer.isStroke || layer.type.equals("line", true)
                style = if (useStroke) Paint.Style.STROKE else Paint.Style.FILL
                strokeWidth = (layer.strokeWidth.takeIf { it > 0f } ?: 4f) * scale
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            when (layer.type.lowercase()) {
                "circle" -> {
                    canvas.drawCircle(layer.cx * scale, layer.cy * scale, layer.r.coerceAtLeast(1f) * scale, paint)
                    drewVisibleLayer = true
                }
                "roundrect", "rect" -> {
                    val left = layer.x * scale
                    val top = layer.y * scale
                    val right = (layer.x + layer.width) * scale
                    val bottom = (layer.y + layer.height) * scale
                    val cr = layer.cornerRadius * scale
                    canvas.drawRoundRect(RectF(left, top, right, bottom), cr, cr, paint)
                    drewVisibleLayer = true
                }
                "line" -> {
                    canvas.drawLine(layer.x * scale, layer.y * scale, layer.x2 * scale, layer.y2 * scale, paint)
                    drewVisibleLayer = true
                }
                "path" -> {
                    val path = buildAndroidPathFromSvg(layer.pathData, scale)
                    if (!path.isEmpty) {
                        canvas.drawPath(path, paint)
                        drewVisibleLayer = true
                    }
                }
                "text", "monogram" -> {
                    val txt = layer.text.trim().take(3)
                    if (txt.isNotEmpty()) {
                        paint.style = Paint.Style.FILL
                        paint.textAlign = Paint.Align.CENTER
                        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        paint.textSize = layer.fontSize * scale
                        val fm = paint.fontMetrics
                        val baseline = layer.cy * scale - (fm.ascent + fm.descent) / 2f
                        canvas.drawText(txt, layer.cx * scale, baseline, paint)
                        drewVisibleLayer = true
                    }
                }
            }
        }

        if (!drewVisibleLayer) {
            val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = 42f * scale
            }
            val fm = monoPaint.fontMetrics
            val baseline = 50f * scale - (fm.ascent + fm.descent) / 2f
            canvas.drawText(fallbackLabel.trim().take(2).ifBlank { "WF" }, 50f * scale, baseline, monoPaint)
        }

        canvas.restore()

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun cropSquareAndResize1024Base64(base64Input: String): String? {
        return runCatching {
            val raw = Base64.decode(base64Input, Base64.DEFAULT)
            val src = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return null
            val side = min(src.width, src.height)
            val xOffset = (src.width - side) / 2
            val yOffset = (src.height - side) / 2
            val cropped = Bitmap.createBitmap(src, xOffset, yOffset, side, side)
            val scaled = if (cropped.width != ICON_SIZE_PX) {
                Bitmap.createScaledBitmap(cropped, ICON_SIZE_PX, ICON_SIZE_PX, true).also {
                    if (it !== cropped) cropped.recycle()
                }
            } else {
                cropped
            }
            if (src !== cropped && !src.isRecycled) src.recycle()
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            if (!scaled.isRecycled) scaled.recycle()
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }

    fun renderAdaptiveForegroundPngBytes(base64Png: String, sizePx: Int = 1024): ByteArray? {
        return runCatching {
            val raw = Base64.decode(base64Png, Base64.DEFAULT)
            val src = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return null
            val outBmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBmp)
            // 66% adaptive icon safe zone inset inside 1024x1024 transparent canvas
            val safeDim = (sizePx * 0.66f).toInt().coerceAtLeast(1)
            val offset = (sizePx - safeDim) / 2f
            val scaled = Bitmap.createScaledBitmap(src, safeDim, safeDim, true)
            val clipPath = Path().apply {
                val r = safeDim * 0.22f
                addRoundRect(RectF(offset, offset, offset + safeDim, offset + safeDim), r, r, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(scaled, offset, offset, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            if (scaled !== src && !scaled.isRecycled) scaled.recycle()
            if (!src.isRecycled) src.recycle()
            val out = ByteArrayOutputStream()
            outBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            outBmp.recycle()
            out.toByteArray()
        }.getOrNull()
    }

    fun exportAllIconSizes(base64Png: String): Map<String, ByteArray> {
        val normalizedB64 = cropSquareAndResize1024Base64(base64Png) ?: return emptyMap()
        val raw = Base64.decode(normalizedB64, Base64.DEFAULT)
        val master = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return emptyMap()
        val result = linkedMapOf<String, ByteArray>()
        fun scaledBytes(px: Int): ByteArray {
            val bmp = if (px == master.width) master else Bitmap.createScaledBitmap(master, px, px, true)
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            if (bmp !== master && !bmp.isRecycled) bmp.recycle()
            return out.toByteArray()
        }
        result["mdpi"] = scaledBytes(48)
        result["hdpi"] = scaledBytes(72)
        result["xhdpi"] = scaledBytes(96)
        result["xxhdpi"] = scaledBytes(144)
        result["xxxhdpi"] = scaledBytes(192)
        result["play_512"] = scaledBytes(512)
        result["pwa_192"] = scaledBytes(192)
        result["pwa_512"] = scaledBytes(512)
        result["favicon_32"] = scaledBytes(32)
        result["favicon_64"] = scaledBytes(64)
        result["master_1024"] = raw
        renderAdaptiveForegroundPngBytes(normalizedB64, 1024)?.let {
            result["adaptive_foreground_1024"] = it
        }
        if (!master.isRecycled) master.recycle()
        return result
    }

    fun generateOfflineFallbackIcons(
        appName: String,
        style: AiIconStyle,
        primaryColorHex: String? = null,
        count: Int = 4,
    ): List<String> {
        val baseAccent = normalizeHexColor(primaryColorHex, "#5B3DF5")
        val cleanName = appName.trim()
        val monogram = cleanName
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { cleanName.take(2).ifBlank { "WF" } }

        val palettes = listOf(
            Triple(baseAccent, "#00C6FF", "#FFFFFF"),
            Triple("#0F172A", baseAccent, "#34E0A1"),
            Triple("#FF4D8D", "#7B2CBF", "#FFE066"),
            Triple("#00897B", "#1A237E", "#80CBC4"),
        )

        val variants = mutableListOf<String>()
        for (idx in 0 until count.coerceIn(1, 6)) {
            val (c1, c2, glow) = palettes[idx % palettes.size]
            val shape = when (idx) {
                0 -> "squircle"
                1 -> "circle"
                2 -> "rounded"
                else -> "squircle"
            }
            val layers = when (style) {
                AiIconStyle.GRADIENT -> listOf(
                    AiIconLayer("circle", colorHex = glow, opacity = 0.22f, cx = 50f, cy = 50f, r = 34f),
                    AiIconLayer("circle", colorHex = "#FFFFFF", opacity = 0.16f, isStroke = true, strokeWidth = 2.6f, cx = 50f, cy = 50f, r = 36f),
                    AiIconLayer("text", colorHex = "#FFFFFF", cx = 50f, cy = 51f, text = monogram, fontSize = 36f),
                )
                AiIconStyle.THREE_D -> listOf(
                    AiIconLayer("roundRect", colorHex = "#000000", opacity = 0.28f, x = 21f, y = 24f, width = 62f, height = 62f, cornerRadius = 18f),
                    AiIconLayer("roundRect", colorHex = glow, opacity = 0.92f, x = 18f, y = 18f, width = 62f, height = 62f, cornerRadius = 18f),
                    AiIconLayer("roundRect", colorHex = "#FFFFFF", opacity = 0.24f, x = 22f, y = 21f, width = 54f, height = 22f, cornerRadius = 10f),
                    AiIconLayer("text", colorHex = "#0C0A20", cx = 49f, cy = 51f, text = monogram, fontSize = 34f),
                )
                AiIconStyle.MINIMAL -> listOf(
                    AiIconLayer("circle", colorHex = "#FFFFFF", opacity = 0.95f, isStroke = true, strokeWidth = 3.5f, cx = 50f, cy = 50f, r = 30f),
                    AiIconLayer("text", colorHex = "#FFFFFF", cx = 50f, cy = 51f, text = monogram, fontSize = 30f),
                )
                AiIconStyle.FLAT -> listOf(
                    AiIconLayer("roundRect", colorHex = glow, opacity = 0.95f, x = 20f, y = 20f, width = 60f, height = 60f, cornerRadius = 14f),
                    AiIconLayer("text", colorHex = "#101426", cx = 50f, cy = 52f, text = monogram, fontSize = 34f),
                )
                AiIconStyle.NEON -> listOf(
                    AiIconLayer("circle", colorHex = glow, opacity = 0.30f, cx = 50f, cy = 50f, r = 37f),
                    AiIconLayer("roundRect", colorHex = glow, opacity = 1f, isStroke = true, strokeWidth = 3.5f, x = 20f, y = 20f, width = 60f, height = 60f, cornerRadius = 18f),
                    AiIconLayer("text", colorHex = "#FFFFFF", cx = 50f, cy = 51f, text = monogram, fontSize = 33f),
                )
                AiIconStyle.GLASS -> listOf(
                    AiIconLayer("circle", colorHex = glow, opacity = 0.45f, cx = 34f, cy = 32f, r = 24f),
                    AiIconLayer("roundRect", colorHex = "#FFFFFF", opacity = 0.22f, x = 18f, y = 18f, width = 64f, height = 64f, cornerRadius = 18f),
                    AiIconLayer("roundRect", colorHex = "#FFFFFF", opacity = 0.6f, isStroke = true, strokeWidth = 1.6f, x = 18f, y = 18f, width = 64f, height = 64f, cornerRadius = 18f),
                    AiIconLayer("text", colorHex = "#FFFFFF", cx = 50f, cy = 51f, text = monogram, fontSize = 34f),
                )
            }
            val bpJson = JSONObject().apply {
                put("bgStartHex", if (style == AiIconStyle.NEON) "#080A18" else c1)
                put("bgEndHex", if (style == AiIconStyle.NEON) "#141035" else c2)
                put("glowHex", glow)
                put("badgeShape", shape)
                put(
                    "layers",
                    JSONArray().apply {
                        layers.forEach { l ->
                            put(
                                JSONObject().apply {
                                    put("type", l.type)
                                    put("colorHex", l.colorHex)
                                    put("opacity", l.opacity.toDouble())
                                    put("isStroke", l.isStroke)
                                    put("strokeWidth", l.strokeWidth.toDouble())
                                    put("cx", l.cx.toDouble())
                                    put("cy", l.cy.toDouble())
                                    put("r", l.r.toDouble())
                                    put("x", l.x.toDouble())
                                    put("y", l.y.toDouble())
                                    put("width", l.width.toDouble())
                                    put("height", l.height.toDouble())
                                    put("cornerRadius", l.cornerRadius.toDouble())
                                    put("text", l.text)
                                    put("fontSize", l.fontSize.toDouble())
                                },
                            )
                        }
                    },
                )
            }.toString()
            parseAndRenderAiIconToBase64Png(bpJson, monogram)?.let { variants.add(it) }
        }
        return variants
    }

    internal fun buildAndroidPathFromSvg(pathData: String, scale: Float): Path {
        val path = Path()
        if (pathData.isBlank()) return path
        val tokens = tokenizeSvgPath(pathData)
        var i = 0
        var cmd = ' '
        var curX = 0f
        var curY = 0f
        var startX = 0f
        var startY = 0f

        fun hasNextNumber(): Boolean = i < tokens.size && tokens[i].toFloatOrNull() != null
        fun nextNum(): Float = if (i < tokens.size) tokens[i++].toFloatOrNull() ?: 0f else 0f

        while (i < tokens.size) {
            val t = tokens[i]
            if (t.length == 1 && t[0].isLetter()) {
                cmd = t[0]
                i++
                if (cmd == 'Z' || cmd == 'z') {
                    path.close()
                    curX = startX
                    curY = startY
                }
                continue
            }
            when (cmd) {
                'M' -> {
                    val x = nextNum() * scale
                    val y = nextNum() * scale
                    path.moveTo(x, y)
                    curX = x; curY = y; startX = x; startY = y
                    cmd = 'L'
                }
                'm' -> {
                    val x = curX + nextNum() * scale
                    val y = curY + nextNum() * scale
                    path.moveTo(x, y)
                    curX = x; curY = y; startX = x; startY = y
                    cmd = 'l'
                }
                'L' -> {
                    val x = nextNum() * scale
                    val y = nextNum() * scale
                    path.lineTo(x, y)
                    curX = x; curY = y
                }
                'l' -> {
                    val x = curX + nextNum() * scale
                    val y = curY + nextNum() * scale
                    path.lineTo(x, y)
                    curX = x; curY = y
                }
                'H' -> {
                    val x = nextNum() * scale
                    path.lineTo(x, curY)
                    curX = x
                }
                'h' -> {
                    val x = curX + nextNum() * scale
                    path.lineTo(x, curY)
                    curX = x
                }
                'V' -> {
                    val y = nextNum() * scale
                    path.lineTo(curX, y)
                    curY = y
                }
                'v' -> {
                    val y = curY + nextNum() * scale
                    path.lineTo(curX, y)
                    curY = y
                }
                'C' -> {
                    val x1 = nextNum() * scale; val y1 = nextNum() * scale
                    val x2 = nextNum() * scale; val y2 = nextNum() * scale
                    val x = nextNum() * scale; val y = nextNum() * scale
                    path.cubicTo(x1, y1, x2, y2, x, y)
                    curX = x; curY = y
                }
                'c' -> {
                    val x1 = curX + nextNum() * scale; val y1 = curY + nextNum() * scale
                    val x2 = curX + nextNum() * scale; val y2 = curY + nextNum() * scale
                    val x = curX + nextNum() * scale; val y = curY + nextNum() * scale
                    path.cubicTo(x1, y1, x2, y2, x, y)
                    curX = x; curY = y
                }
                'Q' -> {
                    val x1 = nextNum() * scale; val y1 = nextNum() * scale
                    val x = nextNum() * scale; val y = nextNum() * scale
                    path.quadTo(x1, y1, x, y)
                    curX = x; curY = y
                }
                'q' -> {
                    val x1 = curX + nextNum() * scale; val y1 = curY + nextNum() * scale
                    val x = curX + nextNum() * scale; val y = curY + nextNum() * scale
                    path.quadTo(x1, y1, x, y)
                    curX = x; curY = y
                }
                else -> {
                    if (!hasNextNumber()) break else i++
                }
            }
        }
        return path
    }

    internal fun tokenizeSvgPath(pathData: String): List<String> {
        val regex = Regex("""[a-zA-Z]|-?\d+(?:\.\d+)?|-?\.\d+""")
        return regex.findAll(pathData).map { it.value }.toList()
    }

    internal fun normalizeHexColor(raw: String?, fallback: String): String {
        val clean = raw?.trim().orEmpty()
        val withHash = if (clean.startsWith("#")) clean else "#$clean"
        return when {
            Regex("""^#[0-9a-fA-F]{6}$""").matches(withHash) -> withHash.uppercase()
            Regex("""^#[0-9a-fA-F]{3}$""").matches(withHash) -> {
                val r = withHash[1]; val g = withHash[2]; val b = withHash[3]
                "#$r$r$g$g$b$b".uppercase()
            }
            else -> fallback
        }
    }

    private fun safeParseColor(hex: String, fallback: Int): Int {
        return runCatching { Color.parseColor(hex) }.getOrDefault(fallback)
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            min(255, max(0, alpha)),
            Color.red(color),
            Color.green(color),
            Color.blue(color),
        )
    }
}
