package com.lightpdf.offline.engine

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.RenderingMode
import kotlinx.coroutines.tasks.await
import java.io.File
import kotlin.math.abs
import kotlin.math.max

object OcrEngine {

    data class OcrWordBox(val text: String, val bounds: Rect)
    data class OcrPageResult(val fullText: String, val words: List<OcrWordBox>, val width: Int, val height: Int)

    suspend fun recognizeBitmap(bitmap: Bitmap): OcrPageResult {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val input = InputImage.fromBitmap(bitmap, 0)
        val result: Text = recognizer.process(input).await()
        val words = mutableListOf<OcrWordBox>()
        for (block in result.textBlocks) {
            for (line in block.lines) {
                for (element in line.elements) {
                    val box = element.boundingBox ?: continue
                    words.add(OcrWordBox(element.text, box))
                }
            }
        }
        return OcrPageResult(
            fullText = result.text,
            words = words,
            width = bitmap.width,
            height = bitmap.height
        )
    }

    suspend fun ocrFile(file: File, enhanceHandwriting: Boolean = false): String {
        return if (file.extension.equals("pdf", ignoreCase = true)) {
            val bitmaps = PdfCoreEngine.renderAllPages(file, scale = 2.0f, maxPages = 30)
            val sb = StringBuilder()
            try {
                bitmaps.forEachIndexed { idx, raw ->
                    val processed = if (enhanceHandwriting) ImageEnhanceEngine.enhanceHandwrittenNotes(raw) else raw
                    val res = recognizeBitmap(processed)
                    if (processed !== raw) processed.recycle()
                    if (bitmaps.size > 1) sb.appendLine("--- Page ${idx + 1} ---")
                    sb.appendLine(res.fullText.trim())
                    sb.appendLine()
                }
            } finally {
                bitmaps.forEach { it.recycle() }
            }
            sb.toString().trim()
        } else {
            val raw = ImageEnhanceEngine.decodeBitmapSafe(file, maxDim = 2400)
            try {
                val processed = if (enhanceHandwriting) ImageEnhanceEngine.enhanceHandwrittenNotes(raw) else raw
                try {
                    recognizeBitmap(processed).fullText.trim()
                } finally {
                    if (processed !== raw) processed.recycle()
                }
            } finally {
                raw.recycle()
            }
        }
    }

