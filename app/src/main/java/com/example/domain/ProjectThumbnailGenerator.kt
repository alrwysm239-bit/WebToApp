package com.example.domain

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.resume

/**
 * Renders real per-project HTML previews offscreen into PNG thumbnails stored at
 * `files/thumbs/<projectId>.png` so every project card displays its actual webpage.
 */
object ProjectThumbnailGenerator {

    private const val RENDER_WIDTH_PX = 720
    private const val RENDER_HEIGHT_PX = 480
    private const val THUMB_WIDTH_PX = 360
    private const val THUMB_HEIGHT_PX = 240

    private val renderMutex = Mutex()
    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    fun thumbnailDir(context: Context): File =
        File(context.filesDir, "thumbs")

    fun thumbnailFile(context: Context, projectId: Long): File =
        File(thumbnailDir(context), "$projectId.png")

    fun existingThumbnailPath(context: Context?, projectId: Long): String? {
        if (context == null || projectId <= 0L) return null
        val file = thumbnailFile(context, projectId)
        return if (file.exists() && file.length() > 0L) file.absolutePath else null
    }

    fun deleteThumbnail(context: Context?, projectId: Long) {
        if (context == null || projectId <= 0L) return
        runCatching {
            val file = thumbnailFile(context, projectId)
            if (file.exists() && file.delete()) {
                _revision.value++
            }
        }
    }

    fun clearAllThumbnails(context: Context?) {
        if (context == null) return
        runCatching {
            val dir = thumbnailDir(context)
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
                _revision.value++
            }
        }
    }

    fun templateThumbnailDir(context: Context): File =
        File(context.cacheDir, "tpl_thumbs")

    fun templateThumbnailFile(context: Context, templateId: String): File =
        File(templateThumbnailDir(context), "${templateId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.png")

    fun existingTemplateThumbnailPath(context: Context?, templateId: String): String? {
        if (context == null || templateId.isBlank()) return null
        val file = templateThumbnailFile(context, templateId)
        return if (file.exists() && file.length() > 0L) file.absolutePath else null
    }

    suspend fun renderTemplateThumbnail(
        context: Context,
        templateId: String,
        html: String,
    ): File? {
        if (templateId.isBlank() || html.isBlank()) return null
        val existing = existingTemplateThumbnailPath(context, templateId)
        if (existing != null) return File(existing)

        return renderMutex.withLock {
            val recheck = existingTemplateThumbnailPath(context, templateId)
            if (recheck != null) return@withLock File(recheck)

            val pngBytes = withTimeoutOrNull(4500L) {
                renderHtmlToPngBytes(context.applicationContext, html)
            } ?: return@withLock null

            withContext(Dispatchers.IO) {
                runCatching {
                    val dir = templateThumbnailDir(context).apply { mkdirs() }
                    val target = templateThumbnailFile(context, templateId)
                    val tmp = File(dir, "${target.name}.tmp")
                    tmp.writeBytes(pngBytes)
                    if (!tmp.renameTo(target)) {
                        target.writeBytes(pngBytes)
                        tmp.delete()
                    }
                    target
                }.getOrNull()
            }
        }
    }

    fun notifyUpdated() {
        _revision.value++
    }

    suspend fun renderAndSaveThumbnail(
        context: Context,
        projectId: Long,
        html: String,
    ): File? {
        if (projectId <= 0L || html.isBlank()) return null
        return renderMutex.withLock {
            val pngBytes = withTimeoutOrNull(4500L) {
                renderHtmlToPngBytes(context.applicationContext, html)
            } ?: return@withLock null

            withContext(Dispatchers.IO) {
                runCatching {
                    val dir = thumbnailDir(context).apply { mkdirs() }
                    val target = File(dir, "$projectId.png")
                    val tmp = File(dir, "$projectId.png.tmp")
                    tmp.writeBytes(pngBytes)
                    if (!tmp.renameTo(target)) {
                        target.writeBytes(pngBytes)
                        tmp.delete()
                    }
                    _revision.value++
                    target
                }.getOrNull()
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun renderHtmlToPngBytes(context: Context, html: String): ByteArray? =
        withContext(Dispatchers.Main) {
            var webView: WebView? = null
            try {
                val created = runCatching { WebView(context) }.getOrNull() ?: return@withContext null
                webView = created
                created.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                created.settings.apply {
                    javaScriptEnabled = false
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    blockNetworkLoads = true
                    loadsImagesAutomatically = false
                    allowFileAccess = false
                }
                created.measure(
                    View.MeasureSpec.makeMeasureSpec(RENDER_WIDTH_PX, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(RENDER_HEIGHT_PX, View.MeasureSpec.EXACTLY),
                )
                created.layout(0, 0, RENDER_WIDTH_PX, RENDER_HEIGHT_PX)

                withTimeoutOrNull(2800L) {
                    suspendCancellableCoroutine<Unit> { cont ->
                        created.webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (cont.isActive) cont.resume(Unit)
                            }
                        }
                        created.loadDataWithBaseURL(
                            "https://webforge.app/",
                            html,
                            "text/html",
                            "utf-8",
                            null,
                        )
                    }
                }
                delay(120L)

                val fullBmp = Bitmap.createBitmap(RENDER_WIDTH_PX, RENDER_HEIGHT_PX, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(fullBmp)
                created.draw(canvas)

                val scaled = Bitmap.createScaledBitmap(fullBmp, THUMB_WIDTH_PX, THUMB_HEIGHT_PX, true)
                if (scaled !== fullBmp) fullBmp.recycle()

                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
                scaled.recycle()
                val bytes = out.toByteArray()
                bytes.takeIf { it.isNotEmpty() }
            } catch (_: Throwable) {
                null
            } finally {
                runCatching {
                    webView?.stopLoading()
                    webView?.destroy()
                }
            }
        }
}
