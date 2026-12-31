package com.lightpdf.offline.engine

import android.content.Context
import android.graphics.Bitmap
import com.lightpdf.offline.model.CanvasOverlayData
import com.lightpdf.offline.model.ToolExecutionResult
import com.lightpdf.offline.model.ToolId
import com.lightpdf.offline.model.ToolParams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Locale

object ToolDispatcher {

    suspend fun execute(
        context: Context,
        toolId: ToolId,
        inputFiles: List<File>,
        params: ToolParams = ToolParams(),
        canvasOverlaysByPage: Map<Int, CanvasOverlayData> = emptyMap()
    ): ToolExecutionResult = withContext(Dispatchers.IO) {
        try {
            dispatchInternal(context, toolId, inputFiles, params, canvasOverlaysByPage)
        } catch (e: Exception) {
            ToolExecutionResult(
                success = false,
                message = e.message ?: "Operation failed: ${e.javaClass.simpleName}"
            )
        }
    }

    private suspend fun dispatchInternal(
        context: Context,
        toolId: ToolId,
        inputs: List<File>,
        params: ToolParams,
        overlaysByPage: Map<Int, CanvasOverlayData>
    ): ToolExecutionResult {
        fun firstFile(): File = inputs.firstOrNull()
            ?: throw IllegalArgumentException("Please select an input file first / الرجاء اختيار ملف أولاً.")

        val ocrLang = OcrLanguage.fromCode(params.textParam4)

        return when (toolId) {
            // =================================================================
            // 1. AI TOOLS (13)
            // =================================================================
            ToolId.AI_AGENT -> runAiAgentPipeline(context, inputs, params.textParam1)

            ToolId.AI_PDF_GENERATOR -> {
                val title = params.textParam1.ifBlank { "Offline Generated Document" }
                val template = params.textParam2.ifBlank { "Report" }
                val body = params.textParam3.ifBlank {
                    "Executive Summary\n\nThis $template was generated 100% offline using IJ FULL PDF.\n\nKey Highlights\n• Private on-device creation\n• Clean multi-page formatting\n• Ready to share or print"
                }
                val out = FileStorageHelper.createOutputFile(context, "ai_pdf_${title.take(18)}", "pdf")
                PdfCoreEngine.createPdfFromText("Document Type: $template\n\n$body", out, title = title)
                ToolExecutionResult(true, "Generated $template PDF offline.", listOf(out))
            }

            ToolId.AI_PRESENTATION_MAKER -> {
                val topic = params.textParam1.ifBlank { "Offline Presentation" }
                val pptx = FileStorageHelper.createOutputFile(context, "deck_${topic.take(16)}", "pptx")
                val pdf = FileStorageHelper.createOutputFile(context, "deck_${topic.take(16)}", "pdf")
                OfflineAiEngine.generatePresentation(topic, params.textParam2, pptx, pdf)
                ToolExecutionResult(true, "Generated PPTX & PDF slide deck offline.", listOf(pptx, pdf))
            }

            ToolId.AI_INVOICE_GENERATOR -> {
                val out = FileStorageHelper.createOutputFile(context, "invoice_${params.mapParams["invoiceNo"].orEmpty().ifBlank { "001" }}", "pdf")
                OfflineAiEngine.generateInvoicePdf(
                    company = params.mapParams["company"].orEmpty(),
                    client = params.mapParams["client"].orEmpty(),
                    invoiceNo = params.mapParams["invoiceNo"].orEmpty(),
                    date = params.mapParams["date"].orEmpty(),
                    currency = params.mapParams["currency"].orEmpty(),
                    taxPercent = params.mapParams["tax"]?.toDoubleOrNull() ?: 0.0,
                    itemsSpec = params.mapParams["items"].orEmpty(),
                    output = out
                )
                ToolExecutionResult(true, "Created itemized PDF invoice offline.", listOf(out))
            }

            ToolId.CHAT_PDF -> {
                val pages = if (inputs.isNotEmpty()) {
                    PdfCoreEngine.extractTextPerPageSmart(context, firstFile(), ocrLang)
                } else {
                    listOf(params.textParam2)
                }
                val answer = OfflineAiEngine.answerQuestion(pages, params.textParam1.ifBlank { "Summarize this document" })
                ToolExecutionResult(true, "Answered offline from document.", textOutput = answer)
            }

            ToolId.AI_CREATE_MINDMAPS -> {
                val (title, text) = if (inputs.isNotEmpty()) {
                    val f = firstFile()
                    val t = if (FileStorageHelper.isPdfFile(f)) {
                        PdfCoreEngine.extractTextPerPageSmart(context, f, ocrLang).joinToString("\n\n")
                    } else f.readText(StandardCharsets.UTF_8)
                    f.nameWithoutExtension to t
                } else {
                    params.textParam1.ifBlank { "Mind Map" } to params.textParam2
                }
                val root = OfflineAiEngine.generateMindMap(title, text)
                val mdOut = FileStorageHelper.createOutputFile(context, "mindmap", "md")
                mdOut.writeText(renderMindMapMarkdown(root), StandardCharsets.UTF_8)
                ToolExecutionResult(
                    success = true,
                    message = "Generated offline Mind Map (${root.children.size} branches).",
                    outputFiles = listOf(mdOut),
                    mindMapRoot = root
                )
            }

            ToolId.AI_SUMMARIZER -> {
                val f = firstFile()
                val text = PdfCoreEngine.extractTextPerPageSmart(context, f, ocrLang).joinToString("\n\n")
                val count = params.intParam.takeIf { it > 0 } ?: 5
                val summary = OfflineAiEngine.summarizeText(text, maxSentences = count)
                val out = FileStorageHelper.createOutputFile(context, "summary_${f.nameWithoutExtension}", "txt")
                out.writeText(summary, StandardCharsets.UTF_8)
                ToolExecutionResult(true, "Summarized offline ($count key sentences).", listOf(out), textOutput = summary)
            }

            ToolId.AI_ANALYSIS -> {
                val f = firstFile()
                val pages = PdfCoreEngine.extractTextPerPageSmart(context, f, ocrLang)
                val report = OfflineAiEngine.analyzeDocument(pages)
                val out = FileStorageHelper.createOutputFile(context, "analysis_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.createPdfFromText(report, out, title = "Analysis: ${f.nameWithoutExtension}")
                ToolExecutionResult(true, "Completed offline document analysis.", listOf(out), textOutput = report)
            }

            ToolId.CHAT_YOUTUBE -> {
                val transcript = if (inputs.isNotEmpty()) firstFile().readText(StandardCharsets.UTF_8) else params.textParam2
                val cleaned = transcript
                    .replace(Regex("\\d{2}:\\d{2}:\\d{2}[.,]\\d{3}\\s*-->\\s*\\d{2}:\\d{2}:\\d{2}[.,]\\d{3}"), "")
                    .replace(Regex("^\\d+$", RegexOption.MULTILINE), "")
                val answer = OfflineAiEngine.answerQuestion(
                    listOf(cleaned),
                    params.textParam1.ifBlank { "Summarize the video transcript" }
                )
                ToolExecutionResult(true, "Answered offline from transcript.", textOutput = answer)
            }

            ToolId.PDF_FORM_FILLER -> {
                val f = firstFile()
                val kv = parseKeyValueLines(params.textParam1)
                val out = FileStorageHelper.createOutputFile(context, "filled_${f.nameWithoutExtension}", "pdf")
                val (_, count) = PdfCoreEngine.fillPdfForm(f, out, kv)
                ToolExecutionResult(true, "Filled $count form field(s) offline.", listOf(out))
            }

            ToolId.PDF_TRANSLATION -> {
                val f = firstFile()
                val lang = params.textParam1.ifBlank { "AR" }
                val raw = PdfCoreEngine.extractTextPerPageSmart(context, f, ocrLang).joinToString("\n\n")
                val (translated, usedNeural) = OfflineArabicTranslator.translateTextOffline(
                    context, raw, targetLangCode = lang, customGlossarySpec = params.textParam2
                )
                val out = FileStorageHelper.createOutputFile(context, "translated_${lang}_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.createPdfFromText(translated, out, title = "Offline Translation ($lang)")
                val modeTag = if (usedNeural) "Neural Offline Pack ✓" else "Built-in Dictionary (download Arabic pack for full sentences)"
                ToolExecutionResult(true, "Translated offline ($lang • $modeTag).", listOf(out), textOutput = translated)
            }

            ToolId.IMAGE_TRANSLATION -> {
                val f = firstFile()
                val lang = params.textParam1.ifBlank { "AR" }
                val ocrText = OcrEngine.ocrFile(context, f, ocrLang)
                val (translated, usedNeural) = OfflineArabicTranslator.translateTextOffline(
                    context, ocrText, targetLangCode = lang, customGlossarySpec = params.textParam2
                )
                val out = FileStorageHelper.createOutputFile(context, "img_translated_$lang", "txt")
                out.writeText(translated, StandardCharsets.UTF_8)
                val modeTag = if (usedNeural) "Neural Offline Pack ✓" else "Built-in Dictionary"
                ToolExecutionResult(true, "OCR + offline translation ($lang • $modeTag) complete.", listOf(out), textOutput = translated)
            }

            ToolId.TRANSLATE_SCANNED_PDF -> {
                val f = firstFile()
                val lang = params.textParam1.ifBlank { "AR" }
                val ocrText = OcrEngine.ocrFile(context, f, ocrLang)
                val (translated, usedNeural) = OfflineArabicTranslator.translateTextOffline(
                    context, ocrText, targetLangCode = lang, customGlossarySpec = params.textParam2
                )
                val out = FileStorageHelper.createOutputFile(context, "scanned_translated_$lang", "pdf")
                PdfCoreEngine.createPdfFromText(translated, out, title = "Scanned PDF Translation ($lang)")
                val modeTag = if (usedNeural) "Neural Offline Pack ✓" else "Built-in Dictionary"
                ToolExecutionResult(true, "OCR + offline translation ($lang • $modeTag) complete.", listOf(out), textOutput = translated)
            }

            // =================================================================
            // 2. IMAGE TOOLS (6)
            // =================================================================
            ToolId.AI_IMAGE_WATERMARK_REMOVER,
            ToolId.AI_LOGO_REMOVER,
            ToolId.AI_STICKER_REMOVER,
            ToolId.IMAGE_TEXT_REMOVER -> {
                val f = firstFile()
                val src = ImageEnhanceEngine.decodeBitmapSafe(f, maxDim = 2000)
                val firstOverlay = overlaysByPage[0] ?: CanvasOverlayData()
                val resultBmp = try {
                    ImageEnhanceEngine.inpaintOverlayStrokes(src, firstOverlay)
                } finally {
                    src.recycle()
                }
                val out = FileStorageHelper.createOutputFile(context, "cleaned_${toolId.name.lowercase()}", "png")
                try {
                    ImageEnhanceEngine.saveBitmap(resultBmp, out, "png")
                } finally {
                    resultBmp.recycle()
                }
                ToolExecutionResult(true, "Removed marked region with offline diffusion inpainting.", listOf(out))
            }

            ToolId.IMAGE_TEXT_EDITOR -> {
                val f = firstFile()
                val src = ImageEnhanceEngine.decodeBitmapSafe(f, maxDim = 2000)
                val firstOverlay = overlaysByPage[0] ?: CanvasOverlayData()
                val edited = try {
                    ImageEnhanceEngine.applyCanvasOverlayToBitmap(src, firstOverlay)
                } finally {
                    src.recycle()
                }
                val out = FileStorageHelper.createOutputFile(context, "edited_image", "png")
                try {
                    ImageEnhanceEngine.saveBitmap(edited, out, "png")
                } finally {
                    edited.recycle()
                }
                ToolExecutionResult(true, "Saved edited image offline.", listOf(out))
            }

            ToolId.IMAGE_HANDWRITING_REMOVER -> {
                val f = firstFile()
                val src = ImageEnhanceEngine.decodeBitmapSafe(f, maxDim = 2200)
                val cleaned = try {
                    ImageEnhanceEngine.removeHandwriting(src)
                } finally {
                    src.recycle()
                }
                val out = FileStorageHelper.createOutputFile(context, "no_handwriting", "png")
                try {
                    ImageEnhanceEngine.saveBitmap(cleaned, out, "png")
                } finally {
                    cleaned.recycle()
                }
                ToolExecutionResult(true, "Removed colored handwriting from image offline.", listOf(out))
            }

            // =================================================================
            // 3. AI FILE PROCESSING (18) — FULL ARABIC + ENGLISH OFFLINE OCR
            // =================================================================
            ToolId.OCR,
            ToolId.IMAGE_TO_TEXT,
            ToolId.SCREENSHOT_TO_TEXT -> {
                val f = firstFile()
                val text = OcrEngine.ocrFile(context, f, language = ocrLang, enhanceHandwriting = false)
                val out = FileStorageHelper.createOutputFile(context, "ocr_${f.nameWithoutExtension}", "txt")
                out.writeText(text, StandardCharsets.UTF_8)
                ToolExecutionResult(
                    true,
                    "Extracted ${text.length} chars via offline Tesseract 5 OCR (${ocrLang.tessCode}).",
                    listOf(out),
                    textOutput = text
                )
            }

            ToolId.HANDWRITING_TO_TEXT,
            ToolId.CURSIVE_TO_TEXT -> {
                val f = firstFile()
                val text = OcrEngine.ocrFile(context, f, language = ocrLang, enhanceHandwriting = true)
                val out = FileStorageHelper.createOutputFile(context, "handwriting_ocr", "txt")
                out.writeText(text, StandardCharsets.UTF_8)
                ToolExecutionResult(true, "Enhanced & transcribed handwriting offline (${ocrLang.tessCode}).", listOf(out), textOutput = text)
            }

            ToolId.JPG_TO_WORD -> {
                val f = firstFile()
                val text = OcrEngine.ocrFile(context, f, language = ocrLang)
                val out = FileStorageHelper.createOutputFile(context, "ocr_word_${f.nameWithoutExtension}", "docx")
                ConversionEngine.writeDocx(text.lines().filter { it.isNotBlank() }.ifEmpty { listOf("(No text detected)") }, out)
                ToolExecutionResult(true, "Converted image to Word (.docx) via offline OCR (${ocrLang.tessCode}).", listOf(out), textOutput = text)
            }

            ToolId.IMAGE_TO_EXCEL -> {
                val f = firstFile()
                val rows = OcrEngine.imageToTableRows(context, f, language = ocrLang)
                val out = FileStorageHelper.createOutputFile(context, "img_table_${f.nameWithoutExtension}", "xlsx")
                ConversionEngine.writeXlsx(rows, out, sheetName = "Image_Table")
                ToolExecutionResult(true, "Extracted ${rows.size} table rows to Excel (.xlsx) (${ocrLang.tessCode}).", listOf(out), tableRows = rows)
            }

            ToolId.MATH_TO_LATEX -> {
                val f = firstFile()
                val raw = OcrEngine.ocrFile(context, f, language = OcrLanguage.ENGLISH, enhanceHandwriting = true)
                val latex = OcrEngine.convertMathTextToLatex(raw)
                val out = FileStorageHelper.createOutputFile(context, "math_latex", "tex")
                out.writeText(latex, StandardCharsets.UTF_8)
                ToolExecutionResult(true, "Converted math expression to LaTeX offline.", listOf(out), textOutput = latex)
            }

            ToolId.DOCUMENT_DATA_EXTRACTOR,
            ToolId.BANK_STATEMENT_TO_EXCEL,
            ToolId.INVOICE_TO_EXCEL,
            ToolId.RECEIPT_OCR,
            ToolId.PURCHASE_ORDER_OCR -> {
                val f = firstFile()
                val rawText = if (FileStorageHelper.isPdfFile(f)) {
                    PdfCoreEngine.extractTextPerPageSmart(context, f, ocrLang).joinToString("\n")
                } else {
                    OcrEngine.ocrFile(context, f, language = ocrLang)
                }
                val mode = when (toolId) {
                    ToolId.BANK_STATEMENT_TO_EXCEL -> "BANK"
                    ToolId.INVOICE_TO_EXCEL -> "INVOICE"
                    ToolId.RECEIPT_OCR -> "RECEIPT"
                    ToolId.PURCHASE_ORDER_OCR -> "PO"
                    else -> "GENERAL"
                }
                val table = OcrEngine.extractStructuredDocumentTable(rawText, mode)
                val out = FileStorageHelper.createOutputFile(context, "${mode.lowercase()}_data", "xlsx")
                ConversionEngine.writeXlsx(table, out, sheetName = mode)
                ToolExecutionResult(
                    success = true,
                    message = "Extracted ${maxOf(0, table.size - 1)} structured record(s) to Excel.",
                    outputFiles = listOf(out),
                    tableRows = table
                )
            }

            ToolId.ENHANCE_SCANNED_PDF -> streamPdfTransform(context, firstFile(), "enhanced") { ImageEnhanceEngine.enhanceScan(it) }
            ToolId.CLEAN_UP_PDF -> streamPdfTransform(context, firstFile(), "cleaned") { ImageEnhanceEngine.cleanUpScan(it) }
            ToolId.PDF_SHADOW_REMOVER -> streamPdfTransform(context, firstFile(), "no_shadow") { ImageEnhanceEngine.removeShadow(it) }
            ToolId.CROP_SCANNED_PDF -> streamPdfTransform(context, firstFile(), "autocropped") { ImageEnhanceEngine.autoCropBitmap(it) }

            ToolId.HANDWRITTEN_NOTES_ENHANCER -> {
                val f = firstFile()
                if (FileStorageHelper.isPdfFile(f)) {
                    streamPdfTransform(context, f, "enhanced_notes") { ImageEnhanceEngine.enhanceHandwrittenNotes(it) }
                } else {
                    val src = ImageEnhanceEngine.decodeBitmapSafe(f)
                    val enh = try { ImageEnhanceEngine.enhanceHandwrittenNotes(src) } finally { src.recycle() }
                    val out = FileStorageHelper.createOutputFile(context, "enhanced_notes", "png")
                    try { ImageEnhanceEngine.saveBitmap(enh, out, "png") } finally { enh.recycle() }
                    ToolExecutionResult(true, "Enhanced handwritten note clarity offline.", listOf(out))
                }
            }

            // =================================================================
            // 4. CONVERT (35) — WITH SMART OCR FALLBACK FOR SCANNED PDFs
            // =================================================================
            ToolId.PDF_TO_WORD -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "docx")
                ConversionEngine.pdfToWordDocx(context, f, out, ocrLang)
                ToolExecutionResult(true, "Converted PDF to Word (.docx) offline.", listOf(out))
            }

            ToolId.PDF_TO_PPT -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "pptx")
                ConversionEngine.pdfToPptx(f, out)
                ToolExecutionResult(true, "Converted PDF to PowerPoint (.pptx) offline.", listOf(out))
            }