    /**
     * Converts a scanned PDF into a truly searchable PDF by embedding an invisible OCR text layer
     * aligned with every recognized word's bounding box.
     */
    suspend fun makePdfSearchable(inputPdf: File, outputPdf: File): Pair<File, Int> {
        val bitmaps = PdfCoreEngine.renderAllPages(inputPdf, scale = 2.0f, maxPages = 25)
        var totalWords = 0
        try {
            PDDocument().use { doc ->
                val font = PDType1Font.HELVETICA
                for (bmp in bitmaps) {
                    val ocr = recognizeBitmap(bmp)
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
                        cs.setRenderingMode(RenderingMode.NEITHER) // Invisible selectable text layer
                        for (w in ocr.words) {
                            val safe = PdfCoreEngine.sanitizeWinAnsi(w.text).trim()
                            if (safe.isEmpty()) continue
                            val fontSize = (w.bounds.height() * sy * 0.85f).coerceIn(6f, 48f)
                            val x = (w.bounds.left * sx).coerceIn(0f, pageW - 4f)
                            val y = (pageH - w.bounds.bottom * sy).coerceIn(2f, pageH - 4f)
                            cs.setFont(font, fontSize)
                            cs.setTextMatrix(com.tom_roush.pdfbox.util.Matrix.getTranslateInstance(x, y))
                            cs.showText(safe)
                        }
                        cs.endText()
                    }
                }
                doc.save(outputPdf)
            }
        } finally {
            bitmaps.forEach { it.recycle() }
        }
        return outputPdf to totalWords
    }

    /**
     * Recognizes table cells in an image by clustering OCR words by Y-row and X-column coordinates.
     */
    suspend fun imageToTableRows(imageFile: File): List<List<String>> {
        val bmp = ImageEnhanceEngine.decodeBitmapSafe(imageFile, maxDim = 2400)
        return try {
            val ocr = recognizeBitmap(bmp)
            clusterWordsIntoTable(ocr.words)
        } finally {
            bmp.recycle()
        }
    }

    fun clusterWordsIntoTable(words: List<OcrWordBox>): List<List<String>> {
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
            cells
        }
    }

    /**
     * Converts OCR-recognized mathematical expressions into clean LaTeX markup offline.
     */
    fun convertMathTextToLatex(rawText: String): String {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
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
            // sqrt(x) -> \sqrt{x}
            s = Regex("sqrt\\(([^)]+)\\)", RegexOption.IGNORE_CASE).replace(s) { "\\sqrt{${it.groupValues[1]}}" }
            s = Regex("√([A-Za-z0-9]+)").replace(s) { "\\sqrt{${it.groupValues[1]}}" }
            // a/b -> \frac{a}{b} for simple tokens
            s = Regex("\\b([A-Za-z0-9]+)\\s*/\\s*([A-Za-z0-9]+)\\b").replace(s) {
                "\\frac{${it.groupValues[1]}}{${it.groupValues[2]}}"
            }
            // x^23 -> x^{23}
            s = Regex("\\^([A-Za-z0-9]{2,})").replace(s) { "^{${it.groupValues[1]}}" }
            "$$ ${s.replace(Regex("\\s{2,}"), " ").trim()} $$"
        }
        return converted.joinToString("\n\n").ifBlank { "$$ % No math expression detected $$" }
    }

    /**
     * Structured offline financial & document data extractor for Bank Statements, Invoices,
     * Receipts, Purchase Orders, and general Document Data Extraction.
     */
    fun extractStructuredDocumentTable(text: String, mode: String): List<List<String>> {
        val dateRegex = Regex("\\b(\\d{1,4}[-/]\\d{1,2}[-/]\\d{1,4}|(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\s+\\d{1,2},?\\s+\\d{2,4})\\b", RegexOption.IGNORE_CASE)
        val amountRegex = Regex("([$€£¥]?\\s*-?\\d{1,3}(?:,\\d{3})*(?:\\.\\d{2}))")
        val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
        val idRegex = Regex("\\b(?:INV|PO|REF|ORDER|ACCT|NO)[#:\\s-]*([A-Z0-9-]{3,20})", RegexOption.IGNORE_CASE)

        val rows = mutableListOf<List<String>>()
        when (mode) {
            "BANK" -> {
                rows.add(listOf("Date", "Description", "Amount"))
                for (line in text.lines()) {
                    val d = dateRegex.find(line)?.value
                    val amt = amountRegex.findAll(line).lastOrNull()?.value
                    if (d != null || amt != null) {
                        val desc = line
                            .replace(d ?: "", "")
                            .replace(amt ?: "", "")
                            .replace(Regex("\\s{2,}"), " ")
                            .trim()
                        rows.add(listOf(d ?: "-", desc.ifBlank { line.trim() }, amt ?: "-"))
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
                idRegex.find(text)?.let { rows.add(listOf("$label Number", it.groupValues[1], it.value)) }
                dateRegex.find(text)?.let { rows.add(listOf("Date", it.value, "Detected Date")) }
                emailRegex.find(text)?.let { rows.add(listOf("Contact Email", it.value, "Vendor/Client")) }
                for (line in text.lines()) {
                    val amt = amountRegex.findAll(line).lastOrNull()?.value ?: continue
                    val item = line.replace(amt, "").trim()
                    if (item.isNotBlank()) {
                        val tag = if (item.contains("total", ignoreCase = true)) "TOTAL"
                        else if (item.contains("tax", ignoreCase = true)) "TAX"
                        else "Line Item"
                        rows.add(listOf(item, amt.trim(), tag))
                    }
                }
            }
            else -> {
                rows.add(listOf("Category", "Extracted Value"))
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
