package com.lightpdf.offline

import com.lightpdf.offline.engine.ConversionEngine
import com.lightpdf.offline.engine.OcrEngine
import com.lightpdf.offline.engine.OcrLanguage
import com.lightpdf.offline.engine.OfflineAiEngine
import com.lightpdf.offline.engine.PdfCoreEngine
import com.lightpdf.offline.model.ToolCatalog
import com.lightpdf.offline.model.ToolCategory
import com.lightpdf.offline.model.ToolId
import com.lightpdf.offline.ui.i18n.AppLang
import com.lightpdf.offline.ui.i18n.ToolLocalization
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ToolCatalogAndEngineTest {

    @Test
    fun verifyAll107ToolsCatalogAndBilingualLocalizationIntegrity() {
        assertEquals("Expected all 107 ToolId entries", 107, ToolId.entries.size)
        assertEquals("Catalog must contain all 107 tools", 107, ToolCatalog.allTools.size)
        assertEquals("All ToolIds must be unique in catalog", 107, ToolCatalog.byId.size)
        assertEquals("All 107 tools must have Arabic localization", 107, ToolLocalization.allArabicToolIds().size)

        // Exact counts matching https://lightpdf.com/tools
        assertEquals(13, ToolCatalog.byCategory(ToolCategory.AI_TOOLS).size)
        assertEquals(6, ToolCatalog.byCategory(ToolCategory.IMAGE_TOOLS).size)
        assertEquals(18, ToolCatalog.byCategory(ToolCategory.AI_FILE_PROCESSING).size)
        assertEquals(35, ToolCatalog.byCategory(ToolCategory.CONVERT).size)
        assertEquals(16, ToolCatalog.byCategory(ToolCategory.EDIT_FILES).size)
        assertEquals(19, ToolCatalog.byCategory(ToolCategory.PDF_TOOLS).size)
        assertEquals(9, ToolCatalog.popularTools().size)

        for (id in ToolId.entries) {
            val spec = ToolCatalog.get(id)
            assertTrue("Tool $id must have English name", ToolLocalization.name(spec, AppLang.EN).isNotBlank())
            assertTrue("Tool $id must have Arabic name", ToolLocalization.name(spec, AppLang.AR).isNotBlank())
            assertTrue("Tool $id must have Arabic description", ToolLocalization.description(spec, AppLang.AR).isNotBlank())
            assertTrue("Tool $id must have mimeTypes", spec.mimeTypes.isNotEmpty())
        }

        // Verify bilingual search (Arabic & English)
        assertTrue(ToolCatalog.allTools.any { ToolLocalization.matchesSearch(it, "دمج") && it.id == ToolId.MERGE_PDF })
        assertTrue(ToolCatalog.allTools.any { ToolLocalization.matchesSearch(it, "التعرف الضوئي") && it.id == ToolId.OCR })
        assertTrue(ToolCatalog.allTools.any { ToolLocalization.matchesSearch(it, "توقيع") && it.id == ToolId.SIGN_PDF })
        assertTrue(ToolCatalog.allTools.any { ToolLocalization.matchesSearch(it, "W-9") && it.id == ToolId.FILL_OUT_W9 })
        assertTrue(ToolCatalog.allTools.any { ToolLocalization.matchesSearch(it, "CAD") && it.id == ToolId.CAD_TO_PDF })
    }

    @Test
    fun verifyBundledArabicEnglishOcrModelsAndUnicodeFontAssets() {
        val ara = File("src/main/assets/tessdata/ara.traineddata")
        val eng = File("src/main/assets/tessdata/eng.traineddata")
        val font = File("src/main/assets/fonts/DejaVuSans.ttf")
        assertTrue("Arabic OCR model ara.traineddata must exist", ara.exists() && ara.length() > 1_000_000L)
        assertTrue("English OCR model eng.traineddata must exist", eng.exists() && eng.length() > 2_000_000L)
        assertTrue("Arabic Unicode font DejaVuSans.ttf must exist", font.exists() && font.length() > 500_000L)

        assertEquals(OcrLanguage.ARABIC_ENGLISH, OcrLanguage.fromCode("ara+eng"))
        assertEquals(OcrLanguage.ARABIC, OcrLanguage.fromCode("ara"))
        assertEquals(OcrLanguage.ENGLISH, OcrLanguage.fromCode("eng"))
    }

    @Test
    fun testArabicOcrHelpersDigitsAndFinancialExtraction() {
        assertTrue(OcrEngine.containsArabic("مرحباً بكم في تطبيق IJ FULL PDF"))
        assertFalse(OcrEngine.containsArabic("Hello World 123"))
        assertEquals("2026-12-30 Total 1250.50", OcrEngine.normalizeArabicDigits("٢٠٢٦-١٢-٣٠ Total ١٢٥٠٫٥٠"))

        val arabicInvoice = """
            فاتورة رقم 8841
            التاريخ: ٢٠٢٦/٠٥/١٢
            خدمات تصميم ١٠٠٠٫٠٠ ريال
            الضريبة ٥٠٫٠٠ ريال
            الإجمالي ١٠٥٠٫٠٠ ريال
        """.trimIndent()
        val table = OcrEngine.extractStructuredDocumentTable(arabicInvoice, "INVOICE")
        assertTrue(table.any { it[0] == "Invoice Number" && it[1] == "8841" })
        assertTrue(table.any { it[2] == "TOTAL" })
        assertTrue(table.any { it[2] == "TAX" })
    }

    @Test
    fun testPdfPageSelectionAndDiffReport() {
        assertEquals(listOf(1, 2, 3, 4, 5), PdfCoreEngine.parsePageSelection("", 5))
        assertEquals(listOf(1, 3, 4, 5), PdfCoreEngine.parsePageSelection("1, 3-5", 6))
        assertEquals(listOf(2, 3, 4), PdfCoreEngine.parsePageSelection("4-2", 5))
        assertEquals(listOf(1, 5), PdfCoreEngine.parsePageSelection("1, 99, 5", 5))

        val diff = PdfCoreEngine.computeTextDiffReport(
            "v1.pdf", listOf("Line one\nOld clause"),
            "v2.pdf", listOf("Line one\nNew clause")
        )
        assertTrue(diff.contains("- Old clause"))
        assertTrue(diff.contains("+ New clause"))
    }

    @Test
    fun testRealPdfBoxCoreOperationsEndToEnd() {
        val dir = Files.createTempDirectory("lightpdf_test").toFile()
        try {
            val pdf1 = createBlankPdf(File(dir, "doc1.pdf"), 2)
            val pdf2 = createBlankPdf(File(dir, "doc2.pdf"), 3)

            val merged = PdfCoreEngine.mergePdfs(listOf(pdf1, pdf2), File(dir, "merged.pdf"))
            assertEquals(5, PdfCoreEngine.getPageCount(merged))

            val rotated = PdfCoreEngine.rotatePdf(merged, File(dir, "rotated.pdf"), 90, "1, 3")
            PDDocument.load(rotated).use { doc ->
                assertEquals(90, doc.getPage(0).rotation)
                assertEquals(0, doc.getPage(1).rotation)
                assertEquals(90, doc.getPage(2).rotation)
            }

            val removed = PdfCoreEngine.removePages(merged, File(dir, "removed.pdf"), "2, 4")
            assertEquals(3, PdfCoreEngine.getPageCount(removed))

            val cropped = PdfCoreEngine.cropPdf(pdf1, File(dir, "cropped.pdf"), 10f)
            PDDocument.load(cropped).use { doc ->
                assertTrue(doc.getPage(0).cropBox.width < PDRectangle.A4.width)
            }

            val cut = PdfCoreEngine.cutPdf(pdf1, File(dir, "cut.pdf"), verticalCut = true)
            assertEquals(4, PdfCoreEngine.getPageCount(cut))

            val metaOut = PdfCoreEngine.editMetadata(
                pdf1, File(dir, "meta.pdf"),
                title = "Quarterly Report",
                author = "Ibrahim Mohammed Jaber",
                subject = "Finance",
                keywords = "offline, pdf"
            )
            val meta = PdfCoreEngine.readMetadata(metaOut)
            assertEquals("Quarterly Report", meta["Title"])
            assertEquals("Ibrahim Mohammed Jaber", meta["Author"])

            val locked = PdfCoreEngine.protectPdf(pdf1, File(dir, "locked.pdf"), "secret123", "owner123")
            var failedWithoutPassword = false
            try {
                PDDocument.load(locked).use { }
            } catch (_: Exception) {
                failedWithoutPassword = true
            }
            assertTrue("Encrypted PDF must require password", failedWithoutPassword)

            val unlocked = PdfCoreEngine.unlockPdf(locked, File(dir, "unlocked.pdf"), "secret123")
            PDDocument.load(unlocked).use { doc ->
                assertFalse(doc.isEncrypted)
                assertEquals(2, doc.numberOfPages)
            }

            val noAnnot = PdfCoreEngine.removeAnnotations(pdf1, File(dir, "no_annot.pdf"))
            val repaired = PdfCoreEngine.repairPdf(noAnnot, File(dir, "repaired.pdf"))
            assertEquals(2, PdfCoreEngine.getPageCount(repaired))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun testOoxmlDocxXlsxPptxRtfMarkdownHtmlAndCadConversions() {
        val dir = Files.createTempDirectory("lightpdf_conv").toFile()
        try {
            // Arabic + English DOCX round-trip
            val docx = ConversionEngine.writeDocx(listOf("تقرير مالي", "Body paragraph offline."), File(dir, "a.docx"))
            val extractedDocx = ConversionEngine.extractTextFromDocx(docx)
            assertTrue(extractedDocx.contains("تقرير مالي"))
            assertTrue(extractedDocx.contains("Body paragraph offline."))

            val xlsx = ConversionEngine.writeXlsx(
                listOf(listOf("البند", "السعر"), listOf("تصميم", "19.99")),
                File(dir, "a.xlsx"),
                "Sales"
            )
            val extractedXlsx = ConversionEngine.extractTextFromXlsx(xlsx)
            assertTrue(extractedXlsx.contains("تصميم"))
            assertTrue(extractedXlsx.contains("19.99"))

            val pptx = ConversionEngine.writeTextPptx(
                listOf(ConversionEngine.TextSlide("Q4 Strategy", listOf("Grow offline tools", "Zero cloud cost"))),
                File(dir, "a.pptx")
            )
            val slides = ConversionEngine.extractSlidesFromPptx(pptx)
            assertEquals(1, slides.size)
            assertTrue(slides[0].contains("Q4 Strategy"))

            val rtf = ConversionEngine.buildRtfDocument("Hello RTF\nSecond line")
            val rtfPlain = ConversionEngine.stripRtfToPlainText(rtf)
            assertTrue(rtfPlain.contains("Hello RTF"))

            val htmlText = ConversionEngine.stripHtmlToStructuredText("<h1>Title</h1><p>Hello &amp; مرحباً!</p>")
            assertTrue(htmlText.contains("مرحباً!"))

            val md = ConversionEngine.formatPagesAsMarkdown("Spec", listOf("OVERVIEW\n• Point A"))
            assertTrue(md.contains("# Spec"))

            val sampleDxf = "0\nLINE\n10\n0.0\n20\n0.0\n11\n100.0\n21\n50.0\n0\nEOF"
            assertEquals(1, ConversionEngine.parseDxfEntities(sampleDxf).size)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun testMathToLatexAndOfflineAiArabicAndEnglish() {
        val latex = OcrEngine.convertMathTextToLatex("x^2 + a/b = sqrt(c) <= π")
        assertTrue(latex.contains("\\frac{a}{b}"))
        assertTrue(latex.contains("\\sqrt{c}"))

        val arDoc = listOf(
            "تطبيق IJ FULL PDF يعمل بدون إنترنت بالكامل ويدعم اللغة العربية والإنجليزية في التعرف الضوئي OCR. " +
                "يتضمن البرنامج 107 أداة مجانية للدمج والتقسيم والضغط والتوقيع والتحويل. " +
                "تمت برمجة التطبيق بواسطة إبراهيم محمد جابر."
        )
        val arAnswer = OfflineAiEngine.answerQuestion(arDoc, "هل يدعم التعرف الضوئي اللغة العربية؟")
        assertTrue(arAnswer.contains("التعرف الضوئي"))

        val arSummary = OfflineAiEngine.summarizeText(arDoc[0], maxSentences = 2)
        assertTrue(arSummary.contains("IJ FULL PDF"))

        val enToAr = OfflineAiEngine.translateOffline("Invoice Total Date", "AR")
        assertTrue(enToAr.contains("فاتورة"))
        assertTrue(enToAr.contains("الإجمالي"))
        assertTrue("Built-in Arabic dictionary should have 100+ terms", OfflineAiEngine.englishArabicDictionary.size >= 100)
    }

    @Test
    fun testMagicByteDetectionAndFormFieldDiscovery() {
        val dir = Files.createTempDirectory("lightpdf_magic").toFile()
        try {
            // PDF disguised as .bin
            val disguisedPdf = createBlankPdf(File(dir, "unknown.bin"), 1)
            assertTrue(com.lightpdf.offline.engine.FileStorageHelper.isPdfFile(disguisedPdf))
            assertEquals("pdf", com.lightpdf.offline.engine.FileStorageHelper.detectMagicExtension(disguisedPdf))

            // PNG magic bytes disguised as .bin
            val disguisedPng = File(dir, "photo.bin").apply {
                writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
            }
            assertFalse(com.lightpdf.offline.engine.FileStorageHelper.isPdfFile(disguisedPng))
            assertEquals("png", com.lightpdf.offline.engine.FileStorageHelper.detectMagicExtension(disguisedPng))

            // Verify readFormFields detects AcroForm fields cleanly
            val formPdf = File(dir, "form.pdf")
            PDDocument().use { doc ->
                doc.addPage(PDPage(PDRectangle.A4))
                val acroForm = com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm(doc)
                doc.documentCatalog.acroForm = acroForm
                val f1 = com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField(acroForm).apply { partialName = "Full_Name" }
                val f2 = com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField(acroForm).apply { partialName = "Email" }
                acroForm.fields.add(f1)
                acroForm.fields.add(f2)
                doc.save(formPdf)
            }
            val detected = PdfCoreEngine.readFormFields(formPdf)
            assertEquals(2, detected.size)
            assertTrue(detected.containsKey("Full_Name"))
            assertTrue(detected.containsKey("Email"))
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun createBlankPdf(file: File, pages: Int): File {
        PDDocument().use { doc ->
            repeat(pages) { doc.addPage(PDPage(PDRectangle.A4)) }
            doc.save(file)
        }
        return file
    }
}
