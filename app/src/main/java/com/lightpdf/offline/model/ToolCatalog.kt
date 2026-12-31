package com.lightpdf.offline.model

object ToolCatalog {

    val allTools: List<ToolSpec> = listOf(
        // ============================================================
        // 1. AI TOOLS (13 tools)
        // ============================================================
        ToolSpec(
            id = ToolId.AI_AGENT,
            name = "IJ FULL PDF AI Agent",
            description = "Run multi-step offline PDF workflows via natural language commands",
            category = ToolCategory.AI_TOOLS,
            subCategory = "Analyze & Create",
            uiMode = ToolUiMode.AI_AGENT,
            mimeTypes = listOf("application/pdf", "image/*"),
            badge = ToolBadge.HOT
        ),
        ToolSpec(
            id = ToolId.AI_PDF_GENERATOR,
            name = "AI PDF Generator",
            description = "Generate formatted multi-page PDFs from titles, outlines & templates",
            category = ToolCategory.AI_TOOLS,
            subCategory = "Analyze & Create",
            uiMode = ToolUiMode.GENERATOR_PDF,
            badge = ToolBadge.HOT,
            isPopular = true
        ),
        ToolSpec(
            id = ToolId.AI_PRESENTATION_MAKER,
            name = "AI Presentation Maker",
            description = "Create clean PPTX & PDF slide decks offline from topics or notes",
            category = ToolCategory.AI_TOOLS,
            subCategory = "Analyze & Create",
            uiMode = ToolUiMode.GENERATOR_PPT
        ),
        ToolSpec(
            id = ToolId.AI_INVOICE_GENERATOR,
            name = "AI Invoice Generator",
            description = "Build professional itemized PDF invoices with tax & totals offline",
            category = ToolCategory.AI_TOOLS,
            subCategory = "Analyze & Create",
            uiMode = ToolUiMode.GENERATOR_INVOICE
        ),
        ToolSpec(
            id = ToolId.CHAT_PDF,
            name = "ChatPDF",
            description = "Ask questions about any PDF offline with page-cited answers",
            category = ToolCategory.AI_TOOLS,
            subCategory = "Analyze & Create",
            uiMode = ToolUiMode.CHAT_DOCUMENT
        ),
        ToolSpec(
            id = ToolId.AI_CREATE_MINDMAPS,
            name = "AI Create Mindmaps",
            description = "Auto-generate interactive visual mind maps from PDF or text structure",
            category = ToolCategory.AI_TOOLS,
            subCategory = "Analyze & Create",
            uiMode = ToolUiMode.MINDMAP
        ),
        ToolSpec(
            id = ToolId.AI_SUMMARIZER,
            name = "AI Summarizer",
            description = "On-device extractive summarizer with key points & adjustable depth",
            category = ToolCategory.AI_TOOLS,
            subCategory = "Analyze & Create",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.AI_ANALYSIS,
            name = "AI Analysis",
            description = "Deep offline document stats, keywords, entities & readability report",
            category = ToolCategory.AI_TOOLS,
            subCategory = "Analyze & Create",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.CHAT_YOUTUBE,
            name = "ChatYouTube",
            description = "Chat with & summarize pasted transcripts or SRT/VTT subtitles offline",
            category = ToolCategory.AI_TOOLS,
            subCategory = "Analyze & Create",
            uiMode = ToolUiMode.CHAT_DOCUMENT,
            mimeTypes = listOf("text/*", "application/octet-stream")
        ),
        ToolSpec(
            id = ToolId.PDF_FORM_FILLER,
            name = "PDF Form Filler",
            description = "Detect and fill interactive AcroForm fields or overlay answers on PDF",
            category = ToolCategory.AI_TOOLS,
            subCategory = "Analyze & Create",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.PDF_TRANSLATION,
            name = "PDF Translation",
            description = "Offline dictionary & custom-glossary PDF translator (EN/AR/ES/FR/DE)",
            category = ToolCategory.AI_TOOLS,
            subCategory = "Translation",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.IMAGE_TRANSLATION,
            name = "Image Translation",
            description = "Offline OCR + built-in dictionary translation for text inside images",
            category = ToolCategory.AI_TOOLS,
            subCategory = "Translation",
            uiMode = ToolUiMode.SINGLE_IMAGE,
            mimeTypes = listOf("image/*"),
            badge = ToolBadge.NEW
        ),
        ToolSpec(
            id = ToolId.TRANSLATE_SCANNED_PDF,
            name = "Translate Scanned PDF",
            description = "Offline OCR + dictionary translation for scanned PDF documents",
            category = ToolCategory.AI_TOOLS,
            subCategory = "Translation",
            uiMode = ToolUiMode.SINGLE_PDF
        ),

        // ============================================================
        // 2. IMAGE TOOLS (6 tools)
        // ============================================================
        ToolSpec(
            id = ToolId.AI_IMAGE_WATERMARK_REMOVER,
            name = "AI Image Watermark Remover",
            description = "Brush over or auto-detect watermarks and cleanly inpaint offline",
            category = ToolCategory.IMAGE_TOOLS,
            subCategory = "Image Cleanup",
            uiMode = ToolUiMode.INTERACTIVE_CANVAS,
            mimeTypes = listOf("image/*"),
            badge = ToolBadge.HOT,
            isPopular = true
        ),
        ToolSpec(
            id = ToolId.AI_LOGO_REMOVER,
            name = "AI Logo Remover",
            description = "Mark and erase logos from images with local diffusion inpainting",
            category = ToolCategory.IMAGE_TOOLS,
            subCategory = "Image Cleanup",
            uiMode = ToolUiMode.INTERACTIVE_CANVAS,
            mimeTypes = listOf("image/*")
        ),
        ToolSpec(
            id = ToolId.AI_STICKER_REMOVER,
            name = "AI sticker remover",
            description = "Select stickers or emojis and reconstruct background pixels offline",
            category = ToolCategory.IMAGE_TOOLS,
            subCategory = "Image Cleanup",
            uiMode = ToolUiMode.INTERACTIVE_CANVAS,
            mimeTypes = listOf("image/*")
        ),
        ToolSpec(
            id = ToolId.IMAGE_TEXT_REMOVER,
            name = "Image Text Remover",
            description = "Remove unwanted text overlays from photos via brush or auto-mask",
            category = ToolCategory.IMAGE_TOOLS,
            subCategory = "Image Cleanup",
            uiMode = ToolUiMode.INTERACTIVE_CANVAS,
            mimeTypes = listOf("image/*")
        ),
        ToolSpec(
            id = ToolId.IMAGE_TEXT_EDITOR,
            name = "Image Text Editor",
            description = "Cover & replace text inside any image with matched background color",
            category = ToolCategory.IMAGE_TOOLS,
            subCategory = "Image Cleanup",
            uiMode = ToolUiMode.INTERACTIVE_CANVAS,
            mimeTypes = listOf("image/*"),
            badge = ToolBadge.NEW,
            isPopular = true
        ),
        ToolSpec(
            id = ToolId.IMAGE_HANDWRITING_REMOVER,
            name = "Image Handwriting Remover",
            description = "Strip colored pen/pencil handwriting from photos while keeping print",
            category = ToolCategory.IMAGE_TOOLS,
            subCategory = "Image Cleanup",
            uiMode = ToolUiMode.SINGLE_IMAGE,
            mimeTypes = listOf("image/*")
        ),

        // ============================================================
        // 3. AI FILE PROCESSING (18 tools)
        // ============================================================
        ToolSpec(
            id = ToolId.OCR,
            name = "OCR",
            description = "Bundled offline ML Kit text recognition for scanned PDFs & images",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "OCR Tools",
            uiMode = ToolUiMode.PDF_OR_IMAGE,
            mimeTypes = listOf("application/pdf", "image/*"),
            badge = ToolBadge.HOT,
            isPopular = true
        ),
        ToolSpec(
            id = ToolId.IMAGE_TO_TEXT,
            name = "Image to Text",
            description = "Extract editable text from photos & images 100% offline",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "OCR Tools",
            uiMode = ToolUiMode.SINGLE_IMAGE,
            mimeTypes = listOf("image/*")
        ),
        ToolSpec(
            id = ToolId.JPG_TO_WORD,
            name = "JPG to Word",
            description = "Run offline OCR on JPG/images and export a formatted .docx document",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "OCR Tools",
            uiMode = ToolUiMode.SINGLE_IMAGE,
            mimeTypes = listOf("image/*")
        ),
        ToolSpec(
            id = ToolId.IMAGE_TO_EXCEL,
            name = "Image to Excel",
            description = "Recognize tabular image data offline and export a structured .xlsx",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "OCR Tools",
            uiMode = ToolUiMode.SINGLE_IMAGE,
            mimeTypes = listOf("image/*")
        ),
        ToolSpec(
            id = ToolId.SCREENSHOT_TO_TEXT,
            name = "Screenshot to Text",
            description = "Sharpen & OCR mobile/desktop screenshots into clean copyable text",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "OCR Tools",
            uiMode = ToolUiMode.SINGLE_IMAGE,
            mimeTypes = listOf("image/*"),
            badge = ToolBadge.NEW
        ),
        ToolSpec(
            id = ToolId.HANDWRITING_TO_TEXT,
            name = "Handwriting to Text",
            description = "Pre-enhance handwritten notes and transcribe to text offline",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "OCR Tools",
            uiMode = ToolUiMode.PDF_OR_IMAGE,
            mimeTypes = listOf("image/*", "application/pdf"),
            badge = ToolBadge.NEW
        ),
        ToolSpec(
            id = ToolId.CURSIVE_TO_TEXT,
            name = "Cursive To Text",
            description = "Contrast-boost cursive handwriting images and run offline OCR",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "OCR Tools",
            uiMode = ToolUiMode.SINGLE_IMAGE,
            mimeTypes = listOf("image/*"),
            badge = ToolBadge.NEW
        ),
        ToolSpec(
            id = ToolId.MATH_TO_LATEX,
            name = "Math to LaTeX",
            description = "Extract equations via offline OCR and convert to clean LaTeX markup",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "OCR Tools",
            uiMode = ToolUiMode.SINGLE_IMAGE,
            mimeTypes = listOf("image/*"),
            badge = ToolBadge.NEW
        ),
        ToolSpec(
            id = ToolId.DOCUMENT_DATA_EXTRACTOR,
            name = "Document Data Extractor",
            description = "Extract structured dates, emails, amounts, IDs & tables to Excel/JSON",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "Data Extraction",
            uiMode = ToolUiMode.PDF_OR_IMAGE,
            mimeTypes = listOf("application/pdf", "image/*")
        ),
        ToolSpec(
            id = ToolId.BANK_STATEMENT_TO_EXCEL,
            name = "Bank Statement to Excel",
            description = "Parse transaction dates, descriptions & amounts into .xlsx offline",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "Data Extraction",
            uiMode = ToolUiMode.PDF_OR_IMAGE,
            mimeTypes = listOf("application/pdf", "image/*")
        ),
        ToolSpec(
            id = ToolId.INVOICE_TO_EXCEL,
            name = "Invoice to Excel",
            description = "Extract invoice numbers, dates, line items & totals into .xlsx",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "Data Extraction",
            uiMode = ToolUiMode.PDF_OR_IMAGE,
            mimeTypes = listOf("application/pdf", "image/*")
        ),
        ToolSpec(
            id = ToolId.RECEIPT_OCR,
            name = "Receipt OCR",
            description = "Scan receipts offline to extract merchant, date, items & total",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "Data Extraction",
            uiMode = ToolUiMode.PDF_OR_IMAGE,
            mimeTypes = listOf("image/*", "application/pdf")
        ),
        ToolSpec(
            id = ToolId.PURCHASE_ORDER_OCR,
            name = "Purchase Order OCR",
            description = "Extract PO numbers, vendor details & ordered line items to Excel",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "Data Extraction",
            uiMode = ToolUiMode.PDF_OR_IMAGE,
            mimeTypes = listOf("application/pdf", "image/*")
        ),
        ToolSpec(
            id = ToolId.ENHANCE_SCANNED_PDF,
            name = "Enhance Scanned PDF",
            description = "Sharpen text, boost contrast & whiten backgrounds on scanned PDFs",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "Scan Enhancement",
            uiMode = ToolUiMode.SINGLE_PDF,
            badge = ToolBadge.HOT,
            isPopular = true
        ),
        ToolSpec(
            id = ToolId.CLEAN_UP_PDF,
            name = "Clean Up PDF",
            description = "Remove speckles, stains & bleed-through noise from scanned PDFs",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "Scan Enhancement",
            uiMode = ToolUiMode.SINGLE_PDF,
            badge = ToolBadge.NEW,
            isPopular = true
        ),
        ToolSpec(
            id = ToolId.PDF_SHADOW_REMOVER,
            name = "PDF Shadow Remover",
            description = "Normalize uneven lighting and eliminate dark camera shadows",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "Scan Enhancement",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.CROP_SCANNED_PDF,
            name = "Crop Scanned PDF",
            description = "Auto-detect content bounds and trim excess borders on scanned pages",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "Scan Enhancement",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.HANDWRITTEN_NOTES_ENHANCER,
            name = "Handwritten Notes Enhancer",
            description = "Boost pen ink clarity and whiten notebook backgrounds offline",
            category = ToolCategory.AI_FILE_PROCESSING,
            subCategory = "Scan Enhancement",
            uiMode = ToolUiMode.PDF_OR_IMAGE,
            mimeTypes = listOf("application/pdf", "image/*")
        ),

        // ============================================================
        // 4. CONVERT (35 tools)
        // ============================================================
        ToolSpec(
            id = ToolId.PDF_TO_WORD,
            name = "PDF to Word",
            description = "Convert PDF text & paragraphs into editable .docx Word files",
            category = ToolCategory.CONVERT,
            subCategory = "Convert from PDF",
            uiMode = ToolUiMode.SINGLE_PDF,
            badge = ToolBadge.HOT,
            isPopular = true
        ),
        ToolSpec(
            id = ToolId.PDF_TO_PPT,
            name = "PDF to PPT",
            description = "Convert each PDF page into a PowerPoint .pptx presentation slide",
            category = ToolCategory.CONVERT,
            subCategory = "Convert from PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.PDF_TO_EXCEL,
            name = "PDF to Excel",
            description = "Extract PDF text rows & columns into an editable .xlsx spreadsheet",
            category = ToolCategory.CONVERT,
            subCategory = "Convert from PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.PDF_TO_TXT,
            name = "PDF to TXT",
            description = "Extract all readable plain text from a PDF into a .txt file",
            category = ToolCategory.CONVERT,
            subCategory = "Convert from PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.PDF_TO_RTF,
            name = "PDF to RTF",
            description = "Export PDF document text into Rich Text Format (.rtf)",
            category = ToolCategory.CONVERT,
            subCategory = "Convert from PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.PDF_TO_PNG,
            name = "PDF to PNG",
            description = "Render every PDF page as crisp lossless PNG images",
            category = ToolCategory.CONVERT,
            subCategory = "Convert from PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.PDF_TO_JPG,
            name = "PDF to JPG",
            description = "Render PDF pages as compact high-quality JPG images",
            category = ToolCategory.CONVERT,
            subCategory = "Convert from PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.PDF_TO_LONG_IMAGE,
            name = "PDF to Long Image",
            description = "Stitch all PDF pages vertically into one seamless long PNG image",
            category = ToolCategory.CONVERT,
            subCategory = "Convert from PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.PDF_TO_PDFA,
            name = "PDF to PDF/A",
            description = "Convert PDF to archival-ready PDF/A-1b compliant structure",
            category = ToolCategory.CONVERT,
            subCategory = "Convert from PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.PDF_TO_MARKDOWN,
            name = "PDF to Markdown",
            description = "Extract PDF headings, lists & paragraphs as clean Markdown (.md)",
            category = ToolCategory.CONVERT,
            subCategory = "Convert from PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.PDF_TO_SCANNED_PDF,
            name = "PDF to Scanned PDF",
            description = "Apply realistic paper texture, subtle tilt & print look to PDFs",
            category = ToolCategory.CONVERT,
            subCategory = "Convert from PDF",
            uiMode = ToolUiMode.SINGLE_PDF,
            badge = ToolBadge.NEW
        ),
        ToolSpec(
            id = ToolId.WORD_TO_PDF,
            name = "Word to PDF",
            description = "Convert .docx Word documents into clean multi-page PDFs offline",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "*/*")
        ),
        ToolSpec(
            id = ToolId.PPT_TO_PDF,
            name = "PPT to PDF",
            description = "Convert .pptx PowerPoint presentations into landscape PDF slides",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("application/vnd.openxmlformats-officedocument.presentationml.presentation", "*/*")
        ),
        ToolSpec(
            id = ToolId.EXCEL_TO_PDF,
            name = "Excel to PDF",
            description = "Convert .xlsx spreadsheets & .csv tables into formatted PDF tables",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "text/csv", "*/*")
        ),
        ToolSpec(
            id = ToolId.TXT_TO_PDF,
            name = "TXT to PDF",
            description = "Convert plain text files into cleanly paginated PDF documents",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("text/plain", "*/*")
        ),
        ToolSpec(
            id = ToolId.RTF_TO_PDF,
            name = "RTF to PDF",
            description = "Parse Rich Text Format (.rtf) files and export to PDF offline",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("application/rtf", "text/rtf", "*/*")
        ),
        ToolSpec(
            id = ToolId.MARKDOWN_TO_PDF,
            name = "Markdown to PDF",
            description = "Render Markdown (.md) headings, lists & code blocks to styled PDF",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("text/markdown", "text/plain", "*/*")
        ),
        ToolSpec(
            id = ToolId.ODP_TO_PDF,
            name = "ODP to PDF",
            description = "Convert OpenDocument Presentation (.odp) files to PDF offline",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("application/vnd.oasis.opendocument.presentation", "*/*")
        ),
        ToolSpec(
            id = ToolId.ODS_TO_PDF,
            name = "ODS to PDF",
            description = "Convert OpenDocument Spreadsheet (.ods) files to PDF tables",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("application/vnd.oasis.opendocument.spreadsheet", "*/*")
        ),
        ToolSpec(
            id = ToolId.ODT_TO_PDF,
            name = "ODT to PDF",
            description = "Convert OpenDocument Text (.odt) files into formatted PDFs",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("application/vnd.oasis.opendocument.text", "*/*")
        ),
        ToolSpec(
            id = ToolId.HTML_TO_PDF,
            name = "HTML to PDF",
            description = "Convert local .html web pages or pasted HTML markup into PDF",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("text/html", "*/*")
        ),
        ToolSpec(
            id = ToolId.EPUB_TO_PDF,
            name = "EPUB to PDF",
            description = "Convert DRM-free .epub e-books into readable multi-page PDFs",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("application/epub+zip", "*/*")
        ),
        ToolSpec(
            id = ToolId.OFD_TO_PDF,
            name = "OFD to PDF",
            description = "Parse Open Fixed-layout Document (.ofd) archives into PDF pages",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("*/*")
        ),
        ToolSpec(
            id = ToolId.CAJ_TO_PDF,
            name = "CAJ to PDF",
            description = "Extract embedded streams & text from .caj documents to PDF offline",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("*/*")
        ),
        ToolSpec(
            id = ToolId.JPG_TO_PDF,
            name = "JPG to PDF",
            description = "Combine one or more JPG images into a single PDF document",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.MULTI_IMAGE,
            mimeTypes = listOf("image/jpeg", "image/*")
        ),
        ToolSpec(
            id = ToolId.PNG_TO_PDF,
            name = "PNG to PDF",
            description = "Combine one or more PNG images into a high-resolution PDF",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.MULTI_IMAGE,
            mimeTypes = listOf("image/png", "image/*")
        ),
        ToolSpec(
            id = ToolId.SVG_TO_PDF,
            name = "SVG to PDF",
            description = "Render SVG vector graphics into crisp PDF pages offline",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("image/svg+xml", "*/*")
        ),
        ToolSpec(
            id = ToolId.TIFF_TO_PDF,
            name = "TIFF to PDF",
            description = "Convert TIFF/TIF image scans into portable PDF documents",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.MULTI_IMAGE,
            mimeTypes = listOf("image/tiff", "image/*", "*/*")
        ),
        ToolSpec(
            id = ToolId.HEIC_TO_PDF,
            name = "HEIC to PDF",
            description = "Convert HEIC/HEIF photos directly into PDF pages offline",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.MULTI_IMAGE,
            mimeTypes = listOf("image/heic", "image/heif", "image/*", "*/*")
        ),
        ToolSpec(
            id = ToolId.WEBP_TO_PDF,
            name = "WebP to PDF",
            description = "Convert WebP images into a clean PDF document offline",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.MULTI_IMAGE,
            mimeTypes = listOf("image/webp", "image/*")
        ),
        ToolSpec(
            id = ToolId.CAD_TO_PDF,
            name = "CAD to PDF",
            description = "Render DXF CAD vector drawings (lines, arcs, circles, text) to PDF",
            category = ToolCategory.CONVERT,
            subCategory = "Convert to PDF",
            uiMode = ToolUiMode.ANY_DOCUMENT,
            mimeTypes = listOf("*/*")
        ),
        ToolSpec(
            id = ToolId.HEIC_TO_JPG,
            name = "HEIC to JPG",
            description = "Convert HEIC/HEIF photos into universal JPG images offline",
            category = ToolCategory.CONVERT,
            subCategory = "Image Conversion",
            uiMode = ToolUiMode.SINGLE_IMAGE,
            mimeTypes = listOf("image/*", "*/*")
        ),
        ToolSpec(
            id = ToolId.HEIC_TO_PNG,
            name = "HEIC to PNG",
            description = "Convert HEIC/HEIF photos into lossless PNG images offline",
            category = ToolCategory.CONVERT,
            subCategory = "Image Conversion",
            uiMode = ToolUiMode.SINGLE_IMAGE,
            mimeTypes = listOf("image/*", "*/*")
        ),
        ToolSpec(
            id = ToolId.WEBP_TO_PNG,
            name = "WebP to PNG",
            description = "Convert WebP images into transparent-safe PNG files offline",
            category = ToolCategory.CONVERT,
            subCategory = "Image Conversion",
            uiMode = ToolUiMode.SINGLE_IMAGE,
            mimeTypes = listOf("image/*")
        ),
        ToolSpec(
            id = ToolId.PNG_TO_WEBP,
            name = "PNG to WebP",
            description = "Convert PNG images into lightweight WebP files offline",
            category = ToolCategory.CONVERT,
            subCategory = "Image Conversion",
            uiMode = ToolUiMode.SINGLE_IMAGE,
            mimeTypes = listOf("image/*")
        ),

        // ============================================================
        // 5. EDIT FILES (16 tools)
        // ============================================================
        ToolSpec(
            id = ToolId.EDIT_PDF,
            name = "Edit PDF",
            description = "Add text, draw, highlight, erase & annotate directly on PDF pages",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Edit Documents",
            uiMode = ToolUiMode.INTERACTIVE_CANVAS,
            badge = ToolBadge.HOT,
            isPopular = true
        ),
        ToolSpec(
            id = ToolId.WORD_EDITOR,
            name = "Word Editor",
            description = "Open, write & edit .docx / text documents offline and export DOCX/PDF",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Edit Documents",
            uiMode = ToolUiMode.RICH_EDITOR,
            mimeTypes = listOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "text/plain", "*/*")
        ),
        ToolSpec(
            id = ToolId.MARKDOWN_EDITOR,
            name = "Markdown Editor",
            description = "Write & preview Markdown documents offline and export .md / .pdf",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Edit Documents",
            uiMode = ToolUiMode.RICH_EDITOR,
            mimeTypes = listOf("text/markdown", "text/plain", "*/*")
        ),
        ToolSpec(
            id = ToolId.REPLACE_PDF_TEXT,
            name = "Replace PDF Text",
            description = "Find & replace text strings across a PDF document offline",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Edit Documents",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.EDIT_SCANNED_PDF_TEXT,
            name = "Edit Scanned PDF Text",
            description = "OCR scanned PDF pages, edit the text & regenerate a clean PDF",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Edit Documents",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.SCANNED_PDF_EDITOR,
            name = "Scanned PDF Editor",
            description = "Visually white-out, add text & annotate scanned PDF pages",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Edit Documents",
            uiMode = ToolUiMode.INTERACTIVE_CANVAS,
            badge = ToolBadge.NEW
        ),
        ToolSpec(
            id = ToolId.PDF_ERASER,
            name = "PDF Eraser",
            description = "White-out and permanently erase unwanted content on any PDF page",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Edit Documents",
            uiMode = ToolUiMode.INTERACTIVE_CANVAS
        ),
        ToolSpec(
            id = ToolId.PDF_HANDWRITING_REMOVER,
            name = "PDF Handwriting Remover",
            description = "Remove colored pen/pencil notes from PDF pages while keeping text",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Edit Documents",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.REMOVE_PDF_ANNOTATIONS,
            name = "Remove PDF Annotations",
            description = "Strip all comments, highlights, stamps & markups from a PDF",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Edit Documents",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.ANNOTATE_PDF,
            name = "Annotate PDF",
            description = "Highlight, sketch, underline & place notes on PDF pages",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Edit Documents",
            uiMode = ToolUiMode.INTERACTIVE_CANVAS
        ),
        ToolSpec(
            id = ToolId.MAKE_PDF_FILLABLE,
            name = "Make PDF Fillable",
            description = "Add interactive AcroForm text & checkbox fields onto a PDF",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Forms & Branding",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.FILL_OUT_W9,
            name = "Fill Out W-9",
            description = "Complete and generate a clean IRS Form W-9 PDF 100% offline",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Forms & Branding",
            uiMode = ToolUiMode.FORM_W9
        ),
        ToolSpec(
            id = ToolId.FILL_OUT_W4,
            name = "Fill Out W-4",
            description = "Complete and generate a clean IRS Form W-4 PDF 100% offline",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Forms & Branding",
            uiMode = ToolUiMode.FORM_W4
        ),
        ToolSpec(
            id = ToolId.WATERMARK_PDF,
            name = "Watermark PDF",
            description = "Stamp custom text watermarks with angle, opacity & color on PDFs",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Forms & Branding",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.PDF_WATERMARK_REMOVER,
            name = "PDF Watermark Remover",
            description = "Strip watermark layers, annotations & light overlays from PDFs",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Forms & Branding",
            uiMode = ToolUiMode.SINGLE_PDF,
            badge = ToolBadge.HOT,
            isPopular = true
        ),
        ToolSpec(
            id = ToolId.METADATA_EDITOR,
            name = "Metadata Editor",
            description = "Inspect & edit PDF Title, Author, Subject, Keywords & Creator",
            category = ToolCategory.EDIT_FILES,
            subCategory = "Forms & Branding",
            uiMode = ToolUiMode.SINGLE_PDF,
            badge = ToolBadge.NEW
        ),

        // ============================================================
        // 6. PDF TOOLS (19 tools)
        // ============================================================
        ToolSpec(
            id = ToolId.SPLIT_PDF,
            name = "Split PDF",
            description = "Extract page ranges or split every page into separate PDF files",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Organize PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.MERGE_PDF,
            name = "Merge PDF",
            description = "Combine multiple PDF documents into one ordered PDF offline",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Organize PDF",
            uiMode = ToolUiMode.MULTI_PDF
        ),
        ToolSpec(
            id = ToolId.CROP_PDF,
            name = "Crop PDF",
            description = "Trim custom top, bottom, left & right margins on all PDF pages",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Organize PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.CUT_PDF,
            name = "Cut PDF",
            description = "Slice wide/spread PDF pages horizontally or vertically into halves",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Organize PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.ROTATE_PDF,
            name = "Rotate PDF",
            description = "Rotate all or selected PDF pages by 90°, 180°, or 270°",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Organize PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.REMOVE_PDF_PAGES,
            name = "Remove PDF Pages",
            description = "Delete unwanted page numbers or ranges from any PDF",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Organize PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.DESKEW_PDF,
            name = "Deskew PDF",
            description = "Automatically detect tilt angle and straighten crooked PDF scans",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Organize PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.COMPRESS_PDF,
            name = "Compress PDF",
            description = "Shrink PDF file size with selectable quality & DPI compression",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Optimize PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.RESIZE_PDF,
            name = "Resize PDF",
            description = "Scale PDF pages to standard sizes (A4, Letter, Legal, A5, A3)",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Optimize PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.PDF_SCANNER,
            name = "PDF Scanner",
            description = "Capture photos with camera or gallery, auto-enhance & save as PDF",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Optimize PDF",
            uiMode = ToolUiMode.SCANNER,
            mimeTypes = listOf("image/*")
        ),
        ToolSpec(
            id = ToolId.REPAIR_PDF,
            name = "Repair PDF",
            description = "Recover & rebuild damaged cross-reference tables in corrupted PDFs",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Optimize PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.FLATTEN_PDF,
            name = "Flatten PDF",
            description = "Flatten interactive forms & annotations into locked static pages",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Optimize PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.MAKE_PDF_SEARCHABLE,
            name = "Make PDF Searchable",
            description = "Run offline OCR & embed an invisible selectable text layer into PDF",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Optimize PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.TEXT_TO_OUTLINES,
            name = "Text to outlines",
            description = "Convert selectable PDF text into non-editable visual outlines",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "Optimize PDF",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.PROTECT_PDF,
            name = "Protect PDF",
            description = "Encrypt PDFs with AES password protection & permission locks",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "PDF Security",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.UNLOCK_PDF,
            name = "Unlock PDF",
            description = "Remove password encryption from authorized PDFs offline",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "PDF Security",
            uiMode = ToolUiMode.SINGLE_PDF
        ),
        ToolSpec(
            id = ToolId.SIGN_PDF,
            name = "Sign PDF",
            description = "Draw your handwritten signature & place it anywhere on a PDF",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "PDF Security",
            uiMode = ToolUiMode.INTERACTIVE_CANVAS,
            badge = ToolBadge.HOT
        ),
        ToolSpec(
            id = ToolId.PDF_COMPARISON,
            name = "PDF Comparison",
            description = "Compare two PDFs page-by-page & highlight every text difference",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "PDF Security",
            uiMode = ToolUiMode.TWO_PDF_COMPARE
        ),
        ToolSpec(
            id = ToolId.PDF_REDACTION,
            name = "PDF Redaction",
            description = "Permanently black-out sensitive words or phrases in a PDF",
            category = ToolCategory.PDF_TOOLS,
            subCategory = "PDF Security",
            uiMode = ToolUiMode.SINGLE_PDF
        )
    )

    val byId: Map<ToolId, ToolSpec> = allTools.associateBy { it.id }

    fun get(id: ToolId): ToolSpec = byId.getValue(id)

    fun popularTools(): List<ToolSpec> = allTools.filter { it.isPopular }

    fun byCategory(category: ToolCategory): List<ToolSpec> =
        allTools.filter { it.category == category }

    fun search(query: String): List<ToolSpec> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return allTools
        return allTools.filter {
            it.name.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.category.title.lowercase().contains(q) ||
                it.subCategory.lowercase().contains(q)
        }
    }
}
