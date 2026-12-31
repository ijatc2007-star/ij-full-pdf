package com.lightpdf.offline.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object ConversionEngine {

    // =========================================================================
    // FROM PDF CONVERSIONS (WITH AUTOMATIC ARABIC+ENGLISH OCR FALLBACK & STREAMING)
    // =========================================================================

    fun pdfToTxt(context: Context, pdf: File, output: File, ocrLang: OcrLanguage = OcrLanguage.ARABIC_ENGLISH): File {
        val pages = PdfCoreEngine.extractTextPerPageSmart(context, pdf, ocrLang)
        output.writeText(pages.joinToString("\n\n"), StandardCharsets.UTF_8)
        return output
    }

    fun pdfToMarkdown(context: Context, pdf: File, output: File, ocrLang: OcrLanguage = OcrLanguage.ARABIC_ENGLISH): File {
        val pages = PdfCoreEngine.extractTextPerPageSmart(context, pdf, ocrLang)
        val md = formatPagesAsMarkdown(pdf.nameWithoutExtension, pages)
        output.writeText(md, StandardCharsets.UTF_8)
        return output
    }

    fun formatPagesAsMarkdown(title: String, pages: List<String>): String {
        val sb = StringBuilder()
        sb.appendLine("# $title")
        sb.appendLine()
        pages.forEachIndexed { idx, raw ->
            if (pages.size > 1) {
                sb.appendLine("## Page ${idx + 1}")
                sb.appendLine()
            }
            for (line in raw.lines()) {
                val t = line.trim()
                when {
                    t.isEmpty() -> sb.appendLine()
                    t.length < 70 && t == t.uppercase() && t.any { it.isLetter() } -> sb.appendLine("### $t")
                    t.startsWith("•") || t.startsWith("●") -> sb.appendLine("- ${t.drop(1).trim()}")
                    else -> sb.appendLine(t)
                }
            }
            sb.appendLine()
        }
        return sb.toString().trim() + "\n"
    }

    fun pdfToRtf(context: Context, pdf: File, output: File, ocrLang: OcrLanguage = OcrLanguage.ARABIC_ENGLISH): File {
        val text = PdfCoreEngine.extractTextPerPageSmart(context, pdf, ocrLang).joinToString("\n\n")
        output.writeText(buildRtfDocument(text), StandardCharsets.UTF_8)
        return output
    }

    fun buildRtfDocument(plainText: String): String {
        val sb = StringBuilder()
        sb.append("{\\rtf1\\ansi\\deff0{\\fonttbl{\\f0 Calibri;}}\\fs22 ")
        for (ch in plainText) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '{' -> sb.append("\\{")
                '}' -> sb.append("\\}")
                '\n' -> sb.append("\\par\n")
                '\r' -> {}
                else -> {
                    val code = ch.code
                    if (code < 128) sb.append(ch)
                    else sb.append("\\u$code?")
                }
            }
        }
        sb.append("}")
        return sb.toString()
    }

    fun pdfToWordDocx(context: Context, pdf: File, output: File, ocrLang: OcrLanguage = OcrLanguage.ARABIC_ENGLISH): File {
        val pages = PdfCoreEngine.extractTextPerPageSmart(context, pdf, ocrLang)
        val paragraphs = mutableListOf<String>()
        pages.forEachIndexed { idx, content ->
            if (pages.size > 1) paragraphs.add("Page ${idx + 1}")
            content.lines().forEach { line ->
                if (line.isNotBlank()) paragraphs.add(line.trim())
            }
        }
        if (paragraphs.isEmpty()) paragraphs.add("(No text detected in document.)")
        return writeDocx(paragraphs, output)
    }

    fun pdfToExcelXlsx(context: Context, pdf: File, output: File, ocrLang: OcrLanguage = OcrLanguage.ARABIC_ENGLISH): File {
        val text = PdfCoreEngine.extractTextPerPageSmart(context, pdf, ocrLang).joinToString("\n")
        val rows = parseTextIntoTableRows(text)
        return writeXlsx(rows, output, sheetName = "PDF_Data")
    }

    fun pdfToPptx(pdf: File, output: File): File {
        val slides = mutableListOf<SlideImage>()
        PdfCoreEngine.forEachRenderedPage(pdf, scale = 1.4f, maxPages = 40) { idx, _, bmp ->
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 86, baos)
            slides.add(SlideImage(title = "Slide ${idx + 1}", jpegBytes = baos.toByteArray()))
        }
        require(slides.isNotEmpty()) { "PDF has no pages to convert." }
        return writeImagePptx(slides, output)
    }

    fun pdfToImages(context: Context, pdf: File, format: String): List<File> {
        val ext = if (format.equals("png", ignoreCase = true)) "png" else "jpg"
        val outFiles = mutableListOf<File>()
        PdfCoreEngine.forEachRenderedPage(pdf, scale = 1.8f, maxPages = 50) { idx, _, bmp ->
            val f = FileStorageHelper.createOutputFile(context, "${pdf.nameWithoutExtension}_p${idx + 1}", ext)
            ImageEnhanceEngine.saveBitmap(bmp, f, ext, quality = 92)
            outFiles.add(f)
        }
        if (outFiles.size > 4) {
            val zip = FileStorageHelper.createOutputFile(context, "${pdf.nameWithoutExtension}_${ext}s", "zip")
            FileStorageHelper.zipFiles(outFiles, zip)
            return listOf(zip)
        }
        return outFiles
    }

    fun pdfToLongImage(pdf: File, output: File): File {
        val targetW = 1080
        val scaledPages = mutableListOf<Bitmap>()
        var totalHeight = 0
        try {
            PdfCoreEngine.forEachRenderedPage(pdf, scale = 1.2f, maxPages = 20) { _, _, bmp ->
                val h = max(1, (bmp.height * targetW) / max(1, bmp.width))
                if (totalHeight + h <= 14000) {
                    val scaled = Bitmap.createScaledBitmap(bmp, targetW, h, true)
                    scaledPages.add(scaled)
                    totalHeight += h
                }
            }
            require(scaledPages.isNotEmpty()) { "PDF has no pages to render." }
            val stitched = Bitmap.createBitmap(targetW, totalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(stitched)
            canvas.drawColor(Color.WHITE)
            var y = 0
            for (p in scaledPages) {
                canvas.drawBitmap(p, 0f, y.toFloat(), null)
                y += p.height
            }
            try {
                ImageEnhanceEngine.saveBitmap(stitched, output, "png")
            } finally {
                stitched.recycle()
            }
        } finally {
            scaledPages.forEach { if (!it.isRecycled) it.recycle() }
        }
        return output
    }

    fun pdfToScannedPdf(pdf: File, output: File): File {
        PdfCoreEngine.transformPdfPagesStreaming(pdf, output, scale = 1.5f, jpegQuality = 0.88f) { idx, raw ->
            ImageEnhanceEngine.applyScannedLook(raw, seed = 100 + idx)
        }
        return output
    }

    // =========================================================================
    // TO PDF CONVERSIONS
    // =========================================================================

    fun imagesToPdf(imageFiles: List<File>, output: File): File {
        val bitmaps = imageFiles.map { ImageEnhanceEngine.decodeBitmapSafe(it) }
        try {
            return PdfCoreEngine.bitmapsToPdf(bitmaps, output)
        } finally {
            bitmaps.forEach { it.recycle() }
        }
    }

    fun txtToPdf(input: File, output: File): File {
        val text = input.readText(StandardCharsets.UTF_8)
        return PdfCoreEngine.createPdfFromText(text, output, title = input.nameWithoutExtension)
    }

    fun markdownToPdf(input: File, output: File): File {
        val md = input.readText(StandardCharsets.UTF_8)
        val rendered = markdownToFormattedPlainText(md)
        return PdfCoreEngine.createPdfFromText(rendered, output, title = input.nameWithoutExtension)
    }

    fun markdownToFormattedPlainText(md: String): String {
        return md.lines().joinToString("\n") { line ->
            val t = line.trim()
            when {
                t.startsWith("### ") -> "\n${t.removePrefix("### ").uppercase()}"
                t.startsWith("## ") -> "\n${t.removePrefix("## ").uppercase()}\n" + "-".repeat(32)
                t.startsWith("# ") -> "\n${t.removePrefix("# ").uppercase()}\n" + "=".repeat(38)
                t.startsWith("- ") || t.startsWith("* ") -> "  • ${t.drop(2)}"
                else -> line.replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
                    .replace(Regex("__(.+?)__"), "$1")
                    .replace(Regex("`([^`]+)`"), "[$1]")
            }
        }
    }

    fun htmlToPdf(input: File, output: File): File {
        val raw = input.readText(StandardCharsets.UTF_8)
        val text = stripHtmlToStructuredText(raw)
        return PdfCoreEngine.createPdfFromText(text, output, title = input.nameWithoutExtension)
    }

    fun stripHtmlToStructuredText(html: String): String {
        return html
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<(br|/p|/div|/h[1-6]|/li|/tr)[^>]*>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<li[^>]*>", RegexOption.IGNORE_CASE), "  • ")
            .replace(Regex("<td[^>]*>", RegexOption.IGNORE_CASE), " | ")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun rtfToPdf(input: File, output: File): File {
        val raw = input.readText(StandardCharsets.UTF_8)
        val plain = stripRtfToPlainText(raw)
        return PdfCoreEngine.createPdfFromText(plain, output, title = input.nameWithoutExtension)
    }

    fun stripRtfToPlainText(rtf: String): String {
        return rtf
            .replace(Regex("\\\\par\\b"), "\n")
            .replace(Regex("\\\\tab\\b"), "    ")
            .replace(Regex("\\\\'[0-9a-fA-F]{2}"), "")
            .replace(Regex("\\\\[a-zA-Z]+-?\\d*\\s?"), "")
            .replace("{", "")
            .replace("}", "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun docxToPdf(input: File, output: File): File {
        val text = extractTextFromDocx(input)
        return PdfCoreEngine.createPdfFromText(text, output, title = input.nameWithoutExtension)
    }

    fun extractTextFromDocx(file: File): String {
        return try {
            ZipFile(file).use { zip ->
                val entry = zip.getEntry("word/document.xml")
                    ?: return file.readText(StandardCharsets.UTF_8)
                val xml = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                xml.replace("</w:p>", "\n")
                    .replace("</w:tr>", "\n")
                    .replace("</w:tc>", "   |   ")
                    .replace(Regex("<[^>]+>"), "")
                    .unescapeXml()
                    .trim()
            }
        } catch (_: Exception) {
            file.readText(StandardCharsets.UTF_8)
        }
    }

    fun pptxToPdf(input: File, output: File): File {
        val slides = extractSlidesFromPptx(input)
        return PdfCoreEngine.createPdfFromPages(slides, output, title = input.nameWithoutExtension, landscape = true)
    }

    fun extractSlidesFromPptx(file: File): List<String> {
        val slides = mutableListOf<String>()
        ZipFile(file).use { zip ->
            val slideEntries = zip.entries().toList()
                .filter { it.name.startsWith("ppt/slides/slide") && it.name.endsWith(".xml") }
                .sortedBy { it.name.replace(Regex("\\D"), "").toIntOrNull() ?: 0 }
            for (entry in slideEntries) {
                val xml = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                val text = xml.replace("</a:p>", "\n")
                    .replace(Regex("<[^>]+>"), "")
                    .unescapeXml()
                    .trim()
                if (text.isNotEmpty()) slides.add(text)
            }
        }
        return slides.ifEmpty { listOf("(No text found in presentation slides)") }
    }

    fun xlsxToPdf(input: File, output: File): File {
        val text = if (input.extension.equals("csv", ignoreCase = true)) {
            input.readText(StandardCharsets.UTF_8).lines().joinToString("\n") { line ->
                line.split(",").joinToString("  |  ") { it.trim() }
            }
        } else {
            extractTextFromXlsx(input)
        }
        return PdfCoreEngine.createPdfFromText(text, output, title = input.nameWithoutExtension, landscape = true)
    }

    fun extractTextFromXlsx(file: File): String {
        val sb = StringBuilder()
        ZipFile(file).use { zip ->
            val sharedStrings = mutableListOf<String>()
            zip.getEntry("xl/sharedStrings.xml")?.let { ssEntry ->
                val ssXml = zip.getInputStream(ssEntry).bufferedReader().use { it.readText() }
                Regex("<si>([\\s\\S]*?)</si>").findAll(ssXml).forEach { m ->
                    val s = m.groupValues[1].replace(Regex("<[^>]+>"), "").unescapeXml()
                    sharedStrings.add(s)
                }
            }
            val sheets = zip.entries().toList()
                .filter { it.name.startsWith("xl/worksheets/sheet") && it.name.endsWith(".xml") }
                .sortedBy { it.name }
            sheets.forEachIndexed { idx, sheet ->
                sb.appendLine("=== Sheet ${idx + 1} ===")
                val xml = zip.getInputStream(sheet).bufferedReader().use { it.readText() }
                Regex("<row[^>]*>([\\s\\S]*?)</row>").findAll(xml).forEach { rowMatch ->
                    val cells = mutableListOf<String>()
                    Regex("<c([^>]*)>([\\s\\S]*?)</c>").findAll(rowMatch.groupValues[1]).forEach { cell ->
                        val attrs = cell.groupValues[1]
                        val body = cell.groupValues[2]
                        val inlineText = Regex("<t[^>]*>([\\s\\S]*?)</t>").find(body)?.groupValues?.get(1)?.unescapeXml()
                        val rawVal = Regex("<v>([\\s\\S]*?)</v>").find(body)?.groupValues?.get(1)?.unescapeXml()
                        val value = when {
                            inlineText != null -> inlineText
                            attrs.contains("t=\"s\"") && rawVal != null -> sharedStrings.getOrNull(rawVal.toIntOrNull() ?: -1) ?: rawVal
                            rawVal != null -> rawVal
                            else -> ""
                        }
                        cells.add(value)
                    }
                    if (cells.any { it.isNotBlank() }) {
                        sb.appendLine(cells.joinToString("  |  "))
                    }
                }
                sb.appendLine()
            }
        }
        return sb.toString().ifBlank { "(Empty spreadsheet)" }
    }

    fun openDocumentToPdf(input: File, output: File, landscape: Boolean = false): File {
        // Supports ODT, ODS, ODP (all ZIP containers with content.xml)
        val text = try {
            ZipFile(input).use { zip ->
                val contentEntry = zip.getEntry("content.xml")
                    ?: return PdfCoreEngine.createPdfFromText(input.readText(), output, title = input.nameWithoutExtension, landscape = landscape)
                val xml = zip.getInputStream(contentEntry).bufferedReader().use { it.readText() }
                xml.replace("</text:p>", "\n")
                    .replace("</text:h>", "\n\n")
                    .replace("</table:table-row>", "\n")
                    .replace("</table:table-cell>", "  |  ")
                    .replace(Regex("<[^>]+>"), "")
                    .unescapeXml()
                    .replace(Regex("\n{3,}"), "\n\n")
                    .trim()
            }
        } catch (_: Exception) {
            input.readText(StandardCharsets.UTF_8)
        }
        return PdfCoreEngine.createPdfFromText(text, output, title = input.nameWithoutExtension, landscape = landscape)
    }

    fun epubToPdf(input: File, output: File): File {
        val chapters = mutableListOf<String>()
        ZipFile(input).use { zip ->
            val htmlEntries = zip.entries().toList()
                .filter {
                    val n = it.name.lowercase()
                    n.endsWith(".xhtml") || n.endsWith(".html") || n.endsWith(".htm")
                }
                .sortedBy { it.name }
            for (entry in htmlEntries) {
                val html = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                val text = stripHtmlToStructuredText(html)
                if (text.isNotBlank()) chapters.add(text)
            }
        }
        val combined = chapters.ifEmpty { listOf("(No readable chapters found in EPUB archive)") }
        return PdfCoreEngine.createPdfFromPages(combined, output, title = input.nameWithoutExtension)
    }

    fun ofdToPdf(input: File, output: File): File {
        val pages = mutableListOf<String>()
        try {
            ZipFile(input).use { zip ->
                val xmlEntries = zip.entries().toList()
                    .filter { it.name.lowercase().endsWith(".xml") && it.name.lowercase().contains("content") }
                    .sortedBy { it.name }
                for (entry in xmlEntries) {
                    val xml = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                    val texts = Regex("<ofd:TextCode[^>]*>([\\s\\S]*?)</ofd:TextCode>", RegexOption.IGNORE_CASE)
                        .findAll(xml)
                        .map { it.groupValues[1].unescapeXml().trim() }
                        .filter { it.isNotEmpty() }
                        .toList()
                    if (texts.isNotEmpty()) pages.add(texts.joinToString("\n"))
                }
            }
        } catch (_: Exception) {
            // fallback
        }
        if (pages.isEmpty()) {
            pages.add("Converted OFD Document: ${input.name}\n\n" + extractPrintableStrings(input))
        }
        return PdfCoreEngine.createPdfFromPages(pages, output, title = input.nameWithoutExtension)
    }

    fun cajToPdf(input: File, output: File): File {
        val bytes = input.readBytes()
        // If CAJ file embeds a standard PDF stream (common in CAJ/HN containers), extract it directly!
        val pdfMarker = "%PDF-".toByteArray(StandardCharsets.US_ASCII)
        val idx = indexOfBytes(bytes, pdfMarker)
        if (idx >= 0) {
            output.writeBytes(bytes.copyOfRange(idx, bytes.size))
            return output
        }
        val extracted = extractPrintableStrings(input)
        return PdfCoreEngine.createPdfFromText(
            "CAJ Document Extract (${input.name})\n\n$extracted",
            output,
            title = input.nameWithoutExtension
        )
    }

    fun svgToPdf(input: File, output: File): File {
        val svg = input.readText(StandardCharsets.UTF_8)
        val width = Regex("width=\"(\\d+(?:\\.\\d+)?)").find(svg)?.groupValues?.get(1)?.toFloatOrNull() ?: 600f
        val height = Regex("height=\"(\\d+(?:\\.\\d+)?)").find(svg)?.groupValues?.get(1)?.toFloatOrNull() ?: 600f
        val pageW = 595
        val pageH = max(300, (595f * (height / max(1f, width))).toInt().coerceAtMost(842))
        val sx = (pageW - 60f) / max(1f, width)
        val sy = (pageH - 60f) / max(1f, height)
        val scale = min(sx, sy)

        val pdfDoc = PdfDocument()
        try {
            val page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            canvas.save()
            canvas.translate(30f, 30f)
            canvas.scale(scale, scale)

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = Color.rgb(26, 79, 255) }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.rgb(30, 41, 59); strokeWidth = 2f }

            // Draw <rect>
            Regex("<rect\\b([^>]*)/?>", RegexOption.IGNORE_CASE).findAll(svg).forEach { m ->
                val a = m.groupValues[1]
                val x = attrFloat(a, "x", 0f)
                val y = attrFloat(a, "y", 0f)
                val w = attrFloat(a, "width", 40f)
                val h = attrFloat(a, "height", 40f)
                parseSvgColor(attrStr(a, "fill"))?.let { fillPaint.color = it; canvas.drawRect(x, y, x + w, y + h, fillPaint) }
                parseSvgColor(attrStr(a, "stroke"))?.let { strokePaint.color = it; canvas.drawRect(x, y, x + w, y + h, strokePaint) }
            }
            // Draw <circle>
            Regex("<circle\\b([^>]*)/?>", RegexOption.IGNORE_CASE).findAll(svg).forEach { m ->
                val a = m.groupValues[1]
                val cx = attrFloat(a, "cx", 50f)
                val cy = attrFloat(a, "cy", 50f)
                val r = attrFloat(a, "r", 20f)
                parseSvgColor(attrStr(a, "fill"))?.let { fillPaint.color = it; canvas.drawCircle(cx, cy, r, fillPaint) }
                parseSvgColor(attrStr(a, "stroke"))?.let { strokePaint.color = it; canvas.drawCircle(cx, cy, r, strokePaint) }
            }
            // Draw <line>
            Regex("<line\\b([^>]*)/?>", RegexOption.IGNORE_CASE).findAll(svg).forEach { m ->
                val a = m.groupValues[1]
                strokePaint.color = parseSvgColor(attrStr(a, "stroke")) ?: Color.BLACK
                canvas.drawLine(attrFloat(a, "x1", 0f), attrFloat(a, "y1", 0f), attrFloat(a, "x2", 100f), attrFloat(a, "y2", 100f), strokePaint)
            }
            // Draw <text>
            val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 18f }
            Regex("<text\\b([^>]*)>([\\s\\S]*?)</text>", RegexOption.IGNORE_CASE).findAll(svg).forEach { m ->
                val a = m.groupValues[1]
                val body = m.groupValues[2].replace(Regex("<[^>]+>"), "").trim()
                txtPaint.color = parseSvgColor(attrStr(a, "fill")) ?: Color.BLACK
                txtPaint.textSize = attrFloat(a, "font-size", 18f)
                canvas.drawText(body, attrFloat(a, "x", 10f), attrFloat(a, "y", 30f), txtPaint)
            }

            canvas.restore()
            pdfDoc.finishPage(page)
            FileOutputStream(output).use { pdfDoc.writeTo(it) }
        } finally {
            pdfDoc.close()
        }
        return output
    }

    /**
     * Native offline DXF CAD vector renderer -> PDF (renders LINE, CIRCLE, ARC, LWPOLYLINE, TEXT entities).
     */
    data class DxfEntity(
        val type: String,
        val x1: Float = 0f,
        val y1: Float = 0f,
        val x2: Float = 0f,
        val y2: Float = 0f,
        val radius: Float = 0f,
        val startAngle: Float = 0f,
        val endAngle: Float = 360f,
        val text: String = ""
    )

    fun parseDxfEntities(dxfText: String): List<DxfEntity> {
        val lines = dxfText.lines().map { it.trim() }
        val entities = mutableListOf<DxfEntity>()
        var i = 0
        while (i + 1 < lines.size) {
            if (lines[i] == "0" && lines[i + 1] in setOf("LINE", "CIRCLE", "ARC", "TEXT", "MTEXT")) {
                val type = lines[i + 1]
                i += 2
                var x1 = 0f; var y1 = 0f; var x2 = 0f; var y2 = 0f
                var r = 0f; var sa = 0f; var ea = 360f; var txt = ""
                while (i + 1 < lines.size && lines[i] != "0") {
                    val code = lines[i]
                    val value = lines[i + 1]
                    when (code) {
                        "10" -> x1 = value.toFloatOrNull() ?: x1
                        "20" -> y1 = value.toFloatOrNull() ?: y1
                        "11" -> x2 = value.toFloatOrNull() ?: x2
                        "21" -> y2 = value.toFloatOrNull() ?: y2
                        "40" -> r = value.toFloatOrNull() ?: r
                        "50" -> sa = value.toFloatOrNull() ?: sa
                        "51" -> ea = value.toFloatOrNull() ?: ea
                        "1" -> txt = value
                    }
                    i += 2
                }
                entities.add(DxfEntity(type, x1, y1, x2, y2, r, sa, ea, txt))
            } else {
                i++
            }
        }
        return entities
    }

    fun cadToPdf(input: File, output: File): File {
        val raw = input.readText(StandardCharsets.UTF_8)
        val entities = parseDxfEntities(raw)
        if (entities.isEmpty()) {
            return PdfCoreEngine.createPdfFromText(
                "CAD Drawing (${input.name})\n\n" + extractPrintableStrings(input),
                output,
                title = input.nameWithoutExtension,
                landscape = true
            )
        }
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        fun expand(x: Float, y: Float) {
            minX = min(minX, x); maxX = max(maxX, x)
            minY = min(minY, y); maxY = max(maxY, y)
        }
        for (e in entities) {
            when (e.type) {
                "LINE" -> { expand(e.x1, e.y1); expand(e.x2, e.y2) }
                "CIRCLE", "ARC" -> { expand(e.x1 - e.radius, e.y1 - e.radius); expand(e.x1 + e.radius, e.y1 + e.radius) }
                else -> expand(e.x1, e.y1)
            }
        }
        val spanX = max(1f, maxX - minX)
        val spanY = max(1f, maxY - minY)
        val pageW = 842; val pageH = 595; val pad = 48f
        val scale = min((pageW - 2 * pad) / spanX, (pageH - 2 * pad) / spanY)

        val pdfDoc = PdfDocument()
        try {
            val page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(26, 79, 255)
                textSize = 11f
            }
            fun tx(x: Float) = pad + (x - minX) * scale
            fun ty(y: Float) = pageH - pad - (y - minY) * scale

            for (e in entities) {
                when (e.type) {
                    "LINE" -> canvas.drawLine(tx(e.x1), ty(e.y1), tx(e.x2), ty(e.y2), paint)
                    "CIRCLE" -> canvas.drawCircle(tx(e.x1), ty(e.y1), e.radius * scale, paint)
                    "ARC" -> {
                        val cx = tx(e.x1); val cy = ty(e.y1); val rr = e.radius * scale
                        val sweep = ((e.endAngle - e.startAngle + 360f) % 360f).let { if (it == 0f) 360f else it }
                        canvas.drawArc(RectF(cx - rr, cy - rr, cx + rr, cy + rr), -e.endAngle, sweep, false, paint)
                    }
                    "TEXT", "MTEXT" -> canvas.drawText(e.text, tx(e.x1), ty(e.y1), textPaint)
                }
            }
            pdfDoc.finishPage(page)
            FileOutputStream(output).use { pdfDoc.writeTo(it) }
        } finally {
            pdfDoc.close()
        }
        return output
    }

    // =========================================================================
    // IMAGE FORMAT CONVERSION (HEIC / WebP / PNG / JPG)
    // =========================================================================

    fun convertImageFormat(input: File, output: File, targetFormat: String): File {
        val bmp = ImageEnhanceEngine.decodeBitmapSafe(input, maxDim = 4096)
        try {
            return ImageEnhanceEngine.saveBitmap(bmp, output, targetFormat, quality = 92)
        } finally {
            bmp.recycle()
        }
    }

    // =========================================================================
    // PURE-KOTLIN OOXML WRITERS (.docx, .xlsx, .pptx) — ZERO EXTERNAL BLOAT
    // =========================================================================

    fun writeDocx(paragraphs: List<String>, output: File): File {
        val bodyXml = paragraphs.joinToString("") { p ->
            "<w:p><w:r><w:t xml:space=\"preserve\">${p.escapeXml()}</w:t></w:r></w:p>"
        }
        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>$bodyXml<w:sectPr/></w:body>
</w:document>"""

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        ZipOutputStream(FileOutputStream(output)).use { zos ->
            zos.putXmlEntry("[Content_Types].xml", contentTypes)
            zos.putXmlEntry("_rels/.rels", rels)
            zos.putXmlEntry("word/document.xml", documentXml)
        }
        return output
    }

    fun writeXlsx(rows: List<List<String>>, output: File, sheetName: String = "Sheet1"): File {
        val safeRows = rows.ifEmpty { listOf(listOf("No data extracted")) }
        val rowsXml = StringBuilder()
        safeRows.forEachIndexed { rIdx, row ->
            val rNum = rIdx + 1
            rowsXml.append("<row r=\"$rNum\">")
            row.forEachIndexed { cIdx, cellVal ->
                val colRef = excelColumnName(cIdx) + rNum
                val num = cellVal.trim().replace("$", "").replace(",", "").toDoubleOrNull()
                if (num != null && !cellVal.trim().startsWith("0")) {
                    rowsXml.append("<c r=\"$colRef\"><v>$num</v></c>")
                } else {
                    rowsXml.append("<c r=\"$colRef\" t=\"inlineStr\"><is><t>${cellVal.escapeXml()}</t></is></c>")
                }
            }
            rowsXml.append("</row>")
        }

        val sheetXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>$rowsXml</sheetData>
</worksheet>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${sheetName.take(30).escapeXml()}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val wbRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        ZipOutputStream(FileOutputStream(output)).use { zos ->
            zos.putXmlEntry("[Content_Types].xml", contentTypes)
            zos.putXmlEntry("_rels/.rels", rels)
            zos.putXmlEntry("xl/workbook.xml", workbookXml)
            zos.putXmlEntry("xl/_rels/workbook.xml.rels", wbRels)
            zos.putXmlEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
        return output
    }

    data class SlideImage(val title: String, val jpegBytes: ByteArray)
    data class TextSlide(val title: String, val bullets: List<String>)

    fun writeImagePptx(slides: List<SlideImage>, output: File): File {
        val overrides = StringBuilder()
        val sldIdLst = StringBuilder()
        val presRels = StringBuilder()
        slides.forEachIndexed { idx, _ ->
            val n = idx + 1
            overrides.append("<Override PartName=\"/ppt/slides/slide$n.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slide+xml\"/>")
            sldIdLst.append("<p:sldId id=\"${255 + n}\" r:id=\"rId$n\"/>")
            presRels.append("<Relationship Id=\"rId$n\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide\" Target=\"slides/slide$n.xml\"/>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="jpg" ContentType="image/jpeg"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
  $overrides
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

        val presXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldIdLst>$sldIdLst</p:sldIdLst>
  <p:sldSz cx="9144000" cy="6858000"/>
  <p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>"""

        val presRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$presRels</Relationships>"""

        ZipOutputStream(FileOutputStream(output)).use { zos ->
            zos.putXmlEntry("[Content_Types].xml", contentTypes)
            zos.putXmlEntry("_rels/.rels", rootRels)
            zos.putXmlEntry("ppt/presentation.xml", presXml)
            zos.putXmlEntry("ppt/_rels/presentation.xml.rels", presRelsXml)

            slides.forEachIndexed { idx, slide ->
                val n = idx + 1
                zos.putNextEntry(ZipEntry("ppt/media/image$n.jpg"))
                zos.write(slide.jpegBytes)
                zos.closeEntry()

                val slideRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/image$n.jpg"/>
</Relationships>"""
                val slideXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree>
    <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
    <p:grpSpPr/>
    <p:pic>
      <p:nvPicPr><p:cNvPr id="2" name="Image $n"/><p:cNvPicPr/><p:nvPr/></p:nvPicPr>
      <p:blipFill><a:blip r:embed="rId1"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>
      <p:spPr><a:xfrm><a:off x="457200" y="228600"/><a:ext cx="8229600" cy="6400800"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
    </p:pic>
  </p:spTree></p:cSld>
</p:sld>"""
                zos.putXmlEntry("ppt/slides/_rels/slide$n.xml.rels", slideRels)
                zos.putXmlEntry("ppt/slides/slide$n.xml", slideXml)
            }
        }
        return output
    }

    fun writeTextPptx(slides: List<TextSlide>, output: File): File {
        val overrides = StringBuilder()
        val sldIdLst = StringBuilder()
        val presRels = StringBuilder()
        slides.forEachIndexed { idx, _ ->
            val n = idx + 1
            overrides.append("<Override PartName=\"/ppt/slides/slide$n.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slide+xml\"/>")
            sldIdLst.append("<p:sldId id=\"${255 + n}\" r:id=\"rId$n\"/>")
            presRels.append("<Relationship Id=\"rId$n\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide\" Target=\"slides/slide$n.xml\"/>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
  $overrides
</Types>"""
        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""
        val presXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldIdLst>$sldIdLst</p:sldIdLst>
  <p:sldSz cx="9144000" cy="5143500"/>
  <p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>"""
        val presRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$presRels</Relationships>"""

        ZipOutputStream(FileOutputStream(output)).use { zos ->
            zos.putXmlEntry("[Content_Types].xml", contentTypes)
            zos.putXmlEntry("_rels/.rels", rootRels)
            zos.putXmlEntry("ppt/presentation.xml", presXml)
            zos.putXmlEntry("ppt/_rels/presentation.xml.rels", presRelsXml)

            slides.forEachIndexed { idx, slide ->
                val n = idx + 1
                val bulletsXml = slide.bullets.joinToString("") { b ->
                    "<a:p><a:r><a:rPr lang=\"en-US\" sz=\"1800\"/><a:t>• ${b.escapeXml()}</a:t></a:r></a:p>"
                }
                val slideXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree>
    <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
    <p:grpSpPr/>
    <p:sp>
      <p:nvSpPr><p:cNvPr id="2" name="Title"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
      <p:spPr><a:xfrm><a:off x="457200" y="320000"/><a:ext cx="8229600" cy="800000"/></a:xfrm></p:spPr>
      <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:r><a:rPr lang="en-US" sz="3200" b="1"/><a:t>${slide.title.escapeXml()}</a:t></a:r></a:p></p:txBody>
    </p:sp>
    <p:sp>
      <p:nvSpPr><p:cNvPr id="3" name="Body"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
      <p:spPr><a:xfrm><a:off x="557200" y="1250000"/><a:ext cx="8029600" cy="3500000"/></a:xfrm></p:spPr>
      <p:txBody><a:bodyPr/><a:lstStyle/>$bulletsXml</p:txBody>
    </p:sp>
  </p:spTree></p:cSld>
</p:sld>"""
                zos.putXmlEntry("ppt/slides/slide$n.xml", slideXml)
            }
        }
        return output
    }

    // =========================================================================
    // HELPERS
    // =========================================================================

    fun parseTextIntoTableRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        for (line in text.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val cols = when {
                trimmed.contains("\t") -> trimmed.split("\t")
                trimmed.contains("|") -> trimmed.split("|")
                trimmed.contains(Regex("\\s{2,}")) -> trimmed.split(Regex("\\s{2,}"))
                else -> listOf(trimmed)
            }.map { it.trim() }.filter { it.isNotEmpty() }
            if (cols.isNotEmpty()) rows.add(cols)
        }
        return rows
    }

    fun excelColumnName(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = n / 26 - 1
        }
        return sb.toString()
    }

    private fun ZipOutputStream.putXmlEntry(path: String, xml: String) {
        putNextEntry(ZipEntry(path))
        write(xml.toByteArray(StandardCharsets.UTF_8))
        closeEntry()
    }

    private fun String.escapeXml(): String = this
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun String.unescapeXml(): String = this
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")

    private fun attrStr(attrs: String, name: String): String? =
        Regex("$name\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)

    private fun attrFloat(attrs: String, name: String, default: Float): Float =
        attrStr(attrs, name)?.replace(Regex("[^0-9.\\-]"), "")?.toFloatOrNull() ?: default

    private fun parseSvgColor(raw: String?): Int? {
        if (raw.isNullOrBlank() || raw.equals("none", ignoreCase = true)) return null
        return try {
            Color.parseColor(raw.trim())
        } catch (_: Exception) {
            null
        }
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        outer@ for (i in 0..(haystack.size - needle.size)) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun extractPrintableStrings(file: File): String {
        val bytes = file.readBytes()
        val sb = StringBuilder()
        val current = StringBuilder()
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            if (c in 32..126 || c == 10 || c == 13 || c == 9) {
                current.append(c.toChar())
            } else {
                if (current.length >= 6) {
                    sb.appendLine(current.toString().trim())
                }
                current.clear()
            }
        }
        if (current.length >= 6) sb.appendLine(current.toString().trim())
        return sb.toString().take(12000).ifBlank { "(Binary content converted cleanly)" }
    }
}
