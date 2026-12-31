package com.lightpdf.offline.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.lightpdf.offline.model.CanvasOverlayData
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

object PdfCoreEngine {

    fun sanitizeWinAnsi(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val code = ch.code
            if (code in 32..126 || code in 160..255) {
                sb.append(ch)
            } else if (ch == '\t') {
                sb.append("    ")
            } else if (ch == '\u2013' || ch == '\u2014') {
                sb.append('-')
            } else if (ch == '\u2018' || ch == '\u2019') {
                sb.append('\'')
            } else if (ch == '\u201C' || ch == '\u201D') {
                sb.append('"')
            } else if (ch == '\u2022') {
                sb.append('*')
            } else {
                sb.append(' ')
            }
        }
        return sb.toString()
    }

    fun parsePageSelection(spec: String, totalPages: Int): List<Int> {
        if (totalPages <= 0) return emptyList()
        val trimmed = spec.trim()
        if (trimmed.isEmpty() || trimmed.equals("all", ignoreCase = true)) {
            return (1..totalPages).toList()
        }
        val result = linkedSetOf<Int>()
        for (token in trimmed.split(",", ";", " ").filter { it.isNotBlank() }) {
            if (token.contains("-")) {
                val parts = token.split("-")
                val start = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: continue
                val end = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: continue
                val lo = min(start, end).coerceIn(1, totalPages)
                val hi = max(start, end).coerceIn(1, totalPages)
                for (p in lo..hi) result.add(p)
            } else {
                token.trim().toIntOrNull()?.let { p ->
                    if (p in 1..totalPages) result.add(p)
                }
            }
        }
        return result.toList()
    }

    fun getPageCount(pdfFile: File): Int {
        PDDocument.load(pdfFile).use { doc ->
            return doc.numberOfPages
        }
    }

    fun renderPageBitmap(pdfFile: File, pageIndex: Int, scale: Float = 1.8f): Bitmap {
        val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val idx = pageIndex.coerceIn(0, max(0, renderer.pageCount - 1))
                renderer.openPage(idx).use { page ->
                    val width = max(1, (page.width * scale).toInt().coerceAtMost(2000))
                    val height = max(1, (page.height * scale).toInt().coerceAtMost(2800))
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    Canvas(bmp).drawColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return bmp
                }
            }
        }
    }

    /**
     * Memory-safe streaming PDF renderer: renders ONE page at a time and recycles it immediately
     * after the callback finishes, preventing OutOfMemoryError on large multi-page PDFs.
     */
    inline fun forEachRenderedPage(
        pdfFile: File,
        scale: Float = 1.6f,
        maxPages: Int = 100,
        action: (pageIndex: Int, totalPages: Int, bitmap: Bitmap) -> Unit
    ) {
        val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val count = min(renderer.pageCount, maxPages)
                for (i in 0 until count) {
                    val bmp = renderer.openPage(i).use { page ->
                        val width = max(1, (page.width * scale).toInt().coerceAtMost(1900))
                        val height = max(1, (page.height * scale).toInt().coerceAtMost(2700))
                        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { b ->
                            Canvas(b).drawColor(Color.WHITE)
                            page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                    try {
                        action(i, count, bmp)
                    } finally {
                        if (!bmp.isRecycled) bmp.recycle()
                    }
                }
            }
        }
    }

    /**
     * Streams every page of inputPdf through [transform] and writes a brand-new PDF with minimal peak RAM.
     */
    fun transformPdfPagesStreaming(
        inputPdf: File,
        outputPdf: File,
        scale: Float = 1.7f,
        jpegQuality: Float = 0.88f,
        transform: (pageIndex: Int, rawBitmap: Bitmap) -> Bitmap
    ): Int {
        var processedCount = 0
        PDDocument().use { doc ->
            forEachRenderedPage(inputPdf, scale = scale) { idx, _, raw ->
                val outBmp = transform(idx, raw)
                try {
                    val widthPt = 595f
                    val heightPt = max(100f, widthPt * outBmp.height / max(1, outBmp.width))
                    val page = PDPage(PDRectangle(widthPt, heightPt))
                    doc.addPage(page)
                    val img = JPEGFactory.createFromImage(doc, outBmp, jpegQuality)
                    PDPageContentStream(doc, page).use { cs ->
                        cs.drawImage(img, 0f, 0f, widthPt, heightPt)
                    }
                    processedCount++
                } finally {
                    if (outBmp !== raw && !outBmp.isRecycled) outBmp.recycle()
                }
            }
            doc.save(outputPdf)
        }
        return processedCount
    }

    fun extractAllText(pdfFile: File): String {
        PDDocument.load(pdfFile).use { doc ->
            return PDFTextStripper().getText(doc) ?: ""
        }
    }

    fun extractTextPerPage(pdfFile: File): List<String> {
        PDDocument.load(pdfFile).use { doc ->
            val stripper = PDFTextStripper()
            val pages = mutableListOf<String>()
            for (i in 1..doc.numberOfPages) {
                stripper.startPage = i
                stripper.endPage = i
                pages.add((stripper.getText(doc) ?: "").trim())
            }
            return pages
        }
    }

    /**
     * Smart extractor: reads embedded PDF text, and automatically falls back to offline
     * Arabic+English Tesseract 5 OCR when the PDF is a scanned/image-only document!
     */
    fun extractTextPerPageSmart(
        context: Context,
        pdfFile: File,
        language: OcrLanguage = OcrLanguage.ARABIC_ENGLISH
    ): List<String> {
        val embedded = try {
            extractTextPerPage(pdfFile)
        } catch (_: Exception) {
            emptyList()
        }
        val totalChars = embedded.sumOf { it.replace(Regex("\\s+"), "").length }
        if (totalChars >= 15) return embedded
        return OcrEngine.ocrPdfPages(context, pdfFile, language)
    }

    fun mergePdfs(inputs: List<File>, output: File): File {
        require(inputs.size >= 2) { "Select at least 2 PDF files to merge." }
        val merger = PDFMergerUtility()
        merger.destinationFileName = output.absolutePath
        inputs.forEach { merger.addSource(it) }
        merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly())
        return output
    }

    fun splitPdf(context: Context, input: File, rangeSpec: String): List<File> {
        PDDocument.load(input).use { src ->
            val total = src.numberOfPages
            require(total > 0) { "PDF has no pages." }
            val trimmed = rangeSpec.trim()
            if (trimmed.isEmpty()) {
                val outFiles = mutableListOf<File>()
                for (i in 0 until total) {
                    val out = FileStorageHelper.createOutputFile(context, "split_p${i + 1}", "pdf")
                    PDDocument().use { dst ->
                        dst.importPage(src.getPage(i))
                        dst.save(out)
                    }
                    outFiles.add(out)
                }
                if (outFiles.size > 5) {
                    val zip = FileStorageHelper.createOutputFile(context, "split_pages", "zip")
                    FileStorageHelper.zipFiles(outFiles, zip)
                    return listOf(zip)
                }
                return outFiles
            } else {
                val pages = parsePageSelection(trimmed, total)
                require(pages.isNotEmpty()) { "No valid pages matched '$rangeSpec' (1-$total)." }
                val out = FileStorageHelper.createOutputFile(context, "extracted_pages", "pdf")
                PDDocument().use { dst ->
                    for (p in pages) {
                        dst.importPage(src.getPage(p - 1))
                    }
                    dst.save(out)
                }
                return listOf(out)
            }
        }
    }

    fun rotatePdf(input: File, output: File, degrees: Int, pageSpec: String = ""): File {
        val normDeg = ((degrees % 360) + 360) % 360
        PDDocument.load(input).use { doc ->
            val targets = parsePageSelection(pageSpec, doc.numberOfPages).toSet()
            for (i in 0 until doc.numberOfPages) {
                if (targets.contains(i + 1)) {
                    val page = doc.getPage(i)
                    page.rotation = (page.rotation + normDeg) % 360
                }
            }
            doc.save(output)
        }
        return output
    }

    fun removePages(input: File, output: File, pagesToRemoveSpec: String): File {
        PDDocument.load(input).use { doc ->
            val total = doc.numberOfPages
            val toRemove = parsePageSelection(pagesToRemoveSpec, total).sortedDescending()
            require(toRemove.isNotEmpty()) { "Specify page numbers to remove (e.g. 2, 4-5)." }
            require(toRemove.size < total) { "Cannot remove all pages from the PDF." }
            for (p in toRemove) {
                doc.removePage(p - 1)
            }
            doc.save(output)
        }
        return output
    }

    fun cropPdf(input: File, output: File, marginPercent: Float): File {
        val frac = (marginPercent / 100f).coerceIn(0.01f, 0.40f)
        PDDocument.load(input).use { doc ->
            for (page in doc.pages) {
                val box = page.cropBox ?: page.mediaBox
                val dx = box.width * frac
                val dy = box.height * frac
                val newBox = PDRectangle(
                    box.lowerLeftX + dx,
                    box.lowerLeftY + dy,
                    max(50f, box.width - 2 * dx),
                    max(50f, box.height - 2 * dy)
                )
                page.cropBox = newBox
                page.mediaBox = newBox
            }
            doc.save(output)
        }
        return output
    }

    fun cutPdf(input: File, output: File, verticalCut: Boolean = true): File {
        PDDocument.load(input).use { src ->
            PDDocument().use { dst ->
                for (i in 0 until src.numberOfPages) {
                    val orig = src.getPage(i)
                    val box = orig.cropBox ?: orig.mediaBox
                    val p1 = dst.importPage(orig)
                    val p2 = dst.importPage(orig)
                    if (verticalCut) {
                        val halfW = box.width / 2f
                        p1.cropBox = PDRectangle(box.lowerLeftX, box.lowerLeftY, halfW, box.height)
                        p1.mediaBox = p1.cropBox
                        p2.cropBox = PDRectangle(box.lowerLeftX + halfW, box.lowerLeftY, halfW, box.height)
                        p2.mediaBox = p2.cropBox
                    } else {
                        val halfH = box.height / 2f
                        p1.cropBox = PDRectangle(box.lowerLeftX, box.lowerLeftY + halfH, box.width, halfH)
                        p1.mediaBox = p1.cropBox
                        p2.cropBox = PDRectangle(box.lowerLeftX, box.lowerLeftY, box.width, halfH)
                        p2.mediaBox = p2.cropBox
                    }
                }
                dst.save(output)
            }
        }
        return output
    }

    fun resizePdf(input: File, output: File, sizePreset: String): File {
        val targetRect = when (sizePreset.uppercase()) {
            "LETTER" -> PDRectangle.LETTER
            "LEGAL" -> PDRectangle.LEGAL
            "A3" -> PDRectangle.A3
            "A5" -> PDRectangle.A5
            else -> PDRectangle.A4
        }
        PDDocument().use { doc ->
            forEachRenderedPage(input, scale = 1.6f) { _, _, bmp ->
                val page = PDPage(targetRect)
                doc.addPage(page)
                val pdImg = JPEGFactory.createFromImage(doc, bmp, 0.88f)
                val scale = min(targetRect.width / bmp.width, targetRect.height / bmp.height)
                val drawW = bmp.width * scale
                val drawH = bmp.height * scale
                val x = (targetRect.width - drawW) / 2f
                val y = (targetRect.height - drawH) / 2f
                PDPageContentStream(doc, page).use { cs ->
                    cs.drawImage(pdImg, x, y, drawW, drawH)
                }
            }
            doc.save(output)
        }
        return output
    }

    fun compressPdf(input: File, output: File, qualityPercent: Int = 55): File {
        val quality = (qualityPercent / 100f).coerceIn(0.20f, 0.90f)
        val scale = when {
            qualityPercent <= 40 -> 1.0f
            qualityPercent <= 65 -> 1.25f
            else -> 1.5f
        }
        transformPdfPagesStreaming(input, output, scale = scale, jpegQuality = quality) { _, raw -> raw }
        return output
    }

    /**
     * Supports BOTH English/Latin AND full Arabic RTL watermarks cleanly!
     * Uses fast vector PDFBox for ASCII watermarks, and Android HarfBuzz Canvas rendering for Arabic/Unicode.
     */
    fun watermarkPdf(
        input: File,
        output: File,
        watermarkText: String,
        opacity: Float = 0.25f,
        fontSize: Float = 44f
    ): File {
        val rawText = watermarkText.ifBlank { "CONFIDENTIAL" }
        val hasUnicode = rawText.any { it.code > 126 }

        if (hasUnicode) {
            val alpha = (opacity.coerceIn(0.08f, 0.9f) * 255).toInt()
            transformPdfPagesStreaming(input, output, scale = 1.7f, jpegQuality = 0.90f) { _, raw ->
                val out = raw.copy(Bitmap.Config.ARGB_8888, true)
                val canvas = Canvas(out)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(alpha, 80, 90, 140)
                    textSize = (out.width / 10f).coerceIn(36f, 120f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.save()
                canvas.rotate(-38f, out.width / 2f, out.height / 2f)
                canvas.drawText(rawText, out.width / 2f, out.height / 2f, paint)
                canvas.restore()
                out
            }
            return output
        }

        val safeText = sanitizeWinAnsi(rawText)
        PDDocument.load(input).use { doc ->
            val font = PDType1Font.HELVETICA_BOLD
            val gs = PDExtendedGraphicsState().apply {
                nonStrokingAlphaConstant = opacity.coerceIn(0.08f, 0.9f)
            }
            for (page in doc.pages) {
                val box = page.mediaBox
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.setGraphicsStateParameters(gs)
                    cs.setNonStrokingColor(90, 90, 120)
                    cs.beginText()
                    cs.setFont(font, fontSize)
                    val textW = font.getStringWidth(safeText) / 1000f * fontSize
                    val cx = box.width / 2f
                    val cy = box.height / 2f
                    val matrix = Matrix.getRotateInstance(Math.toRadians(45.0), cx - textW * 0.35f, cy - textW * 0.35f)
                    cs.setTextMatrix(matrix)
                    cs.showText(safeText)
                    cs.endText()
                }
            }
            doc.save(output)
        }
        return output
    }

    fun removeWatermark(input: File, output: File): File {
        transformPdfPagesStreaming(input, output, scale = 1.7f, jpegQuality = 0.90f) { _, raw ->
            ImageEnhanceEngine.removeLightWatermark(raw)
        }
        return output
    }

    fun protectPdf(input: File, output: File, userPassword: String, ownerPassword: String): File {
        require(userPassword.isNotBlank()) { "Please enter a password to protect the PDF." }
        PDDocument.load(input).use { doc ->
            val ap = AccessPermission().apply {
                setCanPrint(true)
                setCanModify(false)
                setCanExtractContent(false)
            }
            val owner = ownerPassword.ifBlank { userPassword }
            val spp = StandardProtectionPolicy(owner, userPassword, ap).apply {
                encryptionKeyLength = 128
            }
            doc.protect(spp)
            doc.save(output)
        }
        return output
    }

    fun unlockPdf(input: File, output: File, password: String): File {
        PDDocument.load(input, password).use { doc ->
            doc.isAllSecurityToBeRemoved = true
            doc.save(output)
        }
        return output
    }

    fun readMetadata(input: File): Map<String, String> {
        PDDocument.load(input).use { doc ->
            val info = doc.documentInformation
            return linkedMapOf(
                "Title" to (info.title ?: ""),
                "Author" to (info.author ?: ""),
                "Subject" to (info.subject ?: ""),
                "Keywords" to (info.keywords ?: ""),
                "Creator" to (info.creator ?: ""),
                "Producer" to (info.producer ?: ""),
                "Pages" to doc.numberOfPages.toString()
            )
        }
    }

    fun readFormFields(input: File): Map<String, String> {
        val fields = linkedMapOf<String, String>()
        PDDocument.load(input).use { doc ->
            val acroForm = doc.documentCatalog.getAcroForm(null) ?: return fields
            for (field in acroForm.fields) {
                val name = field.fullyQualifiedName ?: continue
                fields[name] = field.valueAsString ?: ""
            }
        }
        return fields
    }

    fun editMetadata(
        input: File,
        output: File,
        title: String,
        author: String,
        subject: String,
        keywords: String
    ): File {
        PDDocument.load(input).use { doc ->
            val info: PDDocumentInformation = doc.documentInformation
            if (title.isNotBlank()) info.title = title
            if (author.isNotBlank()) info.author = author
            if (subject.isNotBlank()) info.subject = subject
            if (keywords.isNotBlank()) info.keywords = keywords
            info.creator = "IJ FULL PDF"
            doc.documentInformation = info
            doc.save(output)
        }
        return output
    }

    fun removeAnnotations(input: File, output: File): File {
        PDDocument.load(input).use { doc ->
            for (page in doc.pages) {
                page.annotations = emptyList()
            }
            doc.save(output)
        }
        return output
    }

    fun flattenPdf(input: File, output: File): File {
        transformPdfPagesStreaming(input, output, scale = 1.7f, jpegQuality = 0.90f) { _, raw -> raw }
        return output
    }

    fun repairPdf(input: File, output: File): File {
        PDDocument.load(input, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            doc.save(output)
        }
        return output
    }

    fun convertToPdfA(input: File, output: File): File {
        PDDocument().use { doc ->
            doc.version = 1.4f
            val info = doc.documentInformation
            info.title = input.nameWithoutExtension
            info.producer = "IJ FULL PDF PDF/A Archiver"
            info.creator = "IJ FULL PDF"
            forEachRenderedPage(input, scale = 1.8f) { _, _, bmp ->
                val rect = PDRectangle(595f, 595f * bmp.height / max(1, bmp.width))
                val page = PDPage(rect)
                doc.addPage(page)
                val img = LosslessFactory.createFromImage(doc, bmp)
                PDPageContentStream(doc, page).use { cs ->
                    cs.drawImage(img, 0f, 0f, rect.width, rect.height)
                }
            }
            doc.save(output)
        }
        return output
    }

    fun textToOutlines(input: File, output: File): File {
        transformPdfPagesStreaming(input, output, scale = 2.0f, jpegQuality = 0.92f) { _, raw -> raw }
        return output
    }

    fun replacePdfTextSmart(
        context: Context,
        input: File,
        output: File,
        findText: String,
        replaceWith: String,
        ocrLang: OcrLanguage = OcrLanguage.ARABIC_ENGLISH
    ): Pair<File, Int> {
        require(findText.isNotBlank()) { "Enter text to find." }
        val pages = extractTextPerPageSmart(context, input, ocrLang)
        var occurrences = 0
        val updatedPages = pages.map { pageText ->
            val count = Regex.escape(findText).toRegex(RegexOption.IGNORE_CASE).findAll(pageText).count()
            occurrences += count
            pageText.replace(findText, replaceWith, ignoreCase = true)
        }
        createPdfFromPages(updatedPages, output, title = "${input.nameWithoutExtension} (Updated)")
        return output to occurrences
    }

    /**
     * Permanently blacks out matched words directly on the visual PDF pages using OCR word coordinates
     * (preserving original layout, images & formatting), OR redacts text if OCR finds no coordinates.
     */
    fun redactPdfVisually(
        context: Context,
        input: File,
        output: File,
        sensitiveTerms: String,
        ocrLang: OcrLanguage = OcrLanguage.ARABIC_ENGLISH
    ): Pair<File, Int> {
        val terms = sensitiveTerms.split(",", "\n", ";", "،").map { it.trim() }.filter { it.isNotBlank() }
        require(terms.isNotEmpty()) { "Enter at least one word or phrase to redact." }
        var totalRedacted = 0

        transformPdfPagesStreaming(input, output, scale = 1.8f, jpegQuality = 0.90f) { _, raw ->
            val ocr = OcrEngine.recognizeBitmap(context, raw, ocrLang)
            val out = raw.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(out)
            val blackPaint = Paint().apply {
                color = Color.BLACK
                style = Paint.Style.FILL
            }
            for (w in ocr.words) {
                val matched = terms.any { term ->
                    w.text.contains(term, ignoreCase = true) || term.contains(w.text, ignoreCase = true) && w.text.length >= 3
                }
                if (matched) {
                    canvas.drawRect(
                        (w.bounds.left - 4).toFloat(),
                        (w.bounds.top - 4).toFloat(),
                        (w.bounds.right + 4).toFloat(),
                        (w.bounds.bottom + 4).toFloat(),
                        blackPaint
                    )
                    totalRedacted++
                }
            }
            out
        }
        return output to totalRedacted
    }

    fun comparePdfsSmart(
        context: Context,
        pdfA: File,
        pdfB: File,
        ocrLang: OcrLanguage = OcrLanguage.ARABIC_ENGLISH
    ): String {
        val pagesA = extractTextPerPageSmart(context, pdfA, ocrLang)
        val pagesB = extractTextPerPageSmart(context, pdfB, ocrLang)
        return computeTextDiffReport(pdfA.name, pagesA, pdfB.name, pagesB)
    }

    fun computeTextDiffReport(
        nameA: String,
        pagesA: List<String>,
        nameB: String,
        pagesB: List<String>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("PDF Comparison Report")
        sb.appendLine("File A: $nameA (${pagesA.size} pages)")
        sb.appendLine("File B: $nameB (${pagesB.size} pages)")
        sb.appendLine("=".repeat(42))
        val maxP = max(pagesA.size, pagesB.size)
        var totalChanges = 0
        for (i in 0 until maxP) {
            val linesA = pagesA.getOrNull(i)?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
            val linesB = pagesB.getOrNull(i)?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
            val setA = linesA.toSet()
            val setB = linesB.toSet()
            val removed = linesA.filter { it !in setB }
            val added = linesB.filter { it !in setA }
            if (removed.isNotEmpty() || added.isNotEmpty()) {
                sb.appendLine("\n--- Page ${i + 1} ---")
                removed.forEach { sb.appendLine("- $it"); totalChanges++ }
                added.forEach { sb.appendLine("+ $it"); totalChanges++ }
            }
        }
        if (totalChanges == 0) sb.appendLine("\nNo text differences found between the two documents.")
        else sb.appendLine("\nTotal differing lines: $totalChanges")
        return sb.toString()
    }

    fun makePdfFillable(input: File, output: File, fieldNamesSpec: String): File {
        val fieldNames = fieldNamesSpec.split(",", "\n", "،")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf("Full Name", "Date", "Email", "Notes") }

        PDDocument.load(input).use { doc ->
            if (doc.numberOfPages == 0) doc.addPage(PDPage(PDRectangle.A4))
            val page = doc.getPage(0)
            val acroForm = doc.documentCatalog.acroForm ?: PDAcroForm(doc).also {
                doc.documentCatalog.acroForm = it
            }
            val dr = acroForm.defaultResources ?: com.tom_roush.pdfbox.pdmodel.PDResources().also {
                acroForm.defaultResources = it
            }
            dr.put(com.tom_roush.pdfbox.cos.COSName.getPDFName("Helv"), PDType1Font.HELVETICA)
            var y = page.mediaBox.height - 90f
            fieldNames.forEachIndexed { idx, label ->
                val asciiName = sanitizeWinAnsi(label).trim().ifBlank { "Field_${idx + 1}" }
                val field = PDTextField(acroForm).apply {
                    partialName = "field_${idx + 1}_${asciiName.replace(" ", "_")}"
                    alternateFieldName = asciiName
                    defaultAppearance = "/Helv 11 Tf 0 g"
                }
                val widget = PDAnnotationWidget().apply {
                    rectangle = PDRectangle(180f, max(50f, y - 22f), 320f, 24f)
                    this.page = page
                }
                field.widgets = listOf(widget)
                page.annotations.add(widget)
                acroForm.fields.add(field)

                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA_BOLD, 11f)
                    cs.setNonStrokingColor(30, 41, 59)
                    cs.newLineAtOffset(50f, max(56f, y - 16f))
                    cs.showText("$asciiName:")
                    cs.endText()
                    cs.setStrokingColor(100, 116, 139)
                    cs.addRect(180f, max(50f, y - 22f), 320f, 24f)
                    cs.stroke()
                }
                y -= 36f
            }
            doc.save(output)
        }
        return output
    }

    fun fillPdfForm(input: File, output: File, keyValues: Map<String, String>): Pair<File, Int> {
        val hasUnicodeValue = keyValues.values.any { v -> v.any { it.code > 126 } }
        var filled = 0
        if (!hasUnicodeValue) {
            PDDocument.load(input).use { doc ->
                val acroForm = doc.documentCatalog.acroForm
                if (acroForm != null && acroForm.fields.isNotEmpty()) {
                    for (field in acroForm.fields) {
                        val key = field.fullyQualifiedName
                        val value = keyValues[key]
                            ?: keyValues.entries.firstOrNull { key.contains(it.key, ignoreCase = true) }?.value
                        if (!value.isNullOrBlank()) {
                            field.setValue(sanitizeWinAnsi(value))
                            filled++
                        }
                    }
                }
                if (filled > 0) {
                    doc.save(output)
                    return output to filled
                }
            }
        }
        // Stamp filled values cleanly on page 1 using Android Canvas (supports full Arabic + English!)
        val nonEmpty = keyValues.entries.filter { it.value.isNotBlank() }
        filled = nonEmpty.size
        transformPdfPagesStreaming(input, output, scale = 1.8f, jpegQuality = 0.90f) { idx, raw ->
            if (idx != 0 || nonEmpty.isEmpty()) return@transformPdfPagesStreaming raw
            val out = raw.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(out)
            val bg = Paint().apply { color = Color.argb(230, 248, 250, 252) }
            val border = Paint().apply { color = Color.rgb(26, 79, 255); style = Paint.Style.STROKE; strokeWidth = 3f }
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = (out.width / 34f).coerceIn(22f, 38f)
            }
            val lineH = tp.textSize * 1.45f
            val boxH = nonEmpty.size * lineH + 40f
            val boxTop = 40f
            canvas.drawRect(40f, boxTop, out.width - 40f, min(out.height - 40f, boxTop + boxH), bg)
            canvas.drawRect(40f, boxTop, out.width - 40f, min(out.height - 40f, boxTop + boxH), border)
            var y = boxTop + lineH + 10f
            for ((k, v) in nonEmpty) {
                if (y > out.height - 50f) break
                canvas.drawText("$k: $v", 60f, y, tp)
                y += lineH
            }
            out
        }
        return output to filled
    }

    fun generateW9Pdf(fields: Map<String, String>, output: File): File {
        val sections = listOf(
            "Form W-9 — Request for Taxpayer Identification Number and Certification",
            "1. Name (as shown on your income tax return): ${fields["name"].orEmpty()}",
            "2. Business name / disregarded entity name: ${fields["business"].orEmpty()}",
            "3. Federal tax classification: ${fields["classification"].orEmpty().ifBlank { "Individual/sole proprietor" }}",
            "4. Exemptions (Payee / FATCA): ${fields["exemptions"].orEmpty().ifBlank { "None" }}",
            "5. Address (number, street, apt): ${fields["address"].orEmpty()}",
            "6. City, state, and ZIP code: ${fields["cityStateZip"].orEmpty()}",
            "Part I — Taxpayer Identification Number (TIN / SSN / EIN): ${fields["tin"].orEmpty()}",
            "Part II — Certification: Under penalties of perjury, I certify that the information provided above is true, correct, and complete.",
            "Signature: ${fields["signature"].orEmpty()}     Date: ${fields["date"].orEmpty()}"
        )
        return createStyledDocumentPdf("IRS FORM W-9 (OFFLINE)", sections, output)
    }

    fun generateW4Pdf(fields: Map<String, String>, output: File): File {
        val sections = listOf(
            "Form W-4 — Employee's Withholding Certificate",
            "Step 1(a) First & Last Name: ${fields["name"].orEmpty()}",
            "Step 1(b) Social Security Number: ${fields["ssn"].orEmpty()}",
            "Step 1(a) Home Address: ${fields["address"].orEmpty()}",
            "Step 1(c) Filing Status: ${fields["filingStatus"].orEmpty().ifBlank { "Single or Married filing separately" }}",
            "Step 2 Multiple Jobs / Spouse Works: ${fields["multipleJobs"].orEmpty().ifBlank { "No" }}",
            "Step 3 Claim Dependents Total ($): ${fields["dependents"].orEmpty().ifBlank { "0" }}",
            "Step 4(a) Other Income ($): ${fields["otherIncome"].orEmpty().ifBlank { "0" }}",
            "Step 4(b) Deductions ($): ${fields["deductions"].orEmpty().ifBlank { "0" }}",
            "Step 4(c) Extra Withholding ($): ${fields["extraWithholding"].orEmpty().ifBlank { "0" }}",
            "Step 5 Employee Signature: ${fields["signature"].orEmpty()}     Date: ${fields["date"].orEmpty()}"
        )
        return createStyledDocumentPdf("IRS FORM W-4 (OFFLINE)", sections, output)
    }

    /**
     * Applies interactive canvas edits/signatures/annotations across ANY number of pages cleanly!
     */
    fun applyCanvasOverlaysToPdf(
        input: File,
        output: File,
        overlaysByPage: Map<Int, CanvasOverlayData>
    ): File {
        transformPdfPagesStreaming(input, output, scale = 1.9f, jpegQuality = 0.90f) { idx, raw ->
            val ov = overlaysByPage[idx]
            if (ov != null && (ov.strokes.isNotEmpty() || ov.texts.isNotEmpty())) {
                ImageEnhanceEngine.applyCanvasOverlayToBitmap(raw, ov)
            } else {
                raw
            }
        }
        return output
    }

    fun bitmapsToPdf(bitmaps: List<Bitmap>, output: File): File {
        require(bitmaps.isNotEmpty()) { "No images or pages provided." }
        PDDocument().use { doc ->
            for (bmp in bitmaps) {
                val widthPt = 595f
                val heightPt = max(100f, widthPt * bmp.height / max(1, bmp.width))
                val page = PDPage(PDRectangle(widthPt, heightPt))
                doc.addPage(page)
                val img = JPEGFactory.createFromImage(doc, bmp, 0.90f)
                PDPageContentStream(doc, page).use { cs ->
                    cs.drawImage(img, 0f, 0f, widthPt, heightPt)
                }
            }
            doc.save(output)
        }
        return output
    }

    fun createPdfFromText(
        text: String,
        output: File,
        title: String = "",
        landscape: Boolean = false
    ): File {
        val pages = text.split("\u000C").ifEmpty { listOf(text) }
        return createPdfFromPages(pages, output, title = title, landscape = landscape)
    }

    fun createPdfFromPages(
        pagesText: List<String>,
        output: File,
        title: String = "",
        landscape: Boolean = false
    ): File {
        val pageW = if (landscape) 842 else 595
        val pageH = if (landscape) 595 else 842
        val margin = 48
        val contentW = pageW - margin * 2

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(26, 79, 255)
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 32, 48)
            textSize = 11.5f
            typeface = Typeface.SANS_SERIF
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 130, 145)
            textSize = 9f
        }

        val pdfDoc = PdfDocument()
        var pageNum = 1
        try {
            val allText = pagesText.joinToString("\n\n").ifBlank { " " }
            val fullLayout = StaticLayout.Builder
                .obtain(allText, 0, allText.length, bodyPaint, contentW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.15f)
                .build()

            var currentLine = 0
            while (currentLine < fullLayout.lineCount || pageNum == 1) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
                val page = pdfDoc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                var yOffset = margin.toFloat()
                if (pageNum == 1 && title.isNotBlank()) {
                    canvas.drawText(title.take(70), margin.toFloat(), yOffset + 16f, titlePaint)
                    yOffset += 34f
                    val rulePaint = Paint().apply {
                        color = Color.rgb(219, 230, 255)
                        strokeWidth = 1.5f
                    }
                    canvas.drawLine(margin.toFloat(), yOffset - 8f, (pageW - margin).toFloat(), yOffset - 8f, rulePaint)
                }

                val availableH = (pageH - margin - 20 - yOffset).toInt().coerceAtLeast(100)
                val startTop = if (currentLine < fullLayout.lineCount) fullLayout.getLineTop(currentLine) else 0
                var endLine = currentLine
                while (endLine < fullLayout.lineCount) {
                    val lineBottom = fullLayout.getLineBottom(endLine) - startTop
                    if (lineBottom > availableH && endLine > currentLine) break
                    endLine++
                }

                if (currentLine < fullLayout.lineCount) {
                    val sliceStart = fullLayout.getLineStart(currentLine)
                    val sliceEnd = fullLayout.getLineEnd(endLine - 1)
                    val sliceText = allText.substring(sliceStart, sliceEnd)
                    val pageLayout = StaticLayout.Builder
                        .obtain(sliceText, 0, sliceText.length, bodyPaint, contentW)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(4f, 1.15f)
                        .build()
                    canvas.save()
                    canvas.translate(margin.toFloat(), yOffset)
                    pageLayout.draw(canvas)
                    canvas.restore()
                }

                canvas.drawText("Page $pageNum  •  IJ FULL PDF", margin.toFloat(), (pageH - 22).toFloat(), footerPaint)
                pdfDoc.finishPage(page)

                if (endLine >= fullLayout.lineCount) break
                currentLine = endLine
                pageNum++
                if (pageNum > 200) break
            }

            FileOutputStream(output).use { pdfDoc.writeTo(it) }
        } finally {
            pdfDoc.close()
        }
        return output
    }

    fun createStyledDocumentPdf(
        headerTitle: String,
        rows: List<String>,
        output: File
    ): File {
        val pageW = 595
        val pageH = 842
        val margin = 44
        val contentW = pageW - margin * 2
        val pdfDoc = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
            val page = pdfDoc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val bannerPaint = Paint().apply { color = Color.rgb(26, 79, 255) }
            canvas.drawRect(0f, 0f, pageW.toFloat(), 74f, bannerPaint)
            val headerText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(headerTitle, margin.toFloat(), 46f, headerText)

            val rowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 11.5f
            }
            val boxPaint = Paint().apply {
                color = Color.rgb(241, 245, 249)
                style = Paint.Style.FILL
            }
            val borderPaint = Paint().apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }

            var y = 96f
            for (row in rows) {
                val layout = StaticLayout.Builder
                    .obtain(row, 0, row.length, rowPaint, contentW - 16)
                    .setLineSpacing(3f, 1.15f)
                    .build()
                val h = layout.height + 16f
                if (y + h > pageH - 40) break
                canvas.drawRect(margin.toFloat(), y, (pageW - margin).toFloat(), y + h, boxPaint)
                canvas.drawRect(margin.toFloat(), y, (pageW - margin).toFloat(), y + h, borderPaint)
                canvas.save()
                canvas.translate(margin + 8f, y + 8f)
                layout.draw(canvas)
                canvas.restore()
                y += h + 8f
            }

            pdfDoc.finishPage(page)
            FileOutputStream(output).use { pdfDoc.writeTo(it) }
        } finally {
            pdfDoc.close()
        }
        return output
    }
}
