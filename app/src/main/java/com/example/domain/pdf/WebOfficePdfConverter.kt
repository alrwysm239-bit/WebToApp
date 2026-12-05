package com.example.domain.pdf

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ConvertedPdfResult(
    val fileName: String,
    val bytes: ByteArray,
    val pageCount: Int,
)

object WebOfficePdfConverter {

    private data class DocBlock(
        val text: String,
        val isHeading: Boolean = false,
        val isCode: Boolean = false,
        val isListItem: Boolean = false,
    )

    fun convertHtmlToPdf(
        title: String,
        html: String,
        isRtl: Boolean = htmlLooksRtl(html),
    ): ConvertedPdfResult {
        val docTitle = title.ifBlank { extractHtmlTitle(html) }.ifBlank { "WebForge Document" }
        val blocks = parseHtmlToBlocks(html, docTitle)
        return renderBlocksToPdf(
            title = docTitle,
            blocks = blocks,
            isRtl = isRtl,
            fileBaseName = sanitizePdfBaseName(docTitle),
        )
    }

    fun convertTextToPdf(
        title: String,
        bodyText: String,
        isRtl: Boolean = containsArabicOrRtl(title + bodyText),
    ): ConvertedPdfResult {
        val docTitle = title.ifBlank { "Document" }
        val blocks = bodyText
            .replace("\r\n", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { line ->
                when {
                    line.startsWith("# ") -> DocBlock(line.removePrefix("# ").trim(), isHeading = true)
                    line.startsWith("## ") -> DocBlock(line.removePrefix("## ").trim(), isHeading = true)
                    line.startsWith("- ") || line.startsWith("* ") -> DocBlock("• " + line.drop(2).trim(), isListItem = true)
                    else -> DocBlock(line)
                }
            }
            .ifEmpty { listOf(DocBlock(docTitle)) }
        return renderBlocksToPdf(
            title = docTitle,
            blocks = blocks,
            isRtl = isRtl,
            fileBaseName = sanitizePdfBaseName(docTitle),
        )
    }

    private fun renderBlocksToPdf(
        title: String,
        blocks: List<DocBlock>,
        isRtl: Boolean,
        fileBaseName: String,
    ): ConvertedPdfResult {
        // A4 at 72 DPI: 595 x 842 points
        val pageWidth = 595
        val pageHeight = 842
        val marginH = 44f
        val marginTop = 54f
        val marginBottom = 46f
        val contentWidth = (pageWidth - marginH * 2).toInt()
        val usableBottom = pageHeight - marginBottom

        val pdf = PdfDocument()
        var pageCount = 0

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18153A")
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5B5E82")
            textSize = 9.5f
        }
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3B28CC")
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E2035")
            textSize = 11.2f
        }
        val codePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.8f
            typeface = Typeface.MONOSPACE
        }
        val codeBgPaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            style = Paint.Style.FILL
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 9f
        }

        val timestampStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val dirHeuristic = if (isRtl) TextDirectionHeuristics.ANYRTL_LTR else TextDirectionHeuristics.FIRSTSTRONG_LTR
        val alignment = if (isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL

        fun makeLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(100))
                .setAlignment(alignment)
                .setTextDirection(dirHeuristic)
                .setLineSpacing(2.5f, 1.15f)
                .setIncludePad(true)
                .build()
        }

        fun startPage(isFirst: Boolean): Pair<PdfDocument.Page, Float> {
            pageCount++
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageCount).create()
            val page = pdf.startPage(info)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            var y = marginTop
            if (isFirst) {
                val titleLayout = makeLayout(title, titlePaint, contentWidth)
                canvas.save()
                canvas.translate(marginH, y)
                titleLayout.draw(canvas)
                canvas.restore()
                y += titleLayout.height + 6f

                val sub = "Web Office PDF • $timestampStr"
                canvas.drawText(sub, marginH, y + 10f, subtitlePaint)
                y += 18f
                canvas.drawLine(marginH, y, pageWidth - marginH, y, dividerPaint)
                y += 14f
            }
            return page to y
        }

        fun finishPage(page: PdfDocument.Page, num: Int) {
            val canvas = page.canvas
            val footerY = pageHeight - 24f
            canvas.drawLine(marginH, footerY - 12f, pageWidth - marginH, footerY - 12f, dividerPaint)
            canvas.drawText(title.take(48), marginH, footerY, footerPaint)
            val pageLabel = "Page $num"
            val lblW = footerPaint.measureText(pageLabel)
            canvas.drawText(pageLabel, pageWidth - marginH - lblW, footerY, footerPaint)
            pdf.finishPage(page)
        }

        var currentPage: PdfDocument.Page? = null
        var cursorY = marginTop

        try {
            val first = startPage(isFirst = true)
            currentPage = first.first
            cursorY = first.second

            blocks.forEach { block ->
                val clean = block.text.trim()
                if (clean.isEmpty()) return@forEach
                val paint = when {
                    block.isHeading -> headingPaint
                    block.isCode -> codePaint
                    else -> bodyPaint
                }
                val padX = if (block.isCode) 10 else 0
                val layout = makeLayout(clean, paint, contentWidth - padX * 2)
                val blockH = layout.height.toFloat() + if (block.isHeading) 8f else 6f

                if (cursorY + blockH > usableBottom) {
                    currentPage?.let { finishPage(it, pageCount) }
                    val next = startPage(isFirst = false)
                    currentPage = next.first
                    cursorY = next.second
                }

                val canvas = currentPage!!.canvas
                if (block.isCode) {
                    canvas.drawRoundRect(
                        marginH,
                        cursorY - 2f,
                        pageWidth - marginH,
                        cursorY + layout.height + 6f,
                        6f,
                        6f,
                        codeBgPaint,
                    )
                }
                canvas.save()
                canvas.translate(marginH + padX, cursorY)
                layout.draw(canvas)
                canvas.restore()
                cursorY += layout.height.toFloat() + if (block.isHeading) 8f else if (block.isCode) 12f else 6f
            }
            currentPage?.let { finishPage(it, pageCount) }
            currentPage = null
        } catch (_: Throwable) {
            currentPage?.let { page -> runCatching { pdf.finishPage(page) } }
        }

        val baos = ByteArrayOutputStream()
        runCatching { pdf.writeTo(baos) }
        runCatching { pdf.close() }

        val finalBytes = baos.toByteArray().let { generated ->
            if (generated.size >= 32 && String(generated.take(5).toByteArray(), Charsets.US_ASCII) == "%PDF-") {
                generated
            } else {
                buildMinimalAsciiFallbackPdf(title, blocks.map { it.text })
            }
        }
        return ConvertedPdfResult(
            fileName = "$fileBaseName.pdf",
            bytes = finalBytes,
            pageCount = pageCount.coerceAtLeast(1),
        )
    }

    private fun parseHtmlToBlocks(html: String, fallbackTitle: String): List<DocBlock> {
        val stripped = html
            .replace(Regex("(?is)<(script|style|noscript|svg)[^>]*>.*?</\\1>"), "\n")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)<h[1-3][^>]*>(.*?)</h[1-3]>")) { m ->
                "\n@@H@@" + decodeEntities(m.groupValues[1].replace(Regex("<[^>]+>"), " ")) + "\n"
            }
            .replace(Regex("(?i)<li[^>]*>(.*?)</li>")) { m ->
                "\n@@LI@@" + decodeEntities(m.groupValues[1].replace(Regex("<[^>]+>"), " ")) + "\n"
            }
            .replace(Regex("(?is)<pre[^>]*>(.*?)</pre>")) { m ->
                "\n@@CODE@@" + decodeEntities(m.groupValues[1].replace(Regex("<[^>]+>"), " ")) + "\n"
            }
            .replace(Regex("(?i)</(p|div|section|article|header|footer|tr|h[4-6])>"), "\n")
            .replace(Regex("<[^>]+>"), " ")

        val blocks = stripped
            .split("\n")
            .map { line -> decodeEntities(line).replace(Regex("[ \\t]+"), " ").trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { line ->
                when {
                    line.startsWith("@@H@@") -> line.removePrefix("@@H@@").trim().takeIf { it.isNotEmpty() }?.let { DocBlock(it, isHeading = true) }
                    line.startsWith("@@LI@@") -> line.removePrefix("@@LI@@").trim().takeIf { it.isNotEmpty() }?.let { DocBlock("• $it", isListItem = true) }
                    line.startsWith("@@CODE@@") -> line.removePrefix("@@CODE@@").trim().takeIf { it.isNotEmpty() }?.let { DocBlock(it, isCode = true) }
                    else -> DocBlock(line)
                }
            }
        return blocks.ifEmpty { listOf(DocBlock(fallbackTitle, isHeading = true)) }
    }

    private fun extractHtmlTitle(html: String): String {
        val m = Regex("(?is)<title[^>]*>(.*?)</title>").find(html)
        return decodeEntities(m?.groupValues?.getOrNull(1).orEmpty()).trim()
    }

    private fun htmlLooksRtl(html: String): Boolean {
        if (html.contains("dir=\"rtl\"", ignoreCase = true) || html.contains("dir='rtl'", ignoreCase = true)) return true
        return containsArabicOrRtl(html.take(2000))
    }

    private fun containsArabicOrRtl(text: String): Boolean =
        text.any { ch -> ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' || ch in '\uFB50'..'\uFDFF' || ch in '\uFE70'..'\uFEFF' }

    private fun decodeEntities(s: String): String = s
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")

    private fun sanitizePdfBaseName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("[^A-Za-z0-9_\\-\\u0600-\\u06FF ]"), "")
            .replace(Regex("\\s+"), "_")
            .take(40)
            .ifBlank { "document" }
        return if (cleaned.all { it.code < 128 }) cleaned else "webforge_document"
    }

    private fun buildMinimalAsciiFallbackPdf(title: String, lines: List<String>): ByteArray {
        val safeLines = (listOf(title) + lines).map { l ->
            l.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)").filter { it.code in 32..126 }
                .ifBlank { "Document" }
                .take(80)
        }.take(28)
        val content = buildString {
            append("BT\n/F1 12 Tf\n50 780 Td\n")
            safeLines.forEachIndexed { idx, line ->
                if (idx > 0) append("0 -22 Td\n")
                append("($line) Tj\n")
            }
            append("ET\n")
        }
        val obj1 = "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n"
        val obj2 = "2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n"
        val obj3 = "3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >> endobj\n"
        val obj4 = "4 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n"
        val obj5 = "5 0 obj << /Length ${content.toByteArray(Charsets.US_ASCII).size} >>\nstream\n$content\nendstream endobj\n"
        val header = "%PDF-1.4\n"
        val o1 = header.length
        val o2 = o1 + obj1.length
        val o3 = o2 + obj2.length
        val o4 = o3 + obj3.length
        val o5 = o4 + obj4.length
        val xref = o5 + obj5.length
        val trailer = buildString {
            append("xref\n0 6\n0000000000 65535 f \n")
            listOf(o1, o2, o3, o4, o5).forEach { off -> append(String.format(Locale.US, "%010d 00000 n \n", off)) }
            append("trailer << /Size 6 /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        }
        return (header + obj1 + obj2 + obj3 + obj4 + obj5 + trailer).toByteArray(Charsets.US_ASCII)
    }
}
