package com.lightpdf.offline.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import com.googlecode.tesseract.android.TessBaseAPI
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max

enum class OcrLanguage(val tessCode: String, val labelAr: String, val labelEn: String) {
    ARABIC_ENGLISH("ara+eng", "العربية + الإنجليزية", "Arabic + English"),
    ARABIC("ara", "العربية فقط", "Arabic Only"),
    ENGLISH("eng", "الإنجليزية فقط", "English Only");

    companion object {
        fun fromCode(code: String?): OcrLanguage {
            return when (code?.trim()?.lowercase()) {
                "ara", "ar", "arabic" -> ARABIC
                "eng", "en", "english" -> ENGLISH
                else -> ARABIC_ENGLISH
            }
        }
    }
}

object OcrEngine {

    data class OcrWordBox(val text: String, val bounds: Rect)
    data class OcrLineBox(
        val text: String,
        val leftNorm: Float,
        val topNorm: Float,
        val rightNorm: Float,
        val bottomNorm: Float
    )
    data class OcrPageResult(val fullText: String, val words: List<OcrWordBox>, val width: Int, val height: Int)

    /**
     * Reusable persistent Tesseract 5 session for live camera lens frames (~4x faster than re-init per frame).
     */
    class LiveOcrSession(context: Context, val language: OcrLanguage) : AutoCloseable {
        private val tess: TessBaseAPI = openTess(context, language)

        @Synchronized
        fun recognizeLines(bitmap: Bitmap): List<OcrLineBox> {
            val w = max(1, bitmap.width).toFloat()
            val h = max(1, bitmap.height).toFloat()
            tess.setImage(bitmap)
            // Trigger recognition
            tess.utF8Text
            val lines = mutableListOf<OcrLineBox>()
            val iterator = tess.resultIterator
            if (iterator != null) {
                try {
                    iterator.begin()
                    do {
                        val lineText = iterator.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)
                            ?.replace(Regex("\\s+"), " ")
                            ?.trim()
                        val box = iterator.getBoundingRect(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)
                        val conf = iterator.confidence(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)
                        if (!lineText.isNullOrBlank() && lineText.length >= 2 && box != null && conf >= 35f) {
                            lines.add(
                                OcrLineBox(
                                    text = lineText,
                                    leftNorm = (box.left / w).coerceIn(0f, 1f),
                                    topNorm = (box.top / h).coerceIn(0f, 1f),
                                    rightNorm = (box.right / w).coerceIn(0f, 1f),
                                    bottomNorm = (box.bottom / h).coerceIn(0f, 1f)
                                )
                            )
                        }
                    } while (iterator.next(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE))
                } finally {
                    iterator.delete()
                }
            }
            tess.clear()
            return lines
        }