            ToolId.PDF_TO_EXCEL -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "xlsx")
                ConversionEngine.pdfToExcelXlsx(context, f, out, ocrLang)
                ToolExecutionResult(true, "Converted PDF to Excel (.xlsx) offline.", listOf(out))
            }

            ToolId.PDF_TO_TXT -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "txt")
                ConversionEngine.pdfToTxt(context, f, out, ocrLang)
                ToolExecutionResult(true, "Extracted plain text (.txt) offline.", listOf(out), textOutput = out.readText())
            }

            ToolId.PDF_TO_RTF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "rtf")
                ConversionEngine.pdfToRtf(context, f, out, ocrLang)
                ToolExecutionResult(true, "Converted PDF to Rich Text (.rtf) offline.", listOf(out))
            }

            ToolId.PDF_TO_PNG -> {
                val files = ConversionEngine.pdfToImages(context, firstFile(), "png")
                ToolExecutionResult(true, "Rendered PDF to ${files.size} PNG output(s).", files)
            }

            ToolId.PDF_TO_JPG -> {
                val files = ConversionEngine.pdfToImages(context, firstFile(), "jpg")
                ToolExecutionResult(true, "Rendered PDF to ${files.size} JPG output(s).", files)
            }

            ToolId.PDF_TO_LONG_IMAGE -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "${f.nameWithoutExtension}_long", "png")
                ConversionEngine.pdfToLongImage(f, out)
                ToolExecutionResult(true, "Stitched all PDF pages into one long PNG image.", listOf(out))
            }

            ToolId.PDF_TO_PDFA -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "${f.nameWithoutExtension}_pdfa", "pdf")
                PdfCoreEngine.convertToPdfA(f, out)
                ToolExecutionResult(true, "Converted to archival PDF/A structure offline.", listOf(out))
            }

            ToolId.PDF_TO_MARKDOWN -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "md")
                ConversionEngine.pdfToMarkdown(context, f, out, ocrLang)
                ToolExecutionResult(true, "Converted PDF to Markdown (.md) offline.", listOf(out), textOutput = out.readText())
            }

            ToolId.PDF_TO_SCANNED_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "${f.nameWithoutExtension}_scanned", "pdf")
                ConversionEngine.pdfToScannedPdf(f, out)
                ToolExecutionResult(true, "Generated realistic scanned-style PDF offline.", listOf(out))
            }

            ToolId.WORD_TO_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "pdf")
                ConversionEngine.docxToPdf(f, out)
                ToolExecutionResult(true, "Converted Word document to PDF offline.", listOf(out))
            }

            ToolId.PPT_TO_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "pdf")
                ConversionEngine.pptxToPdf(f, out)
                ToolExecutionResult(true, "Converted PowerPoint slides to PDF offline.", listOf(out))
            }

            ToolId.EXCEL_TO_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "pdf")
                ConversionEngine.xlsxToPdf(f, out)
                ToolExecutionResult(true, "Converted spreadsheet to PDF offline.", listOf(out))
            }

            ToolId.TXT_TO_PDF -> {
                val out = FileStorageHelper.createOutputFile(context, inputs.firstOrNull()?.nameWithoutExtension ?: "text_doc", "pdf")
                if (inputs.isNotEmpty()) ConversionEngine.txtToPdf(firstFile(), out)
                else PdfCoreEngine.createPdfFromText(params.textParam1.ifBlank { throw IllegalArgumentException("Select a .txt file or paste text.") }, out)
                ToolExecutionResult(true, "Converted TXT to PDF offline.", listOf(out))
            }

            ToolId.RTF_TO_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "pdf")
                ConversionEngine.rtfToPdf(f, out)
                ToolExecutionResult(true, "Converted RTF document to PDF offline.", listOf(out))
            }

            ToolId.MARKDOWN_TO_PDF -> {
                val out = FileStorageHelper.createOutputFile(context, inputs.firstOrNull()?.nameWithoutExtension ?: "markdown_doc", "pdf")
                if (inputs.isNotEmpty()) ConversionEngine.markdownToPdf(firstFile(), out)
                else PdfCoreEngine.createPdfFromText(ConversionEngine.markdownToFormattedPlainText(params.textParam1.ifBlank { throw IllegalArgumentException("Select a .md file or paste Markdown.") }), out)
                ToolExecutionResult(true, "Converted Markdown to PDF offline.", listOf(out))
            }

            ToolId.ODP_TO_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "pdf")
                ConversionEngine.openDocumentToPdf(f, out, landscape = true)
                ToolExecutionResult(true, "Converted ODP presentation to PDF offline.", listOf(out))
            }

            ToolId.ODS_TO_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "pdf")
                ConversionEngine.openDocumentToPdf(f, out, landscape = true)
                ToolExecutionResult(true, "Converted ODS spreadsheet to PDF offline.", listOf(out))
            }

            ToolId.ODT_TO_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "pdf")
                ConversionEngine.openDocumentToPdf(f, out, landscape = false)
                ToolExecutionResult(true, "Converted ODT document to PDF offline.", listOf(out))
            }

            ToolId.HTML_TO_PDF -> {
                val out = FileStorageHelper.createOutputFile(context, inputs.firstOrNull()?.nameWithoutExtension ?: "html_doc", "pdf")
                if (inputs.isNotEmpty()) ConversionEngine.htmlToPdf(firstFile(), out)
                else PdfCoreEngine.createPdfFromText(ConversionEngine.stripHtmlToStructuredText(params.textParam1.ifBlank { throw IllegalArgumentException("Select an HTML file or paste HTML.") }), out)
                ToolExecutionResult(true, "Converted HTML to PDF offline.", listOf(out))
            }

            ToolId.EPUB_TO_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "pdf")
                ConversionEngine.epubToPdf(f, out)
                ToolExecutionResult(true, "Converted EPUB e-book to PDF offline.", listOf(out))
            }

            ToolId.OFD_TO_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "pdf")
                ConversionEngine.ofdToPdf(f, out)
                ToolExecutionResult(true, "Converted OFD document to PDF offline.", listOf(out))
            }

            ToolId.CAJ_TO_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "pdf")
                ConversionEngine.cajToPdf(f, out)
                ToolExecutionResult(true, "Converted CAJ document to PDF offline.", listOf(out))
            }

            ToolId.JPG_TO_PDF,
            ToolId.PNG_TO_PDF,
            ToolId.TIFF_TO_PDF,
            ToolId.HEIC_TO_PDF,
            ToolId.WEBP_TO_PDF -> {
                require(inputs.isNotEmpty()) { "Select one or more images." }
                val out = FileStorageHelper.createOutputFile(context, "images_to_pdf", "pdf")
                ConversionEngine.imagesToPdf(inputs, out)
                ToolExecutionResult(true, "Combined ${inputs.size} image(s) into PDF offline.", listOf(out))
            }

            ToolId.SVG_TO_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "pdf")
                ConversionEngine.svgToPdf(f, out)
                ToolExecutionResult(true, "Rendered SVG graphic to PDF offline.", listOf(out))
            }

            ToolId.CAD_TO_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "pdf")
                ConversionEngine.cadToPdf(f, out)
                ToolExecutionResult(true, "Rendered CAD/DXF drawing to PDF offline.", listOf(out))
            }

            ToolId.HEIC_TO_JPG -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "jpg")
                ConversionEngine.convertImageFormat(f, out, "jpg")
                ToolExecutionResult(true, "Converted image to JPG offline.", listOf(out))
            }

            ToolId.HEIC_TO_PNG,
            ToolId.WEBP_TO_PNG -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "png")
                ConversionEngine.convertImageFormat(f, out, "png")
                ToolExecutionResult(true, "Converted image to PNG offline.", listOf(out))
            }

            ToolId.PNG_TO_WEBP -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, f.nameWithoutExtension, "webp")
                ConversionEngine.convertImageFormat(f, out, "webp")
                ToolExecutionResult(true, "Converted image to WebP offline.", listOf(out))
            }

            // =================================================================
            // 5. EDIT FILES (16)
            // =================================================================
            ToolId.EDIT_PDF,
            ToolId.SCANNED_PDF_EDITOR,
            ToolId.PDF_ERASER,
            ToolId.ANNOTATE_PDF,
            ToolId.SIGN_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "${toolId.name.lowercase()}_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.applyCanvasOverlaysToPdf(f, out, overlaysByPage)
                val editedPages = overlaysByPage.values.count { it.strokes.isNotEmpty() || it.texts.isNotEmpty() }
                ToolExecutionResult(true, "Saved edited PDF ($editedPages modified page(s)) offline.", listOf(out))
            }

            ToolId.WORD_EDITOR -> {
                val title = params.textParam1.ifBlank { "document" }
                val body = params.textParam2.ifBlank { "Created offline with IJ FULL PDF Word Editor." }
                val docx = FileStorageHelper.createOutputFile(context, title, "docx")
                val pdf = FileStorageHelper.createOutputFile(context, title, "pdf")
                ConversionEngine.writeDocx(body.lines(), docx)
                PdfCoreEngine.createPdfFromText(body, pdf, title = title)
                ToolExecutionResult(true, "Saved editable Word (.docx) & PDF copy offline.", listOf(docx, pdf))
            }

            ToolId.MARKDOWN_EDITOR -> {
                val title = params.textParam1.ifBlank { "notes" }
                val md = params.textParam2.ifBlank { "# Notes\n\nWritten offline." }
                val mdFile = FileStorageHelper.createOutputFile(context, title, "md")
                val pdfFile = FileStorageHelper.createOutputFile(context, title, "pdf")
                mdFile.writeText(md, StandardCharsets.UTF_8)
                PdfCoreEngine.createPdfFromText(ConversionEngine.markdownToFormattedPlainText(md), pdfFile, title = title)
                ToolExecutionResult(true, "Saved Markdown (.md) & rendered PDF offline.", listOf(mdFile, pdfFile))
            }

            ToolId.REPLACE_PDF_TEXT -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "replaced_${f.nameWithoutExtension}", "pdf")
                val (_, count) = PdfCoreEngine.replacePdfTextSmart(context, f, out, params.textParam1, params.textParam2, ocrLang)
                ToolExecutionResult(true, "Replaced $count occurrence(s) offline.", listOf(out))
            }

            ToolId.EDIT_SCANNED_PDF_TEXT -> {
                val f = firstFile()
                val edited = params.textParam1.ifBlank { OcrEngine.ocrFile(context, f, language = ocrLang) }
                val out = FileStorageHelper.createOutputFile(context, "edited_scan_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.createPdfFromText(edited, out, title = f.nameWithoutExtension)
                ToolExecutionResult(true, "Rebuilt PDF from edited OCR text offline.", listOf(out), textOutput = edited)
            }

            ToolId.PDF_HANDWRITING_REMOVER -> streamPdfTransform(context, firstFile(), "no_handwriting") {
                ImageEnhanceEngine.removeHandwriting(it)
            }

            ToolId.REMOVE_PDF_ANNOTATIONS -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "no_annotations_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.removeAnnotations(f, out)
                ToolExecutionResult(true, "Removed all annotations & markups from PDF.", listOf(out))
            }

            ToolId.MAKE_PDF_FILLABLE -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "fillable_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.makePdfFillable(f, out, params.textParam1)
                ToolExecutionResult(true, "Added interactive AcroForm fields to PDF.", listOf(out))
            }

            ToolId.FILL_OUT_W9 -> {
                val out = FileStorageHelper.createOutputFile(context, "Form_W9", "pdf")
                PdfCoreEngine.generateW9Pdf(params.mapParams, out)
                ToolExecutionResult(true, "Generated completed Form W-9 PDF offline.", listOf(out))
            }

            ToolId.FILL_OUT_W4 -> {
                val out = FileStorageHelper.createOutputFile(context, "Form_W4", "pdf")
                PdfCoreEngine.generateW4Pdf(params.mapParams, out)
                ToolExecutionResult(true, "Generated completed Form W-4 PDF offline.", listOf(out))
            }

            ToolId.WATERMARK_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "watermarked_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.watermarkPdf(
                    input = f,
                    output = out,
                    watermarkText = params.textParam1.ifBlank { "CONFIDENTIAL" },
                    opacity = params.floatParam.coerceIn(0.1f, 0.85f)
                )
                ToolExecutionResult(true, "Added diagonal text watermark offline.", listOf(out))
            }

            ToolId.PDF_WATERMARK_REMOVER -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "nowatermark_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.removeWatermark(f, out)
                ToolExecutionResult(true, "Cleaned light & translucent watermark layers from PDF.", listOf(out))
            }

            ToolId.METADATA_EDITOR -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "meta_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.editMetadata(
                    input = f,
                    output = out,
                    title = params.textParam1,
                    author = params.textParam2,
                    subject = params.textParam3,
                    keywords = params.textParam4
                )
                val updated = PdfCoreEngine.readMetadata(out).entries.joinToString("\n") { "${it.key}: ${it.value}" }
                ToolExecutionResult(true, "Updated PDF metadata offline.", listOf(out), textOutput = updated)
            }

            // =================================================================
            // 6. PDF TOOLS (19)
            // =================================================================
            ToolId.SPLIT_PDF -> {
                val files = PdfCoreEngine.splitPdf(context, firstFile(), params.textParam1)
                ToolExecutionResult(true, "Split PDF into ${files.size} output file(s).", files)
            }

            ToolId.MERGE_PDF -> {
                val out = FileStorageHelper.createOutputFile(context, "merged", "pdf")
                PdfCoreEngine.mergePdfs(inputs, out)
                ToolExecutionResult(true, "Merged ${inputs.size} PDF files into one document.", listOf(out))
            }

            ToolId.CROP_PDF -> {
                val f = firstFile()
                val margin = params.floatParam.let { if (it in 1f..35f) it else 10f }
                val out = FileStorageHelper.createOutputFile(context, "cropped_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.cropPdf(f, out, margin)
                ToolExecutionResult(true, "Cropped ${margin.toInt()}% margins on all pages.", listOf(out))
            }

            ToolId.CUT_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "cut_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.cutPdf(f, out, verticalCut = !params.boolParam)
                ToolExecutionResult(true, "Cut each page into two halves.", listOf(out))
            }

            ToolId.ROTATE_PDF -> {
                val f = firstFile()
                val deg = params.intParam.takeIf { it in listOf(90, 180, 270) } ?: 90
                val out = FileStorageHelper.createOutputFile(context, "rotated_${deg}_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.rotatePdf(f, out, deg, params.textParam1)
                ToolExecutionResult(true, "Rotated PDF by ${deg}° offline.", listOf(out))
            }

            ToolId.REMOVE_PDF_PAGES -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "trimmed_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.removePages(f, out, params.textParam1)
                ToolExecutionResult(true, "Removed selected page(s) from PDF.", listOf(out))
            }

            ToolId.DESKEW_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "deskewed_${f.nameWithoutExtension}", "pdf")
                val angles = mutableListOf<Float>()
                val count = PdfCoreEngine.transformPdfPagesStreaming(f, out, scale = 1.7f) { _, raw ->
                    val (fixed, deg) = ImageEnhanceEngine.deskewBitmap(raw)
                    angles.add(deg)
                    fixed
                }
                val summary = angles.mapIndexed { i, d -> "P.${i + 1}: ${d}°" }.joinToString(", ")
                ToolExecutionResult(true, "Deskewed $count page(s). ($summary)", listOf(out))
            }

            ToolId.COMPRESS_PDF -> {
                val f = firstFile()
                val q = params.intParam.takeIf { it in 20..90 } ?: 55
                val out = FileStorageHelper.createOutputFile(context, "compressed_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.compressPdf(f, out, qualityPercent = q)
                val before = FileStorageHelper.formatFileSize(f.length())
                val after = FileStorageHelper.formatFileSize(out.length())
                ToolExecutionResult(true, "Compressed PDF: $before -> $after (quality $q%).", listOf(out))
            }

            ToolId.RESIZE_PDF -> {
                val f = firstFile()
                val preset = params.textParam1.ifBlank { "A4" }
                val out = FileStorageHelper.createOutputFile(context, "resized_${preset}_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.resizePdf(f, out, preset)
                ToolExecutionResult(true, "Resized all PDF pages to $preset.", listOf(out))
            }

            ToolId.PDF_SCANNER -> {
                require(inputs.isNotEmpty()) { "Capture or select at least one photo to scan." }
                val enhanced = mutableListOf<Bitmap>()
                try {
                    for (imgFile in inputs) {
                        val raw = ImageEnhanceEngine.decodeBitmapSafe(imgFile, maxDim = 2000)
                        val step1 = ImageEnhanceEngine.removeShadow(raw)
                        raw.recycle()
                        val step2 = ImageEnhanceEngine.autoCropBitmap(step1)
                        step1.recycle()
                        val step3 = ImageEnhanceEngine.enhanceScan(step2)
                        step2.recycle()
                        enhanced.add(step3)
                    }
                    val out = FileStorageHelper.createOutputFile(context, "scanned_doc", "pdf")
                    PdfCoreEngine.bitmapsToPdf(enhanced, out)
                    ToolExecutionResult(true, "Scanned & enhanced ${enhanced.size} page(s) into PDF.", listOf(out))
                } finally {
                    enhanced.forEach { if (!it.isRecycled) it.recycle() }
                }
            }

            ToolId.REPAIR_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "repaired_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.repairPdf(f, out)
                ToolExecutionResult(true, "Rebuilt & repaired PDF cross-reference table.", listOf(out))
            }

            ToolId.FLATTEN_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "flattened_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.flattenPdf(f, out)
                ToolExecutionResult(true, "Flattened all interactive fields & annotations.", listOf(out))
            }

            ToolId.MAKE_PDF_SEARCHABLE -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "searchable_${f.nameWithoutExtension}", "pdf")
                val (_, words) = OcrEngine.makePdfSearchable(context, f, out, language = ocrLang)
                ToolExecutionResult(
                    true,
                    "Embedded invisible searchable Arabic/English OCR text layer ($words words, ${ocrLang.tessCode}).",
                    listOf(out)
                )
            }

            ToolId.TEXT_TO_OUTLINES -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "outlined_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.textToOutlines(f, out)
                ToolExecutionResult(true, "Converted text to non-editable visual outlines.", listOf(out))
            }

            ToolId.PROTECT_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "protected_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.protectPdf(f, out, params.textParam1, params.textParam2)
                ToolExecutionResult(true, "Encrypted PDF with 128-bit password protection.", listOf(out))
            }

            ToolId.UNLOCK_PDF -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "unlocked_${f.nameWithoutExtension}", "pdf")
                PdfCoreEngine.unlockPdf(f, out, params.textParam1)
                ToolExecutionResult(true, "Unlocked & saved decrypted PDF offline.", listOf(out))
            }

            ToolId.PDF_COMPARISON -> {
                require(inputs.size >= 2) { "Select 2 PDF files to compare." }
                val report = PdfCoreEngine.comparePdfsSmart(context, inputs[0], inputs[1], ocrLang)
                val out = FileStorageHelper.createOutputFile(context, "pdf_diff_report", "txt")
                out.writeText(report, StandardCharsets.UTF_8)
                ToolExecutionResult(true, "Completed page-by-page PDF comparison.", listOf(out), textOutput = report)
            }

            ToolId.PDF_REDACTION -> {
                val f = firstFile()
                val out = FileStorageHelper.createOutputFile(context, "redacted_${f.nameWithoutExtension}", "pdf")
                val (_, count) = PdfCoreEngine.redactPdfVisually(context, f, out, params.textParam1, ocrLang)
                ToolExecutionResult(true, "Permanently blacked out $count sensitive match(es) on original pages.", listOf(out))
            }
        }
    }

    private fun streamPdfTransform(
        context: Context,
        pdf: File,
        prefix: String,
        transform: (Bitmap) -> Bitmap
    ): ToolExecutionResult {
        val out = FileStorageHelper.createOutputFile(context, "${prefix}_${pdf.nameWithoutExtension}", "pdf")
        val count = PdfCoreEngine.transformPdfPagesStreaming(pdf, out, scale = 1.7f) { _, raw -> transform(raw) }
        return ToolExecutionResult(true, "Processed $count page(s) offline.", listOf(out))
    }

    private suspend fun runAiAgentPipeline(
        context: Context,
        inputs: List<File>,
        instruction: String
    ): ToolExecutionResult {
        val cmd = instruction.lowercase(Locale.US)
        require(cmd.isNotBlank()) { "Write a task in English or Arabic (e.g. 'compress and watermark CONFIDENTIAL' or 'دمج وضغط' or 'ترجمة عربي')." }

        val logs = mutableListOf<String>()
        var currentFiles = inputs

        if ((cmd.contains("merge") || cmd.contains("دمج")) && currentFiles.size >= 2) {
            val res = dispatchInternal(context, ToolId.MERGE_PDF, currentFiles, ToolParams(), emptyMap())
            logs.add("✓ Merge / دمج")
            currentFiles = res.outputFiles
        }
        if ((cmd.contains("shadow") || cmd.contains("ظل")) && currentFiles.isNotEmpty()) {
            val res = dispatchInternal(context, ToolId.PDF_SHADOW_REMOVER, currentFiles, ToolParams(), emptyMap())
            logs.add("✓ Remove Shadow")
            currentFiles = res.outputFiles
        }
        if ((cmd.contains("enhance") || cmd.contains("clean") || cmd.contains("تحسين") || cmd.contains("تنظيف")) && currentFiles.isNotEmpty()) {
            val res = dispatchInternal(context, ToolId.ENHANCE_SCANNED_PDF, currentFiles, ToolParams(), emptyMap())
            logs.add("✓ Enhance")
            currentFiles = res.outputFiles
        }
        if ((cmd.contains("rotate") || cmd.contains("تدوير")) && currentFiles.isNotEmpty()) {
            val deg = when {
                cmd.contains("180") -> 180
                cmd.contains("270") -> 270
                else -> 90
            }
            val res = dispatchInternal(context, ToolId.ROTATE_PDF, currentFiles, ToolParams(intParam = deg), emptyMap())
            logs.add("✓ Rotate ${deg}°")
            currentFiles = res.outputFiles
        }
        if ((cmd.contains("compress") || cmd.contains("ضغط")) && currentFiles.isNotEmpty()) {
            val res = dispatchInternal(context, ToolId.COMPRESS_PDF, currentFiles, ToolParams(intParam = 50), emptyMap())
            logs.add("✓ Compress")
            currentFiles = res.outputFiles
        }
        if ((cmd.contains("watermark") || cmd.contains("علامة مائية")) && !cmd.contains("remove") && !cmd.contains("إزالة") && currentFiles.isNotEmpty()) {
            val wm = Regex("watermark\\s+([A-Za-z0-9 _-]{2,24})", RegexOption.IGNORE_CASE).find(instruction)?.groupValues?.get(1)?.trim()
                ?: "CONFIDENTIAL"
            val res = dispatchInternal(context, ToolId.WATERMARK_PDF, currentFiles, ToolParams(textParam1 = wm, floatParam = 0.25f), emptyMap())
            logs.add("✓ Watermark '$wm'")
            currentFiles = res.outputFiles
        }
        if ((cmd.contains("remove watermark") || cmd.contains("إزالة العلامة")) && currentFiles.isNotEmpty()) {
            val res = dispatchInternal(context, ToolId.PDF_WATERMARK_REMOVER, currentFiles, ToolParams(), emptyMap())
            logs.add("✓ Remove Watermark")
            currentFiles = res.outputFiles
        }
        if ((cmd.contains("searchable") || cmd.contains("قابل للبحث")) && currentFiles.isNotEmpty()) {
            val res = dispatchInternal(context, ToolId.MAKE_PDF_SEARCHABLE, currentFiles, ToolParams(textParam4 = "ara+eng"), emptyMap())
            logs.add("✓ Make Searchable (AR+EN)")
            currentFiles = res.outputFiles
        }
        if ((cmd.contains("translate") || cmd.contains("ترجمة")) && currentFiles.isNotEmpty()) {
            val res = dispatchInternal(context, ToolId.PDF_TRANSLATION, currentFiles, ToolParams(textParam1 = "AR", textParam4 = "ara+eng"), emptyMap())
            logs.add("✓ Translate Offline")
            return res.copy(message = logs.joinToString(" -> "))
        }
        if ((cmd.contains("word") || cmd.contains("docx") || cmd.contains("وورد")) && currentFiles.isNotEmpty()) {
            val res = dispatchInternal(context, ToolId.PDF_TO_WORD, currentFiles, ToolParams(), emptyMap())
            logs.add("✓ Word (.docx)")
            return res.copy(message = logs.joinToString(" -> "))
        }
        if ((cmd.contains("excel") || cmd.contains("xlsx") || cmd.contains("اكسل") || cmd.contains("إكسل")) && currentFiles.isNotEmpty()) {
            val res = dispatchInternal(context, ToolId.PDF_TO_EXCEL, currentFiles, ToolParams(), emptyMap())
            logs.add("✓ Excel (.xlsx)")
            return res.copy(message = logs.joinToString(" -> "))
        }
        if ((cmd.contains("summar") || cmd.contains("تلخيص") || cmd.contains("ملخص")) && currentFiles.isNotEmpty()) {
            val res = dispatchInternal(context, ToolId.AI_SUMMARIZER, currentFiles, ToolParams(intParam = 5), emptyMap())
            logs.add("✓ Summary")
            return res.copy(message = logs.joinToString(" -> "))
        }
        if ((cmd.contains("ocr") || cmd.contains("استخراج النص") || cmd.contains("عربي")) && currentFiles.isNotEmpty()) {
            val res = dispatchInternal(context, ToolId.OCR, currentFiles, ToolParams(textParam4 = "ara+eng"), emptyMap())
            logs.add("✓ Arabic+English OCR")
            return res.copy(message = logs.joinToString(" -> "))
        }

        if (logs.isEmpty()) {
            return ToolExecutionResult(
                success = false,
                message = "Try: 'merge and compress', 'translate', 'ocr', 'summarize', 'convert to word', أو بالعربية: 'دمج وضغط'، 'ترجمة'، 'استخراج النص'، 'تلخيص'."
            )
        }
        return ToolExecutionResult(
            success = true,
            message = "Agent pipeline finished: ${logs.joinToString(" -> ")}",
            outputFiles = currentFiles
        )
    }

    private fun parseKeyValueLines(raw: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        for (line in raw.lines()) {
            val idx = line.indexOfAny(charArrayOf('=', ':'))
            if (idx > 0) {
                val k = line.substring(0, idx).trim()
                val v = line.substring(idx + 1).trim()
                if (k.isNotEmpty()) map[k] = v
            }
        }
        return map
    }

    private fun renderMindMapMarkdown(root: com.lightpdf.offline.model.MindMapNode): String {
        val sb = StringBuilder()
        sb.appendLine("# ${root.title}")
        for (branch in root.children) {
            sb.appendLine("## ${branch.title}")
            for (leaf in branch.children) {
                sb.appendLine("- ${leaf.title}")
            }
        }
        return sb.toString()
    }
}
