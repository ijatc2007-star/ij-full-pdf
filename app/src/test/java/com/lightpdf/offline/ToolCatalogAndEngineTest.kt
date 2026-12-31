package com.lightpdf.offline

import com.lightpdf.offline.engine.ConversionEngine
import com.lightpdf.offline.engine.OcrEngine
import com.lightpdf.offline.engine.OfflineAiEngine
import com.lightpdf.offline.engine.PdfCoreEngine
import com.lightpdf.offline.model.ToolCatalog
import com.lightpdf.offline.model.ToolCategory
import com.lightpdf.offline.model.ToolId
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
    fun verifyAll107ToolsCatalogIntegrity() {
        assertEquals("Expected all 107 ToolId entries", 107, ToolId.entries.size)
        assertEquals("Catalog must contain all 107 tools", 107, ToolCatalog.allTools.size)
        assertEquals("All ToolIds must be unique in catalog", 107, ToolCatalog.byId.size)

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
            assertTrue("Tool $id must have name", spec.name.isNotBlank())
            assertTrue("Tool $id must have description", spec.description.isNotBlank())
            assertTrue("Tool $id must have subCategory", spec.subCategory.isNotBlank())
            assertTrue("Tool $id must have mimeTypes", spec.mimeTypes.isNotEmpty())
        }

        // Verify search
        assertTrue(ToolCatalog.search("OCR").any { it.id == ToolId.OCR })
        assertTrue(ToolCatalog.search("W-9").any { it.id == ToolId.FILL_OUT_W9 })
        assertTrue(ToolCatalog.search("CAD").any { it.id == ToolId.CAD_TO_PDF })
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

            // 1. Merge PDF
            val merged = PdfCoreEngine.mergePdfs(listOf(pdf1, pdf2), File(dir, "merged.pdf"))
            assertEquals(5, PdfCoreEngine.getPageCount(merged))

            // 2. Rotate PDF
            val rotated = PdfCoreEngine.rotatePdf(merged, File(dir, "rotated.pdf"), 90, "1, 3")
            PDDocument.load(rotated).use { doc ->
                assertEquals(90, doc.getPage(0).rotation)
                assertEquals(0, doc.getPage(1).rotation)
                assertEquals(90, doc.getPage(2).rotation)
            }

            // 3. Remove PDF Pages
            val removed = PdfCoreEngine.removePages(merged, File(dir, "removed.pdf"), "2, 4")
            assertEquals(3, PdfCoreEngine.getPageCount(removed))

            // 4. Crop PDF
            val cropped = PdfCoreEngine.cropPdf(pdf1, File(dir, "cropped.pdf"), 10f)
            PDDocument.load(cropped).use { doc ->
                assertTrue(doc.getPage(0).cropBox.width < PDRectangle.A4.width)
            }

            // 5. Cut PDF (doubles page count)
            val cut = PdfCoreEngine.cutPdf(pdf1, File(dir, "cut.pdf"), verticalCut = true)
            assertEquals(4, PdfCoreEngine.getPageCount(cut))

            // 6. Metadata Edit & Read
            val metaOut = PdfCoreEngine.editMetadata(
                pdf1, File(dir, "meta.pdf"),
                title = "Quarterly Report",
                author = "LightPDF User",
                subject = "Finance",
                keywords = "offline, pdf"
            )
            val meta = PdfCoreEngine.readMetadata(metaOut)
            assertEquals("Quarterly Report", meta["Title"])
            assertEquals("LightPDF User", meta["Author"])
            assertEquals("Finance", meta["Subject"])

            // 7. Protect & Unlock PDF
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

            // 8. Remove Annotations & Repair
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
            // DOCX round-trip
            val docx = ConversionEngine.writeDocx(listOf("Heading One", "Body paragraph offline."), File(dir, "a.docx"))
            val extractedDocx = ConversionEngine.extractTextFromDocx(docx)
            assertTrue(extractedDocx.contains("Heading One"))
            assertTrue(extractedDocx.contains("Body paragraph offline."))

            // XLSX round-trip
            val xlsx = ConversionEngine.writeXlsx(
                listOf(listOf("Item", "Price"), listOf("Widget", "19.99")),
                File(dir, "a.xlsx"),
                "Sales"
            )
            val extractedXlsx = ConversionEngine.extractTextFromXlsx(xlsx)
            assertTrue(extractedXlsx.contains("Widget"))
            assertTrue(extractedXlsx.contains("19.99"))

            // PPTX round-trip
            val pptx = ConversionEngine.writeTextPptx(
                listOf(ConversionEngine.TextSlide("Q4 Strategy", listOf("Grow offline tools", "Zero cloud cost"))),
                File(dir, "a.pptx")
            )
            val slides = ConversionEngine.extractSlidesFromPptx(pptx)
            assertEquals(1, slides.size)
            assertTrue(slides[0].contains("Q4 Strategy"))

            // RTF round-trip
            val rtf = ConversionEngine.buildRtfDocument("Hello RTF\nSecond line")
            val rtfPlain = ConversionEngine.stripRtfToPlainText(rtf)
            assertTrue(rtfPlain.contains("Hello RTF"))
            assertTrue(rtfPlain.contains("Second line"))

            // HTML -> text
            val htmlText = ConversionEngine.stripHtmlToStructuredText("<h1>Title</h1><p>Hello &amp; welcome!</p>")
            assertTrue(htmlText.contains("Title"))
            assertTrue(htmlText.contains("Hello & welcome!"))

            // Markdown formatting
            val md = ConversionEngine.formatPagesAsMarkdown("Spec", listOf("OVERVIEW\n• Point A"))
            assertTrue(md.contains("# Spec"))
            assertTrue(md.contains("- Point A"))

            // DXF CAD parsing
            val sampleDxf = """
                0
                LINE
                10
                0.0
                20
                0.0
                11
                100.0
                21
                50.0
                0
                CIRCLE
                10
                25.0
                20
                25.0
                40
                10.0
                0
                TEXT
                10
                5.0
                20
                5.0
                1
                FLOOR PLAN
                0
                EOF
            """.trimIndent()
            val entities = ConversionEngine.parseDxfEntities(sampleDxf)
            assertEquals(3, entities.size)
            assertEquals("LINE", entities[0].type)
            assertEquals("CIRCLE", entities[1].type)
            assertEquals("FLOOR PLAN", entities[2].text)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun testMathToLatexAndStructuredFinancialExtractors() {
        val latex = OcrEngine.convertMathTextToLatex("x^2 + a/b = sqrt(c) <= π")
        assertTrue(latex.contains("\\frac{a}{b}"))
        assertTrue(latex.contains("\\sqrt{c}"))
        assertTrue(latex.contains("\\le"))
        assertTrue(latex.contains("\\pi"))

        val bankText = """
            2026-01-05 Coffee Shop Purchase -$6.50
            2026-01-06 Payroll Direct Deposit $2,450.00
        """.trimIndent()
        val bankTable = OcrEngine.extractStructuredDocumentTable(bankText, "BANK")
        assertEquals(3, bankTable.size) // header + 2 rows
        assertEquals("2026-01-05", bankTable[1][0])

        val invoiceText = """
            INV-9021
            Date: 2026-02-14
            billing@acme.com
            Cloud Architecture 1200.00
            Tax 60.00
            Total 1260.00
        """.trimIndent()
        val invTable = OcrEngine.extractStructuredDocumentTable(invoiceText, "INVOICE")
        assertTrue(invTable.any { it[0] == "Invoice Number" && it[1] == "9021" })
        assertTrue(invTable.any { it[2] == "TOTAL" })
    }

    @Test
    fun testOfflineAiSummarizerChatAnalysisMindMapAndTranslator() {
        val doc = listOf(
            """
            Project Overview:
            LightPDF Offline processes every PDF file privately on Android without internet.
            Users can merge, split, compress, sign, and convert documents at zero cost.
            Contact support@example.com before 2026-12-31 for the $0.00 community edition.
            Security Features:
            All encryption uses 128-bit AES protection directly on the device.
            """.trimIndent()
        )

        val summary = OfflineAiEngine.summarizeText(doc[0], maxSentences = 2)
        assertTrue(summary.contains("Offline Summary"))

        val answer = OfflineAiEngine.answerQuestion(doc, "How does encryption work?")
        assertTrue(answer.contains("128-bit AES"))

        val analysis = OfflineAiEngine.analyzeDocument(doc)
        assertTrue(analysis.contains("support@example.com"))
        assertTrue(analysis.contains("2026-12-31"))

        val mindMap = OfflineAiEngine.generateMindMap("LightPDF Guide", doc[0])
        assertEquals("LightPDF Guide", mindMap.title)
        assertTrue(mindMap.children.isNotEmpty())

        val ar = OfflineAiEngine.translateOffline("Invoice Total Date", "AR")
        assertTrue(ar.contains("فاتورة"))
        assertTrue(ar.contains("الإجمالي"))
        assertTrue(ar.contains("التاريخ"))

        val custom = OfflineAiEngine.translateOffline("airway report", "AR", "airway=مسار جوي")
        assertTrue(custom.contains("مسار جوي"))
        assertTrue(custom.contains("تقرير"))
    }

    private fun createBlankPdf(file: File, pages: Int): File {
        PDDocument().use { doc ->
            repeat(pages) { doc.addPage(PDPage(PDRectangle.A4)) }
            doc.save(file)
        }
        return file
    }
}