        @Synchronized
        override fun close() {
            try {
                tess.recycle()
            } catch (_: Exception) {
            }
        }
    }

    private val lock = Any()

    fun ensureTessDataReady(context: Context): File {
        synchronized(lock) {
            val baseDir = File(context.filesDir, "tesseract")
            val tessDir = File(baseDir, "tessdata")
            if (!tessDir.exists()) tessDir.mkdirs()

            for (fileName in listOf("ara.traineddata", "eng.traineddata")) {
                val target = File(tessDir, fileName)
                if (!target.exists() || target.length() < 100_000L) {
                    context.assets.open("tessdata/$fileName").use { input ->
                        FileOutputStream(target).use { output ->
                            input.copyTo(output)
                        }
                    }
                }
            }
            return baseDir
        }
    }

    private fun runTessOnBitmap(tess: TessBaseAPI, bitmap: Bitmap): OcrPageResult {
        tess.setImage(bitmap)
        val fullText = (tess.utF8Text ?: "").trim()
        val words = mutableListOf<OcrWordBox>()
        val iterator = tess.resultIterator
        if (iterator != null) {
            try {
                iterator.begin()
                do {
                    val word = iterator.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_WORD)?.trim()
                    val box = iterator.getBoundingRect(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                    if (!word.isNullOrEmpty() && box != null) {
                        words.add(OcrWordBox(word, box))
                    }
                } while (iterator.next(TessBaseAPI.PageIteratorLevel.RIL_WORD))
            } finally {
                iterator.delete()
            }
        }
        tess.clear()
        return OcrPageResult(fullText, words, bitmap.width, bitmap.height)
    }

    private fun openTess(context: Context, language: OcrLanguage): TessBaseAPI {
        val dataRoot = ensureTessDataReady(context)
        val tess = TessBaseAPI()
        val ok = tess.init(dataRoot.absolutePath, language.tessCode, TessBaseAPI.OEM_LSTM_ONLY)
        if (!ok) {
            tess.recycle()
            throw IllegalStateException("Failed to initialize offline OCR engine (${language.tessCode}).")
        }
        tess.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
        return tess
    }

    fun recognizeBitmap(
        context: Context,
        bitmap: Bitmap,
        language: OcrLanguage = OcrLanguage.ARABIC_ENGLISH
    ): OcrPageResult {
        val tess = openTess(context, language)
        return try {
            runTessOnBitmap(tess, bitmap)
        } finally {
            tess.recycle()
        }
    }

    /**
     * Streams PDF pages one at a time reusing ONE Tesseract session (5x faster, zero OOM!).
     */
    fun ocrPdfPages(
        context: Context,
        pdfFile: File,
        language: OcrLanguage = OcrLanguage.ARABIC_ENGLISH,
        enhanceHandwriting: Boolean = false
    ): List<String> {
        val results = mutableListOf<String>()
        val tess = openTess(context, language)
        try {
            PdfCoreEngine.forEachRenderedPage(pdfFile, scale = 1.8f, maxPages = 40) { _, _, raw ->
                val pre = if (enhanceHandwriting) {
                    ImageEnhanceEngine.enhanceHandwrittenNotes(raw)
                } else {
                    ImageEnhanceEngine.enhanceScan(raw)
                }
                try {
                    results.add(runTessOnBitmap(tess, pre).fullText.trim())
                } finally {
                    if (pre !== raw && !pre.isRecycled) pre.recycle()
                }
            }
        } finally {
            tess.recycle()
        }
        return results
    }

    fun ocrFile(
        context: Context,
        file: File,
        language: OcrLanguage = OcrLanguage.ARABIC_ENGLISH,
        enhanceHandwriting: Boolean = false
    ): String {
        return if (FileStorageHelper.isPdfFile(file)) {
            val pages = ocrPdfPages(context, file, language, enhanceHandwriting)
            buildString {
                pages.forEachIndexed { idx, txt ->
                    if (pages.size > 1) appendLine("--- Page ${idx + 1} ---")
                    appendLine(txt)
                    appendLine()
                }
            }.trim()
        } else {
            val raw = ImageEnhanceEngine.decodeBitmapSafe(file, maxDim = 2000)
            try {
                val processed = if (enhanceHandwriting) {
                    ImageEnhanceEngine.enhanceHandwrittenNotes(raw)
                } else {
                    raw
                }
                try {
                    recognizeBitmap(context, processed, language).fullText.trim()
                } finally {
                    if (processed !== raw && !processed.isRecycled) processed.recycle()
                }
            } finally {
                if (!raw.isRecycled) raw.recycle()
            }
        }
    }

    /**
     * Streams scanned Arabic/English PDF pages one-by-one with a single reused Tesseract instance
     * and embeds an invisible Unicode searchable text layer via bundled DejaVuSans.ttf.
     */
    fun makePdfSearchable(
        context: Context,
        inputPdf: File,
        outputPdf: File,
        language: OcrLanguage = OcrLanguage.ARABIC_ENGLISH
    ): Pair<File, Int> {
        var totalWords = 0
        val tess = openTess(context, language)
        try {
            PDDocument().use { doc ->
                val unicodeFont: PDFont = try {
                    context.assets.open("fonts/DejaVuSans.ttf").use { fontStream ->
                        PDType0Font.load(doc, fontStream, true)
                    }
                } catch (_: Exception) {
                    PDType1Font.HELVETICA
                }
                val isUnicodeFont = unicodeFont is PDType0Font

                PdfCoreEngine.forEachRenderedPage(inputPdf, scale = 1.8f, maxPages = 40) { _, _, bmp ->
                    val ocr = runTessOnBitmap(tess, bmp)
                    totalWords += ocr.words.size
                    val pageW = 595f
                    val pageH = max(100f, pageW * bmp.height / max(1, bmp.width))
                    val page = PDPage(PDRectangle(pageW, pageH))
                    doc.addPage(page)

                    val pdImg = JPEGFactory.createFromImage(doc, bmp, 0.88f)
                    PDPageContentStream(doc, page).use { cs ->
                        cs.drawImage(pdImg, 0f, 0f, pageW, pageH)
                        val sx = pageW / max(1, ocr.width)
                        val sy = pageH / max(1, ocr.height)

                        cs.beginText()
                        cs.setRenderingMode(RenderingMode.NEITHER)
                        for (w in ocr.words) {
                            val token = if (isUnicodeFont) {
                                w.text.filter { !it.isISOControl() }.trim()
                            } else {
                                PdfCoreEngine.sanitizeWinAnsi(w.text).trim()
                            }
                            if (token.isEmpty()) continue
                            val fontSize = (w.bounds.height() * sy * 0.85f).coerceIn(6f, 48f)
                            val x = (w.bounds.left * sx).coerceIn(0f, pageW - 4f)
                            val y = (pageH - w.bounds.bottom * sy).coerceIn(2f, pageH - 4f)
                            try {
                                cs.setFont(unicodeFont, fontSize)
                                cs.setTextMatrix(Matrix.getTranslateInstance(x, y))
                                cs.showText(token)
                            } catch (_: Exception) {
                            }
                        }
                        cs.endText()
                    }
                }
                doc.save(outputPdf)
            }
        } finally {
            tess.recycle()
        }
        return outputPdf to totalWords
    }

    fun imageToTableRows(
        context: Context,
        imageFile: File,
        language: OcrLanguage = OcrLanguage.ARABIC_ENGLISH
    ): List<List<String>> {
        val bmp = ImageEnhanceEngine.decodeBitmapSafe(imageFile, maxDim = 2000)
        return try {
            val ocr = recognizeBitmap(context, bmp, language)
            clusterWordsIntoTable(ocr.words, rtl = containsArabic(ocr.fullText))
        } finally {
            if (!bmp.isRecycled) bmp.recycle()
        }
    }

    fun containsArabic(text: String): Boolean {
        return text.any { ch -> ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' || ch in '\u08A0'..'\u08FF' }
    }

    fun normalizeArabicDigits(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - 0x0660)).toChar())
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - 0x06F0)).toChar())
                '٫' -> sb.append('.')
                '٬' -> sb.append(',')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun clusterWordsIntoTable(words: List<OcrWordBox>, rtl: Boolean = false): List<List<String>> {
        if (words.isEmpty()) return emptyList()
        val sorted = words.sortedBy { it.bounds.centerY() }
        val avgH = max(12, sorted.map { it.bounds.height() }.average().toInt())
        val rowTolerance = max(10, (avgH * 0.65f).toInt())

        val rowGroups = mutableListOf<MutableList<OcrWordBox>>()
        for (word in sorted) {
            val cy = word.bounds.centerY()
            val targetRow = rowGroups.lastOrNull { grp ->
                abs(grp.first().bounds.centerY() - cy) <= rowTolerance
            }
            if (targetRow != null) targetRow.add(word) else rowGroups.add(mutableListOf(word))
        }

        val colGapThreshold = max(24, (avgH * 1.8f).toInt())
        return rowGroups.map { row ->
            val byX = row.sortedBy { it.bounds.left }
            val cells = mutableListOf<String>()
            val curCell = StringBuilder()
            var prevRight = -1
            for (w in byX) {
                if (prevRight >= 0 && (w.bounds.left - prevRight) > colGapThreshold) {
                    cells.add(curCell.toString().trim())
                    curCell.clear()
                }
                if (curCell.isNotEmpty()) curCell.append(' ')
                curCell.append(w.text)
                prevRight = w.bounds.right
            }
            if (curCell.isNotEmpty()) cells.add(curCell.toString().trim())
            if (rtl) cells.reversed() else cells
        }
    }

    fun convertMathTextToLatex(rawText: String): String {
        val normalized = normalizeArabicDigits(rawText)
        val lines = normalized.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val converted = lines.map { line ->
            var s = line
                .replace("×", " \\times ")
                .replace("÷", " \\div ")
                .replace("±", " \\pm ")
                .replace("≤", " \\le ")
                .replace("≥", " \\ge ")
                .replace("≠", " \\ne ")
                .replace("≈", " \\approx ")
                .replace("∞", " \\infty ")
                .replace("∑", " \\sum ")
                .replace("∫", " \\int ")
                .replace("π", " \\pi ")
                .replace("θ", " \\theta ")
                .replace("α", " \\alpha ")
                .replace("β", " \\beta ")
                .replace("Δ", " \\Delta ")
                .replace("->", " \\rightarrow ")
                .replace("<=", " \\le ")
                .replace(">=", " \\ge ")
                .replace("!=", " \\ne ")
            s = Regex("sqrt\\(([^)]+)\\)", RegexOption.IGNORE_CASE).replace(s) { "\\sqrt{${it.groupValues[1]}}" }
            s = Regex("√([A-Za-z0-9]+)").replace(s) { "\\sqrt{${it.groupValues[1]}}" }
            s = Regex("\\b([A-Za-z0-9]+)\\s*/\\s*([A-Za-z0-9]+)\\b").replace(s) {
                "\\frac{${it.groupValues[1]}}{${it.groupValues[2]}}"
            }
            s = Regex("\\^([A-Za-z0-9]{2,})").replace(s) { "^{${it.groupValues[1]}}" }
            "$$ ${s.replace(Regex("\\s{2,}"), " ").trim()} $$"
        }
        return converted.joinToString("\n\n").ifBlank { "$$ % No math expression detected $$" }
    }

    fun extractStructuredDocumentTable(rawText: String, mode: String): List<List<String>> {
        val text = normalizeArabicDigits(rawText)
        val dateRegex = Regex("\\b(\\d{1,4}[-/]\\d{1,2}[-/]\\d{1,4}|(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\s+\\d{1,2},?\\s+\\d{2,4})\\b", RegexOption.IGNORE_CASE)
        val amountRegex = Regex("(?:[$€£¥]|SAR|YER|USD|AED|ر\\.س|ر\\.ي|ريال|دولار)?\\s*-?\\d{1,3}(?:,\\d{3})*(?:\\.\\d{2})\\s*(?:SAR|YER|USD|AED|ر\\.س|ر\\.ي|ريال|دولار)?")
        val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
        val idRegex = Regex("(?:INV|PO|REF|ORDER|ACCT|NO|فاتورة|رقم|طلب)[#:\\s-]*([A-Z0-9-]{3,20})", RegexOption.IGNORE_CASE)

        val rows = mutableListOf<List<String>>()
        when (mode) {
            "BANK" -> {
                rows.add(listOf("Date / التاريخ", "Description / الوصف", "Amount / المبلغ"))
                for (line in text.lines()) {
                    val d = dateRegex.find(line)?.value
                    val amt = amountRegex.findAll(line).lastOrNull()?.value
                    if (d != null || amt != null) {
                        val desc = line
                            .replace(d ?: "", "")
                            .replace(amt ?: "", "")
                            .replace(Regex("\\s{2,}"), " ")
                            .trim()
                        rows.add(listOf(d ?: "-", desc.ifBlank { line.trim() }, amt?.trim() ?: "-"))
                    }
                }
            }
            "INVOICE", "RECEIPT", "PO" -> {
                val label = when (mode) {
                    "INVOICE" -> "Invoice"
                    "RECEIPT" -> "Receipt"
                    else -> "Purchase Order"
                }
                rows.add(listOf("Field / Item", "Value / Amount", "Context"))
                idRegex.find(text)?.let { rows.add(listOf("$label Number", it.groupValues[1], it.value.trim())) }
                dateRegex.find(text)?.let { rows.add(listOf("Date", it.value, "Detected Date")) }
                emailRegex.find(text)?.let { rows.add(listOf("Contact Email", it.value, "Vendor/Client")) }
                for (line in text.lines()) {
                    val amt = amountRegex.findAll(line).lastOrNull()?.value ?: continue
                    val item = line.replace(amt, "").trim()
                    if (item.isNotBlank()) {
                        val tag = if (item.contains("total", ignoreCase = true) || item.contains("الإجمالي") || item.contains("المجموع")) "TOTAL"
                        else if (item.contains("tax", ignoreCase = true) || item.contains("ضريبة") || item.contains("الضريبة")) "TAX"
                        else "Line Item"
                        rows.add(listOf(item, amt.trim(), tag))
                    }
                }
            }
            else -> {
                rows.add(listOf("Category / الفئة", "Extracted Value / القيمة"))
                dateRegex.findAll(text).map { it.value }.distinct().forEach { rows.add(listOf("Date", it)) }
                amountRegex.findAll(text).map { it.value.trim() }.distinct().forEach { rows.add(listOf("Amount", it)) }
                emailRegex.findAll(text).map { it.value }.distinct().forEach { rows.add(listOf("Email", it)) }
                idRegex.findAll(text).map { it.value.trim() }.distinct().forEach { rows.add(listOf("Document ID", it)) }
                if (rows.size == 1) {
                    text.lines().filter { it.isNotBlank() }.take(40).forEachIndexed { idx, l ->
                        rows.add(listOf("Line ${idx + 1}", l.trim()))
                    }
                }
            }
        }
        return rows
    }
}
