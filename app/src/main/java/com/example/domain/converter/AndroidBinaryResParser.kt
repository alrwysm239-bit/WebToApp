package com.example.domain.converter

import com.example.data.model.ProjectAsset
import com.example.domain.HtmlToolkit
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

data class ParsedResourceTable(
    val packageName: String = "",
    val stringsById: Map<Int, String> = emptyMap(),
    val colorsById: Map<Int, String> = emptyMap(),
    val dimensById: Map<Int, String> = emptyMap(),
    val resourceNamesById: Map<Int, String> = emptyMap(),
    val stringsByLocale: Map<String, Map<String, String>> = emptyMap(),
) {
    val totalStringsCount: Int
        get() = maxOf(stringsById.size, stringsByLocale.values.sumOf { it.size })

    fun resolveString(refOrRaw: String?): String? {
        val raw = refOrRaw?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val id = parseResId(raw) ?: return raw.takeIf { !it.startsWith("@") }
        return stringsById[id]
    }

    fun resolveColor(refOrRaw: String?): String? {
        val raw = refOrRaw?.trim().orEmpty()
        if (raw.isEmpty()) return null
        if (raw.startsWith("#")) return AndroidBinaryResParser.normalizeHexColor(raw)
        val id = parseResId(raw) ?: return null
        return colorsById[id]
    }

    fun resolveDimen(refOrRaw: String?): String? {
        val raw = refOrRaw?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val id = parseResId(raw) ?: return raw.takeIf { !it.startsWith("@") }
        return dimensById[id]
    }

    fun resolveResourceName(refOrRaw: String?): String? {
        val id = parseResId(refOrRaw?.trim().orEmpty()) ?: return null
        return resourceNamesById[id]
    }

    private fun parseResId(raw: String): Int? {
        if (!raw.startsWith("@0x", true) && !raw.startsWith("@7f", true) && !raw.startsWith("@")) return null
        val hex = raw.removePrefix("@").removePrefix("0x").removePrefix("0X")
        return hex.toLongOrNull(16)?.toInt()
    }
}

data class AxmlAttrValue(
    val name: String,
    val resId: Int,
    val rawString: String,
    val dataType: Int,
    val data: Int,
) {
    fun asRefOrString(resTable: ParsedResourceTable?): String {
        if (rawString.isNotBlank() && !rawString.startsWith("@")) return rawString
        val idRef = when (dataType) {
            0x01 -> "@0x${(data.toLong() and 0xFFFFFFFFL).toString(16)}"
            0x1C, 0x1D, 0x1E, 0x1F -> AndroidBinaryResParser.argbIntToCssColor(data)
            0x05 -> AndroidBinaryResParser.decodeComplexDimen(data)
            0x10 -> data.toString()
            0x12 -> if (data != 0) "true" else "false"
            else -> rawString
        }
        if (resTable != null && dataType == 0x01) {
            resTable.stringsById[data]?.let { return it }
            resTable.colorsById[data]?.let { return it }
            resTable.dimensById[data]?.let { return it }
            resTable.resourceNamesById[data]?.let { return "@$it" }
        }
        return idRef
    }
}

data class AxmlNode(
    val tag: String,
    val attributes: Map<String, AxmlAttrValue> = emptyMap(),
    val children: List<AxmlNode> = emptyList(),
) {
    fun attr(name: String, resTable: ParsedResourceTable? = null): String? {
        val v = attributes[name] ?: attributes.entries.firstOrNull {
            it.key.substringAfterLast(':').equals(name, ignoreCase = true)
        }?.value ?: return null
        return v.asRefOrString(resTable).takeIf { it.isNotBlank() }
    }
}

data class ReconstructedUiOutput(
    val hubHtml: String,
    val assets: List<ProjectAsset>,
    val screensCount: Int,
    val xmlLayoutsCount: Int,
    val svgCount: Int,
)

object AndroidBinaryResParser {

    private val ANDROID_ATTR_RES_MAP = mapOf(
        0x01010002 to "icon",
        0x01010003 to "name",
        0x01010095 to "textSize",
        0x01010097 to "textStyle",
        0x01010098 to "textColor",
        0x010100af to "gravity",
        0x010100c4 to "orientation",
        0x010100d0 to "id",
        0x010100d4 to "background",
        0x010100d5 to "padding",
        0x010100d6 to "paddingLeft",
        0x010100d7 to "paddingTop",
        0x010100d8 to "paddingRight",
        0x010100d9 to "paddingBottom",
        0x010100f4 to "layout_width",
        0x010100f5 to "layout_height",
        0x010100f6 to "layout_margin",
        0x01010119 to "src",
        0x01010121 to "tint",
        0x0101014f to "text",
        0x01010150 to "hint",
        0x01010155 to "width",
        0x01010159 to "height",
        0x01010220 to "inputType",
        0x01010403 to "fillColor",
        0x01010404 to "pathData",
        0x01010405 to "fillAlpha",
        0x01010406 to "strokeColor",
        0x01010407 to "strokeWidth",
        0x01010408 to "strokeAlpha",
        0x01010409 to "viewportWidth",
        0x0101040a to "viewportHeight",
        0x0101040b to "translateX",
        0x0101040c to "translateY",
        0x0101040d to "scaleX",
        0x0101040e to "scaleY",
        0x0101040f to "rotation",
        0x0101051e to "fillType",
        0x010104c1 to "backgroundTint",
    )

    private const val MAX_ARSC_ENTRIES = 12000

    fun parseResourcesArsc(bytes: ByteArray): ParsedResourceTable {
        if (bytes.size < 16) return ParsedResourceTable()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val chunkType = buf.getShort(0).toInt() and 0xFFFF
        if (chunkType != 0x0002) return ParsedResourceTable()
        val tableHeaderSize = (buf.getShort(2).toInt() and 0xFFFF).coerceAtLeast(12)
        val totalSize = buf.getInt(4).coerceIn(0, bytes.size)

        var globalStringPool = emptyList<String>()
        var offset = tableHeaderSize
        var pkgName = ""
        val stringsById = LinkedHashMap<Int, String>()
        val colorsById = LinkedHashMap<Int, String>()
        val dimensById = LinkedHashMap<Int, String>()
        val resourceNamesById = LinkedHashMap<Int, String>()
        val rawRefsById = LinkedHashMap<Int, Int>()
        val stringsByLocale = LinkedHashMap<String, MutableMap<String, String>>()

        while (offset + 8 <= totalSize) {
            val cType = buf.getShort(offset).toInt() and 0xFFFF
            val cHdrSize = (buf.getShort(offset + 2).toInt() and 0xFFFF).coerceAtLeast(8)
            val cSize = buf.getInt(offset + 4)
            if (cSize < 8 || offset + cSize > totalSize) break

            when (cType) {
                0x0001 -> {
                    if (globalStringPool.isEmpty()) {
                        globalStringPool = parseStringPool(bytes, offset, cSize, maxStrings = 30000)
                    }
                }
                0x0200 -> {
                    val parsedPkg = parseArscPackage(
                        bytes = bytes,
                        buf = buf,
                        pkgStart = offset,
                        pkgHdrSize = cHdrSize,
                        pkgSize = cSize,
                        globalPool = globalStringPool,
                        stringsById = stringsById,
                        colorsById = colorsById,
                        dimensById = dimensById,
                        resourceNamesById = resourceNamesById,
                        rawRefsById = rawRefsById,
                        stringsByLocale = stringsByLocale,
                    )
                    if (pkgName.isBlank() && parsedPkg.isNotBlank()) {
                        pkgName = parsedPkg
                    }
                }
            }
            offset += cSize
        }

        // Resolve 1-2 hop reference chains cleanly
        repeat(2) {
            for ((resId, targetId) in rawRefsById) {
                if (resId !in stringsById && targetId in stringsById) {
                    stringsById[resId] = stringsById.getValue(targetId)
                }
                if (resId !in colorsById && targetId in colorsById) {
                    colorsById[resId] = colorsById.getValue(targetId)
                }
                if (resId !in dimensById && targetId in dimensById) {
                    dimensById[resId] = dimensById.getValue(targetId)
                }
            }
        }

        return ParsedResourceTable(
            packageName = pkgName,
            stringsById = stringsById,
            colorsById = colorsById,
            dimensById = dimensById,
            resourceNamesById = resourceNamesById,
            stringsByLocale = stringsByLocale,
        )
    }

    private fun parseArscPackage(
        bytes: ByteArray,
        buf: ByteBuffer,
        pkgStart: Int,
        pkgHdrSize: Int,
        pkgSize: Int,
        globalPool: List<String>,
        stringsById: MutableMap<Int, String>,
        colorsById: MutableMap<Int, String>,
        dimensById: MutableMap<Int, String>,
        resourceNamesById: MutableMap<Int, String>,
        rawRefsById: MutableMap<Int, Int>,
        stringsByLocale: MutableMap<String, MutableMap<String, String>>,
    ): String {
        if (pkgStart + 268 > pkgStart + pkgSize) return ""
        val packageId = buf.getInt(pkgStart + 8) and 0xFF
        val pkgNameChars = CharArray(128)
        var nameLen = 0
        for (i in 0 until 128) {
            val ch = buf.getShort(pkgStart + 12 + i * 2).toInt() and 0xFFFF
            if (ch == 0) break
            pkgNameChars[nameLen++] = ch.toChar()
        }
        val pkgName = String(pkgNameChars, 0, nameLen)
        val typeStringsRel = buf.getInt(pkgStart + 268)
        val keyStringsRel = buf.getInt(pkgStart + 276)

        var typePool = emptyList<String>()
        var keyPool = emptyList<String>()
        if (typeStringsRel > 0 && pkgStart + typeStringsRel + 8 <= pkgStart + pkgSize) {
            val tSize = buf.getInt(pkgStart + typeStringsRel + 4)
            typePool = parseStringPool(bytes, pkgStart + typeStringsRel, tSize, maxStrings = 512)
        }
        if (keyStringsRel > 0 && pkgStart + keyStringsRel + 8 <= pkgStart + pkgSize) {
            val kSize = buf.getInt(pkgStart + keyStringsRel + 4)
            keyPool = parseStringPool(bytes, pkgStart + keyStringsRel, kSize, maxStrings = 30000)
        }

        var cursor = pkgStart + pkgHdrSize
        val pkgEnd = pkgStart + pkgSize
        var parsedEntries = 0

        while (cursor + 8 <= pkgEnd && parsedEntries < MAX_ARSC_ENTRIES) {
            val cType = buf.getShort(cursor).toInt() and 0xFFFF
            val cHdrSize = (buf.getShort(cursor + 2).toInt() and 0xFFFF).coerceAtLeast(8)
            val cSize = buf.getInt(cursor + 4)
            if (cSize < 8 || cursor + cSize > pkgEnd) break

            if (cType == 0x0201 && cursor + 24 <= pkgEnd) {
                val typeId = buf.get(cursor + 8).toInt() and 0xFF
                val flags = buf.get(cursor + 9).toInt() and 0xFF
                val entryCount = buf.getInt(cursor + 12).coerceIn(0, MAX_ARSC_ENTRIES)
                val entriesStart = buf.getInt(cursor + 16)
                val configLocale = readConfigLocale(bytes, cursor + 20, cHdrSize - 20)
                val typeName = typePool.getOrNull(typeId - 1).orEmpty().ifBlank { "res" }
                val isSparse = (flags and 0x01) != 0
                val offsetsBase = cursor + cHdrSize
                val dataBase = cursor + entriesStart

                for (i in 0 until entryCount) {
                    if (parsedEntries >= MAX_ARSC_ENTRIES) break
                    val entryIndex: Int
                    val entryRelOffset: Int
                    if (isSparse) {
                        val sOff = offsetsBase + i * 4
                        if (sOff + 4 > dataBase || sOff + 4 > cursor + cSize) break
                        entryIndex = buf.getShort(sOff).toInt() and 0xFFFF
                        entryRelOffset = (buf.getShort(sOff + 2).toInt() and 0xFFFF) * 4
                    } else {
                        val oOff = offsetsBase + i * 4
                        if (oOff + 4 > cursor + cSize) break
                        entryIndex = i
                        val rawOff = buf.getInt(oOff)
                        if (rawOff == -1) continue
                        entryRelOffset = rawOff
                    }

                    val ePos = dataBase + entryRelOffset
                    if (ePos < dataBase || ePos + 8 > cursor + cSize) continue

                    val entryHdrSize = buf.getShort(ePos).toInt() and 0xFFFF
                    val entryFlags = buf.getShort(ePos + 2).toInt() and 0xFFFF
                    val keyIdx = buf.getInt(ePos + 4)
                    val entryKey = keyPool.getOrNull(keyIdx).orEmpty()
                    val resId = (packageId shl 24) or (typeId shl 16) or (entryIndex and 0xFFFF)
                    if (entryKey.isNotBlank()) {
                        resourceNamesById.putIfAbsent(resId, "$typeName/$entryKey")
                    }

                    val isComplex = (entryFlags and 0x0001) != 0
                    if (!isComplex) {
                        val vPos = ePos + entryHdrSize.coerceAtLeast(8)
                        if (vPos + 8 <= cursor + cSize) {
                            val dataType = buf.get(vPos + 3).toInt() and 0xFF
                            val dataVal = buf.getInt(vPos + 4)
                            parsedEntries++
                            when (dataType) {
                                0x03 -> {
                                    val str = globalPool.getOrNull(dataVal)
                                    if (!str.isNullOrBlank()) {
                                        if (configLocale == "default" || resId !in stringsById) {
                                            stringsById[resId] = str
                                        }
                                        if (typeName == "string" && entryKey.isNotBlank()) {
                                            stringsByLocale.getOrPut(configLocale) { LinkedHashMap() }[entryKey] = str
                                        }
                                    }
                                }
                                0x01 -> rawRefsById.putIfAbsent(resId, dataVal)
                                0x1C, 0x1D, 0x1E, 0x1F -> {
                                    if (configLocale == "default" || resId !in colorsById) {
                                        colorsById[resId] = argbIntToCssColor(dataVal)
                                    }
                                }
                                0x05 -> {
                                    if (configLocale == "default" || resId !in dimensById) {
                                        dimensById[resId] = decodeComplexDimen(dataVal)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            cursor += cSize
        }
        return pkgName
    }

    private fun readConfigLocale(bytes: ByteArray, configStart: Int, availableBytes: Int): String {
        if (availableBytes < 16 || configStart + 16 > bytes.size) return "default"
        val l0 = bytes[configStart + 8].toInt() and 0xFF
        val l1 = bytes[configStart + 9].toInt() and 0xFF
        if (l0 == 0 && l1 == 0) return "default"
        val lang = if (l0 in 0x61..0x7A && l1 in 0x61..0x7A) {
            String(byteArrayOf(l0.toByte(), l1.toByte()), Charsets.US_ASCII)
        } else {
            return "default"
        }
        val c0 = bytes[configStart + 10].toInt() and 0xFF
        val c1 = bytes[configStart + 11].toInt() and 0xFF
        return if (c0 in 0x41..0x5A && c1 in 0x41..0x5A) {
            "$lang-${String(byteArrayOf(c0.toByte(), c1.toByte()), Charsets.US_ASCII)}"
        } else {
            lang
        }
    }

    fun parseXmlDocument(bytes: ByteArray): AxmlNode? {
        if (bytes.size < 8) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val firstType = buf.getShort(0).toInt() and 0xFFFF
        if (firstType == 0x0003) {
            return parseBinaryAxmlTree(bytes)
        }
        val text = runCatching { bytes.toString(Charsets.UTF_8) }.getOrNull() ?: return null
        if (!text.contains('<')) return null
        return parsePlainTextXmlTree(text)
    }

    private fun parseBinaryAxmlTree(bytes: ByteArray): AxmlNode? {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val totalSize = buf.getInt(4).coerceIn(8, bytes.size)
        var offset = 8
        var strings = emptyList<String>()
        var resMapIds = IntArray(0)
        val stack = ArrayDeque<MutableAxmlNode>()
        var root: AxmlNode? = null

        while (offset + 8 <= totalSize) {
            val cType = buf.getShort(offset).toInt() and 0xFFFF
            val cHdrSize = buf.getShort(offset + 2).toInt() and 0xFFFF
            val cSize = buf.getInt(offset + 4)
            if (cSize < 8 || offset + cSize > totalSize) break

            when (cType) {
                0x0001 -> strings = parseStringPool(bytes, offset, cSize, maxStrings = 20000)
                0x0180 -> {
                    val count = ((cSize - cHdrSize) / 4).coerceIn(0, 4096)
                    resMapIds = IntArray(count) { idx ->
                        buf.getInt(offset + cHdrSize + idx * 4)
                    }
                }
                0x0102 -> {
                    if (offset + cHdrSize + 20 <= offset + cSize) {
                        val nameIdx = buf.getInt(offset + 20)
                        val attrStart = (buf.getShort(offset + 24).toInt() and 0xFFFF)
                        val attrSize = (buf.getShort(offset + 26).toInt() and 0xFFFF).coerceAtLeast(20)
                        val attrCount = (buf.getShort(offset + 28).toInt() and 0xFFFF).coerceIn(0, 128)
                        val tag = strings.getOrNull(nameIdx).orEmpty()
                        val attrsBase = offset + 16 + attrStart
                        val attrs = LinkedHashMap<String, AxmlAttrValue>()

                        for (i in 0 until attrCount) {
                            val aOff = attrsBase + i * attrSize
                            if (aOff + 20 > offset + cSize) break
                            val attrNameIdx = buf.getInt(aOff + 4)
                            val rawValIdx = buf.getInt(aOff + 8)
                            val dataType = buf.get(aOff + 15).toInt() and 0xFF
                            val data = buf.getInt(aOff + 16)
                            val resId = if (attrNameIdx in resMapIds.indices) resMapIds[attrNameIdx] else 0
                            val rawName = strings.getOrNull(attrNameIdx).orEmpty().ifBlank {
                                ANDROID_ATTR_RES_MAP[resId].orEmpty()
                            }
                            if (rawName.isNotBlank()) {
                                val rawStr = when {
                                    rawValIdx >= 0 && rawValIdx < strings.size -> strings[rawValIdx]
                                    dataType == 0x03 && data >= 0 && data < strings.size -> strings[data]
                                    else -> ""
                                }
                                attrs[rawName] = AxmlAttrValue(
                                    name = rawName,
                                    resId = resId,
                                    rawString = rawStr,
                                    dataType = dataType,
                                    data = data,
                                )
                            }
                        }
                        if (tag.isNotBlank()) {
                            stack.addLast(MutableAxmlNode(tag, attrs))
                        }
                    }
                }
                0x0103 -> {
                    if (stack.isNotEmpty()) {
                        val finished = stack.removeLast().toImmutable()
                        if (stack.isEmpty()) {
                            if (root == null) root = finished
                        } else {
                            stack.last().children.add(finished)
                        }
                    }
                }
            }
            offset += cSize
        }

        while (stack.isNotEmpty()) {
            val finished = stack.removeLast().toImmutable()
            if (stack.isEmpty()) {
                if (root == null) root = finished
            } else {
                stack.last().children.add(finished)
            }
        }
        return root
    }

    private fun parsePlainTextXmlTree(xml: String): AxmlNode? = runCatching {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))
        val stack = ArrayDeque<MutableAxmlNode>()
        var root: AxmlNode? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val attrs = LinkedHashMap<String, AxmlAttrValue>()
                    for (i in 0 until parser.attributeCount) {
                        val rawName = parser.getAttributeName(i).substringAfterLast(':')
                        val v = parser.getAttributeValue(i).orEmpty()
                        attrs[rawName] = AxmlAttrValue(
                            name = rawName,
                            resId = 0,
                            rawString = v,
                            dataType = if (v.startsWith("@0x", true)) 0x01 else 0x03,
                            data = if (v.startsWith("@0x", true)) {
                                v.removePrefix("@0x").toLongOrNull(16)?.toInt() ?: 0
                            } else 0,
                        )
                    }
                    stack.addLast(MutableAxmlNode(parser.name.orEmpty(), attrs))
                }
                XmlPullParser.END_TAG -> {
                    if (stack.isNotEmpty()) {
                        val finished = stack.removeLast().toImmutable()
                        if (stack.isEmpty()) {
                            if (root == null) root = finished
                        } else {
                            stack.last().children.add(finished)
                        }
                    }
                }
            }
            event = parser.next()
        }
        root
    }.getOrNull()

    fun vectorDrawableToSvg(node: AxmlNode, resTable: ParsedResourceTable): String? {
        if (!node.tag.equals("vector", ignoreCase = true)) return null
        val vw = node.attr("viewportWidth", resTable)?.toFloatOrNull() ?: 24f
        val vh = node.attr("viewportHeight", resTable)?.toFloatOrNull() ?: 24f
        val wAttr = node.attr("width", resTable)?.replace(Regex("[a-zA-Z]+"), "")?.toFloatOrNull() ?: vw
        val hAttr = node.attr("height", resTable)?.replace(Regex("[a-zA-Z]+"), "")?.toFloatOrNull() ?: vh

        val body = StringBuilder()
        fun renderNode(cur: AxmlNode) {
            when (cur.tag.lowercase(Locale.US)) {
                "group" -> {
                    val tx = cur.attr("translateX", resTable)?.toFloatOrNull() ?: 0f
                    val ty = cur.attr("translateY", resTable)?.toFloatOrNull() ?: 0f
                    val rot = cur.attr("rotation", resTable)?.toFloatOrNull() ?: 0f
                    val sx = cur.attr("scaleX", resTable)?.toFloatOrNull() ?: 1f
                    val sy = cur.attr("scaleY", resTable)?.toFloatOrNull() ?: 1f
                    val px = cur.attr("pivotX", resTable)?.toFloatOrNull() ?: 0f
                    val py = cur.attr("pivotY", resTable)?.toFloatOrNull() ?: 0f
                    val transforms = buildList {
                        if (tx != 0f || ty != 0f) add("translate($tx $ty)")
                        if (rot != 0f) add("rotate($rot $px $py)")
                        if (sx != 1f || sy != 1f) add("scale($sx $sy)")
                    }.joinToString(" ")
                    if (transforms.isNotEmpty()) body.append("<g transform=\"").append(transforms).append("\">")
                    else body.append("<g>")
                    cur.children.forEach(::renderNode)
                    body.append("</g>")
                }
                "path" -> {
                    val d = cur.attr("pathData", resTable)?.trim().orEmpty()
                    if (d.isBlank()) return
                    val fillColorRaw = cur.attr("fillColor", resTable)
                    val resolvedFill = resTable.resolveColor(fillColorRaw) ?: normalizeHexColor(fillColorRaw ?: "#000000")
                    val strokeColorRaw = cur.attr("strokeColor", resTable)
                    val resolvedStroke = strokeColorRaw?.let { resTable.resolveColor(it) ?: normalizeHexColor(it) }
                    val strokeWidth = cur.attr("strokeWidth", resTable)
                    val fillAlpha = cur.attr("fillAlpha", resTable)
                    val fillType = cur.attr("fillType", resTable)

                    body.append("<path d=\"").append(HtmlToolkit.escapeHtml(d)).append("\"")
                    body.append(" fill=\"").append(HtmlToolkit.escapeHtml(resolvedFill)).append("\"")
                    if (resolvedStroke != null) {
                        body.append(" stroke=\"").append(HtmlToolkit.escapeHtml(resolvedStroke)).append("\"")
                    }
                    if (!strokeWidth.isNullOrBlank()) {
                        body.append(" stroke-width=\"").append(HtmlToolkit.escapeHtml(strokeWidth)).append("\"")
                    }
                    if (!fillAlpha.isNullOrBlank()) {
                        body.append(" fill-opacity=\"").append(HtmlToolkit.escapeHtml(fillAlpha)).append("\"")
                    }
                    if (fillType.equals("evenOdd", ignoreCase = true) || fillType == "1") {
                        body.append(" fill-rule=\"evenodd\"")
                    }
                    body.append(" />")
                }
                else -> cur.children.forEach(::renderNode)
            }
        }
        node.children.forEach(::renderNode)
        if (body.isEmpty()) return null
        return """<svg xmlns="http://www.w3.org/2000/svg" width="${wAttr.toInt()}" height="${hAttr.toInt()}" viewBox="0 0 $vw $vh">$body</svg>"""
    }

    fun reconstructMultiScreenUi(
        appName: String,
        packageName: String,
        versionName: String,
        versionCode: Int,
        framework: String,
        permissions: List<String>,
        activities: List<String>,
        iconBase64: String?,
        layouts: List<Pair<String, AxmlNode>>,
        resTable: ParsedResourceTable,
        mediaAssetPaths: List<String>,
        svgAssetPaths: List<String>,
        fontAssetPaths: List<String>,
        isRtl: Boolean,
    ): ReconstructedUiOutput {
        val dir = if (isRtl) "rtl" else "ltr"
        val lang = if (isRtl) "ar" else "en"
        val safeName = HtmlToolkit.escapeHtml(appName)
        val safePkg = HtmlToolkit.escapeHtml(packageName)

        // Prioritize real activity / fragment / main screens cleanly up to 14
        val sortedLayouts = layouts.sortedWith(
            compareBy<Pair<String, AxmlNode>> { (name, _) ->
                when {
                    name.contains("activity_main", true) || name.equals("main", true) -> 0
                    name.startsWith("activity_", true) -> 1
                    name.startsWith("fragment_", true) -> 2
                    name.startsWith("content_", true) -> 3
                    name.startsWith("dialog_", true) -> 5
                    else -> 4
                }
            }.thenBy { it.first },
        ).take(14)

        val assets = mutableListOf<ProjectAsset>()

        // Shared CSS supporting linear, constraint, cards, forms, recycler lists & RTL
        val firstFont = fontAssetPaths.firstOrNull()
        val fontFaceRule = if (firstFont != null) {
            """@font-face{font-family:'AppCustomFont';src:url('../$firstFont');font-display:swap;}"""
        } else ""
        val fontFamily = if (firstFont != null) "'AppCustomFont',system-ui,sans-serif" else "system-ui,-apple-system,Segoe UI,Roboto,sans-serif"

        val sharedCss = """
            $fontFaceRule
            :root{--bg:#0B0A1A;--surface:#161433;--card:#1E1B4B;--border:rgba(165,180,252,.22);--text:#F8FAFC;--muted:#CBD5E1;--primary:#5B3DF5;--accent:#00C6FF;--ok:#34E0A1;}
            *{box-sizing:border-box}
            body{margin:0;font-family:$fontFamily;background:var(--bg);color:var(--text);line-height:1.55;min-height:100vh;padding-bottom:76px;}
            .disclosure-banner{background:rgba(245,158,11,.15);border-bottom:1px solid rgba(245,158,11,.42);color:#FDE68A;padding:10px 14px;font-size:12.5px;text-align:center;}
            .topbar{display:flex;align-items:center;gap:12px;padding:14px 16px;background:rgba(15,23,42,.92);border-bottom:1px solid var(--border);position:sticky;top:0;z-index:20;backdrop-filter:blur(10px);}
            .topbar a.back{padding:6px 12px;border-radius:10px;background:rgba(91,61,245,.25);color:#fff;text-decoration:none;font-size:13px;font-weight:700;}
            .screen-nav{display:flex;gap:8px;overflow-x:auto;padding:10px 16px;background:rgba(22,20,51,.75);border-bottom:1px solid var(--border);}
            .screen-pill{padding:7px 13px;border-radius:999px;background:rgba(255,255,255,.07);border:1px solid var(--border);color:var(--text);text-decoration:none;font-size:12.5px;white-space:nowrap;font-weight:600;}
            .screen-pill.active{background:linear-gradient(90deg,var(--primary),var(--accent));border-color:transparent;color:#fff;}
            .container{max-width:960px;margin:0 auto;padding:16px;}
            .hero{background:linear-gradient(135deg,#1D1B4B,#312E81);border:1px solid var(--border);border-radius:22px;padding:20px;display:flex;gap:16px;align-items:center;flex-wrap:wrap;}
            .app-icon{width:72px;height:72px;border-radius:18px;object-fit:cover;background:#fff;box-shadow:0 8px 24px rgba(0,0,0,.35);}
            .app-icon-fallback{width:72px;height:72px;border-radius:18px;background:rgba(255,255,255,.16);display:flex;align-items:center;justify-content:center;font-weight:800;font-size:22px;}
            .screen-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:12px;margin-top:16px;}
            .screen-card{display:block;text-decoration:none;color:inherit;background:var(--surface);border:1px solid var(--border);border-radius:16px;padding:14px;transition:.2s transform,.2s border-color;}
            .screen-card:hover{transform:translateY(-2px);border-color:var(--accent);}
            .wf-frame,.wf-card{background:var(--surface);border:1px solid var(--border);border-radius:16px;padding:14px;margin-bottom:10px;}
            .wf-linear{display:flex;gap:10px;padding:6px;width:100%;}
            .wf-col{flex-direction:column;}
            .wf-row{flex-direction:row;flex-wrap:wrap;align-items:center;}
            .wf-constraint{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:10px;padding:10px;border:1px dashed rgba(165,180,252,.22);border-radius:14px;width:100%;}
            .wf-scroll{max-height:70vh;overflow-y:auto;width:100%;}
            .wf-text{margin:4px 0;color:var(--text);font-size:15px;}
            .wf-btn{padding:10px 18px;border-radius:12px;border:0;background:linear-gradient(90deg,var(--primary),var(--accent));color:#fff;font-weight:700;cursor:pointer;min-height:44px;}
            .wf-input{width:100%;padding:10px 12px;border-radius:12px;border:1px solid var(--border);background:rgba(255,255,255,.06);color:var(--text);min-height:44px;}
            .wf-img{max-width:120px;max-height:120px;border-radius:12px;object-fit:contain;background:rgba(255,255,255,.04);padding:6px;}
            .wf-list{list-style:none;padding:0;margin:8px 0;display:flex;flex-direction:column;gap:8px;width:100%;}
            .wf-list li{background:var(--card);border:1px solid var(--border);border-radius:12px;padding:12px;font-size:13.5px;}
            .wf-toolbar{background:var(--card);border-radius:14px;padding:12px 16px;font-weight:700;border:1px solid var(--border);margin-bottom:10px;width:100%;}
            .chip{display:inline-block;margin:3px;padding:4px 10px;border-radius:999px;background:rgba(255,255,255,.07);border:1px solid var(--border);font-size:12px;}
        """.trimIndent()

        assets += ProjectAsset(
            path = "styles/reconstructed_ui.css",
            mimeType = "text/css",
            textContent = sharedCss,
            sizeBytes = sharedCss.toByteArray(Charsets.UTF_8).size,
        )

        val screenLinks = sortedLayouts.mapIndexed { idx, (layoutName, _) ->
            val slug = HtmlToolkit.slugify(layoutName).ifBlank { "screen_${idx + 1}" }
            layoutName to "screens/$slug.html"
        }

        val navTabsCommon = screenLinks.joinToString("") { (lName, relPath) ->
            """<a class="screen-pill" href="../$relPath">${HtmlToolkit.escapeHtml(lName)}</a>"""
        }

        val disclosureNotice = if (isRtl) {
            "المستوى 2 — إعادة بناء الواجهة من موارد APK وملفات XML (بدون تنفيذ الكود البرمجي الأصلي أو محاكاة الخوادم)"
        } else {
            "Tier 2 — UI reconstructed from APK XML layouts & resources.arsc (no native code execution or backend replication)"
        }

        // Render each XML layout into its own HTML screen page
        sortedLayouts.forEachIndexed { idx, (layoutName, rootNode) ->
            val relPath = screenLinks[idx].second
            val navWithActive = screenLinks.joinToString("") { (lName, p) ->
                val activeCls = if (p == relPath) " active" else ""
                """<a class="screen-pill$activeCls" href="../$p">${HtmlToolkit.escapeHtml(lName)}</a>"""
            }
            val renderedDom = renderAxmlNodeToHtml(
                node = rootNode,
                resTable = resTable,
                mediaAssetPaths = mediaAssetPaths,
                svgAssetPaths = svgAssetPaths,
                isRtl = isRtl,
                depth = 0,
            )
            val screenHtml = """
<!DOCTYPE html>
<html lang="$lang" dir="$dir">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover" />
  <title>${HtmlToolkit.escapeHtml(layoutName)} — $safeName</title>
  <link rel="stylesheet" href="../styles/reconstructed_ui.css" />
</head>
<body>
  <div class="disclosure-banner">$disclosureNotice</div>
  <header class="topbar">
    <a class="back" href="../index.html">${if (isRtl) "← الفهرس" else "← Hub"}</a>
    <strong style="flex:1;">${HtmlToolkit.escapeHtml(layoutName)}.xml</strong>
  </header>
  <nav class="screen-nav">$navWithActive</nav>
  <main class="container">
    $renderedDom
  </main>
</body>
</html>
            """.trimIndent()
            assets += ProjectAsset(
                path = relPath,
                mimeType = "text/html",
                textContent = screenHtml,
                sizeBytes = screenHtml.toByteArray(Charsets.UTF_8).size,
            )
        }

        // Export localized strings catalog if discovered in resources.arsc
        val localeCatalog: Map<String, Map<String, String>> = if (resTable.stringsByLocale.isNotEmpty()) {
            resTable.stringsByLocale
        } else if (resTable.stringsById.isNotEmpty()) {
            mapOf(
                "default" to resTable.stringsById.entries.associate { (id, v) ->
                    (resTable.resourceNamesById[id] ?: "0x${id.toString(16)}") to v
                },
            )
        } else emptyMap()

        if (localeCatalog.isNotEmpty()) {
            val sb = StringBuilder("{\n")
            val locs = localeCatalog.entries.toList()
            locs.forEachIndexed { li, (loc, map) ->
                sb.append("  \"").append(loc).append("\": {")
                val entries = map.entries.take(80).toList()
                entries.forEachIndexed { ei, (k, v) ->
                    val ek = k.replace("\\", "\\\\").replace("\"", "\\\"")
                    val ev = v.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
                    sb.append("\"").append(ek).append("\":\"").append(ev).append("\"")
                    if (ei < entries.lastIndex) sb.append(",")
                }
                sb.append("}")
                if (li < locs.lastIndex) sb.append(",")
                sb.append("\n")
            }
            sb.append("}")
            val jsonStr = sb.toString()
            assets += ProjectAsset(
                path = "resources/strings_arsc.json",
                mimeType = "application/json",
                textContent = jsonStr,
                sizeBytes = jsonStr.toByteArray(Charsets.UTF_8).size,
            )
        }

        val iconHtml = if (!iconBase64.isNullOrBlank()) {
            """<img src="data:image/png;base64,$iconBase64" alt="$safeName" class="app-icon" />"""
        } else {
            """<div class="app-icon-fallback">${safeName.take(2).uppercase(Locale.US)}</div>"""
        }

        val screenCardsHtml = if (screenLinks.isNotEmpty()) {
            screenLinks.mapIndexed { idx, (lName, relPath) ->
                """
                <a class="screen-card" href="$relPath">
                  <div style="font-size:11px;color:var(--accent);font-weight:700;">SCREEN 0${idx + 1}</div>
                  <h3 style="margin:4px 0;">${HtmlToolkit.escapeHtml(lName)}</h3>
                  <p style="margin:0;font-size:12.5px;color:var(--muted);">${if (isRtl) "انقر لفتح واجهة الشاشة المعاد بناؤها ↗" else "Open reconstructed XML screen ↗"}</p>
                </a>
                """.trimIndent()
            }.joinToString("\n")
        } else {
            activities.take(8).mapIndexed { idx, act ->
                """
                <div class="screen-card">
                  <div style="font-size:11px;color:var(--accent);font-weight:700;">ACTIVITY 0${idx + 1}</div>
                  <h3 style="margin:4px 0;">${HtmlToolkit.escapeHtml(act)}</h3>
                </div>
                """.trimIndent()
            }.joinToString("\n")
        }

        val navButtonsRow = screenLinks.take(6).joinToString("") { (lName, relPath) ->
            """<a class="screen-pill" href="$relPath">${HtmlToolkit.escapeHtml(lName)}</a>"""
        }

        val stringsPreview = resTable.stringsById.values.filter { it.length in 2..90 }.distinct().take(18)
        val stringsChips = stringsPreview.joinToString("") {
            """<span class="chip">${HtmlToolkit.escapeHtml(it)}</span>"""
        }
        val permsChips = permissions.take(14).joinToString("") {
            """<span class="chip">${HtmlToolkit.escapeHtml(it)}</span>"""
        }

        val firstScreenHref = screenLinks.firstOrNull()?.second
        val openFirstBtn = if (firstScreenHref != null) {
            """<p style="margin-top:10px;"><a class="wf-btn" style="display:inline-block;text-decoration:none;" href="$firstScreenHref">${if (isRtl) "عرض الشاشة الرئيسية المعاد بناؤها ←" else "Open Primary Screen →"}</a></p>"""
        } else ""

        val hubHtml = """
<!DOCTYPE html>
<html lang="$lang" dir="$dir">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover" />
  <title>$safeName</title>
  <link rel="stylesheet" href="styles/reconstructed_ui.css" />
</head>
<body>
  <div class="disclosure-banner">$disclosureNotice</div>
  <main class="container">
    <section class="hero">
      $iconHtml
      <div style="flex:1;min-width:210px;">
        <h1 style="margin:0 0 4px;">$safeName</h1>
        <p style="margin:0;color:var(--muted);font-size:13px;">$safePkg • v${HtmlToolkit.escapeHtml(versionName)} (#$versionCode) • ${HtmlToolkit.escapeHtml(framework)}</p>
        $openFirstBtn
      </div>
    </section>

    ${if (navButtonsRow.isNotBlank()) """
    <section style="margin-top:14px;">
      <div style="font-size:13px;font-weight:700;margin-bottom:6px;">${if (isRtl) "التنقل السريع بين الشاشات:" else "Quick Screen Navigation:"}</div>
      <div class="screen-nav" style="border-radius:14px;border:1px solid var(--border);">$navButtonsRow</div>
    </section>
    """ else ""}

    <section style="margin-top:16px;">
      <h2>${if (isRtl) "الشاشات المستخرجة من XML (${screenLinks.size})" else "Reconstructed XML Screens (${screenLinks.size})"}</h2>
      <div class="screen-grid">$screenCardsHtml</div>
    </section>

    ${if (stringsChips.isNotBlank()) """
    <section class="wf-card" style="margin-top:16px;">
      <h3 style="margin-top:0;">${if (isRtl) "النصوص المستخرجة من resources.arsc (${resTable.totalStringsCount})" else "Extracted resources.arsc Strings (${resTable.totalStringsCount})"}</h3>
      <div>$stringsChips</div>
    </section>
    """ else ""}

    ${if (permsChips.isNotBlank()) """
    <section class="wf-card" style="margin-top:12px;">
      <h3 style="margin-top:0;">${if (isRtl) "الأذونات (${permissions.size})" else "Permissions (${permissions.size})"}</h3>
      <div>$permsChips</div>
    </section>
    """ else ""}
  </main>
</body>
</html>
        """.trimIndent()

        val screensCount = maxOf(screenLinks.size, activities.size)
        return ReconstructedUiOutput(
            hubHtml = hubHtml,
            assets = assets,
            screensCount = screensCount,
            xmlLayoutsCount = layouts.size,
            svgCount = svgAssetPaths.size,
        )
    }

    private fun renderAxmlNodeToHtml(
        node: AxmlNode,
        resTable: ParsedResourceTable,
        mediaAssetPaths: List<String>,
        svgAssetPaths: List<String>,
        isRtl: Boolean,
        depth: Int,
    ): String {
        if (depth > 14) return ""
        val simpleTag = node.tag.substringAfterLast('.').lowercase(Locale.US)
        val rawText = resTable.resolveString(node.attr("text", resTable)) ?: node.attr("text", resTable)
        val rawHint = resTable.resolveString(node.attr("hint", resTable)) ?: node.attr("hint", resTable)
        val textColor = node.attr("textColor", resTable)?.let { resTable.resolveColor(it) ?: normalizeHexColorOrNull(it) }
        val bgColor = node.attr("backgroundTint", resTable) ?: node.attr("background", resTable)
        val resolvedBg = bgColor?.let { resTable.resolveColor(it) ?: normalizeHexColorOrNull(it) }
        val styleAttr = buildString {
            if (textColor != null) append("color:$textColor;")
            if (resolvedBg != null) append("background:$resolvedBg;")
        }.let { if (it.isNotEmpty()) " style=\"$it\"" else "" }

        val childrenHtml by lazy {
            node.children.joinToString("\n") {
                renderAxmlNodeToHtml(it, resTable, mediaAssetPaths, svgAssetPaths, isRtl, depth + 1)
            }
        }

        return when {
            simpleTag.contains("linearlayout") -> {
                val orient = node.attr("orientation", resTable).orEmpty().lowercase(Locale.US)
                val dirCls = if (orient == "0" || orient == "horizontal") "wf-row" else "wf-col"
                """<div class="wf-linear $dirCls"$styleAttr>$childrenHtml</div>"""
            }
            simpleTag.contains("constraintlayout") || simpleTag.contains("relativelayout") || simpleTag.contains("coordinatorlayout") -> {
                """<div class="wf-constraint"$styleAttr>$childrenHtml</div>"""
            }
            simpleTag.contains("scrollview") -> {
                """<div class="wf-scroll"$styleAttr>$childrenHtml</div>"""
            }
            simpleTag.contains("cardview") -> {
                """<div class="wf-card"$styleAttr>$childrenHtml</div>"""
            }
            simpleTag.contains("framelayout") -> {
                """<div class="wf-frame"$styleAttr>$childrenHtml</div>"""
            }
            simpleTag.contains("toolbar") || simpleTag.contains("appbarlayout") -> {
                val title = rawText ?: node.attr("title", resTable) ?: if (isRtl) "شريط التطبيق" else "App Bar"
                """<div class="wf-toolbar"$styleAttr>${HtmlToolkit.escapeHtml(title)}$childrenHtml</div>"""
            }
            simpleTag.contains("bottomnavigation") || simpleTag.contains("tablayout") -> {
                """<nav class="screen-nav" style="border-radius:12px;">${if (isRtl) "شريط التنقل" else "Navigation Bar"}$childrenHtml</nav>"""
            }
            simpleTag.contains("button") || simpleTag.contains("floatingactionbutton") -> {
                val label = rawText?.ifBlank { null } ?: if (isRtl) "زر" else "Action"
                """<button type="button" class="wf-btn"$styleAttr>${HtmlToolkit.escapeHtml(label)}</button>"""
            }
            simpleTag.contains("edittext") || simpleTag.contains("textinput") -> {
                val ph = rawHint ?: rawText ?: if (isRtl) "إدخال نص..." else "Input..."
                """<input class="wf-input" placeholder="${HtmlToolkit.escapeHtml(ph)}"$styleAttr />"""
            }
            simpleTag.contains("imageview") || simpleTag.contains("imagebutton") -> {
                val srcRef = node.attr("src", resTable)
                val matchedPath = matchDrawableAssetPath(srcRef, resTable, svgAssetPaths, mediaAssetPaths)
                if (matchedPath != null) {
                    """<img class="wf-img" src="../$matchedPath" alt="drawable" />"""
                } else {
                    """<div class="wf-img" style="display:flex;align-items:center;justify-content:center;font-size:12px;color:var(--muted);">IMG</div>"""
                }
            }
            simpleTag.contains("recyclerview") || simpleTag.contains("listview") -> {
                val itemLabel = if (isRtl) "عنصر قائمة (بيانات تجريبية)" else "List Item (Sample Data)"
                """
                <ul class="wf-list">
                  <li><strong>#1</strong> • $itemLabel</li>
                  <li><strong>#2</strong> • $itemLabel</li>
                  <li><strong>#3</strong> • $itemLabel</li>
                </ul>
                """.trimIndent()
            }
            simpleTag.contains("textview") || simpleTag.contains("checkbox") || simpleTag.contains("switch") -> {
                val label = rawText?.ifBlank { null } ?: return ""
                """<p class="wf-text"$styleAttr>${HtmlToolkit.escapeHtml(label)}</p>"""
            }
            else -> {
                if (node.children.isEmpty() && !rawText.isNullOrBlank()) {
                    """<div class="wf-text"$styleAttr>${HtmlToolkit.escapeHtml(rawText)}</div>"""
                } else {
                    """<div class="wf-linear wf-col"$styleAttr>$childrenHtml</div>"""
                }
            }
        }
    }

    private fun matchDrawableAssetPath(
        srcRef: String?,
        resTable: ParsedResourceTable,
        svgAssetPaths: List<String>,
        mediaAssetPaths: List<String>,
    ): String? {
        if (srcRef.isNullOrBlank()) return null
        val resName = resTable.resolveResourceName(srcRef)?.substringAfterLast('/')
            ?: srcRef.substringAfterLast('/').substringBefore('.')
        if (resName.isBlank()) return null
        return svgAssetPaths.firstOrNull { it.substringAfterLast('/').substringBefore('.').equals(resName, true) }
            ?: mediaAssetPaths.firstOrNull { it.substringAfterLast('/').substringBefore('.').equals(resName, true) }
    }

    private fun parseStringPool(bytes: ByteArray, chunkStart: Int, chunkSize: Int, maxStrings: Int): List<String> {
        if (chunkStart + 28 > bytes.size || chunkStart + chunkSize > bytes.size) return emptyList()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val stringCount = buf.getInt(chunkStart + 8).coerceIn(0, maxStrings)
        val flags = buf.getInt(chunkStart + 16)
        val stringsStart = buf.getInt(chunkStart + 20)
        val isUtf8 = (flags and (1 shl 8)) != 0
        val offsetsTableStart = chunkStart + 28
        val dataBase = chunkStart + stringsStart
        if (dataBase >= chunkStart + chunkSize || offsetsTableStart + stringCount * 4 > chunkStart + chunkSize) {
            return emptyList()
        }
        return List(stringCount) { idx ->
            val relOff = buf.getInt(offsetsTableStart + idx * 4)
            val strPos = dataBase + relOff
            if (strPos < dataBase || strPos >= chunkStart + chunkSize) return@List ""
            if (isUtf8) readUtf8PoolString(bytes, strPos, chunkStart + chunkSize)
            else readUtf16PoolString(bytes, buf, strPos, chunkStart + chunkSize)
        }
    }

    private fun readUtf8PoolString(bytes: ByteArray, start: Int, limit: Int): String {
        var pos = start
        if (pos >= limit) return ""
        val c0 = bytes[pos++].toInt() and 0xFF
        if ((c0 and 0x80) != 0 && pos < limit) pos++
        if (pos >= limit) return ""
        var byteLen = bytes[pos++].toInt() and 0xFF
        if ((byteLen and 0x80) != 0 && pos < limit) {
            byteLen = ((byteLen and 0x7F) shl 8) or (bytes[pos++].toInt() and 0xFF)
        }
        val safeLen = byteLen.coerceIn(0, (limit - pos).coerceAtLeast(0))
        return String(bytes, pos, safeLen, Charsets.UTF_8)
    }

    private fun readUtf16PoolString(bytes: ByteArray, buf: ByteBuffer, start: Int, limit: Int): String {
        if (start + 2 > limit) return ""
        var pos = start
        var charLen = buf.getShort(pos).toInt() and 0xFFFF
        pos += 2
        if ((charLen and 0x8000) != 0 && pos + 2 <= limit) {
            charLen = ((charLen and 0x7FFF) shl 16) or (buf.getShort(pos).toInt() and 0xFFFF)
            pos += 2
        }
        val byteLen = (charLen * 2).coerceIn(0, (limit - pos).coerceAtLeast(0))
        return String(bytes, pos, byteLen, Charsets.UTF_16LE)
    }

    fun argbIntToCssColor(argb: Int): String {
        val a = (argb ushr 24) and 0xFF
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return if (a == 255) {
            String.format(Locale.US, "#%02X%02X%02X", r, g, b)
        } else {
            val alpha = String.format(Locale.US, "%.2f", a / 255f)
            "rgba($r,$g,$b,$alpha)"
        }
    }

    fun normalizeHexColor(raw: String): String = normalizeHexColorOrNull(raw) ?: "#000000"

    private fun normalizeHexColorOrNull(raw: String): String? {
        val clean = raw.trim()
        if (!clean.startsWith("#")) return null
        val hex = clean.substring(1)
        return when (hex.length) {
            6 -> "#${hex.uppercase(Locale.US)}"
            8 -> {
                val parsed = hex.toLongOrNull(16)?.toInt() ?: return null
                argbIntToCssColor(parsed)
            }
            3 -> "#${hex[0]}${hex[0]}${hex[1]}${hex[1]}${hex[2]}${hex[2]}".uppercase(Locale.US)
            else -> null
        }
    }

    fun decodeComplexDimen(data: Int): String {
        val unit = data and 0x0F
        val radix = (data ushr 4) and 0x03
        val mantissa = data shr 8
        val mult = when (radix) {
            0 -> 1.0f
            1 -> 1.0f / (1 shl 7)
            2 -> 1.0f / (1 shl 15)
            else -> 1.0f / (1 shl 23)
        }
        val value = mantissa * mult
        val suffix = when (unit) {
            0 -> "px"
            1 -> "dp"
            2 -> "sp"
            3 -> "pt"
            4 -> "in"
            5 -> "mm"
            else -> "dp"
        }
        val rounded = if (value % 1f == 0f) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
        return "$rounded$suffix"
    }

    private class MutableAxmlNode(
        val tag: String,
        val attributes: Map<String, AxmlAttrValue>,
        val children: MutableList<AxmlNode> = mutableListOf(),
    ) {
        fun toImmutable(): AxmlNode = AxmlNode(tag = tag, attributes = attributes, children = children.toList())
    }
}
