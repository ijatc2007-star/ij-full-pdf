package com.lightpdf.offline.model

import java.io.File

enum class ToolCategory(val title: String, val accentHex: Long) {
    AI_TOOLS("AI Tools", 0xFF6366F1),
    IMAGE_TOOLS("Image Tools", 0xFFEC4899),
    AI_FILE_PROCESSING("AI File Processing", 0xFF0EA5E9),
    CONVERT("Convert", 0xFF10B981),
    EDIT_FILES("Edit Files", 0xFFF59E0B),
    PDF_TOOLS("PDF Tools", 0xFF1A4FFF)
}

enum class ToolBadge { NONE, HOT, NEW }

enum class ToolUiMode {
    SINGLE_PDF,          // Pick 1 PDF + options -> output file
    MULTI_PDF,           // Pick 2+ PDFs -> output file
    TWO_PDF_COMPARE,     // Pick 2 PDFs to compare
    SINGLE_IMAGE,        // Pick 1 image + options -> output file/text
    MULTI_IMAGE,         // Pick 1+ images -> output PDF
    PDF_OR_IMAGE,        // Pick 1 PDF or image -> output text/file
    ANY_DOCUMENT,        // Pick document file (docx, xlsx, pptx, txt, md, html, epub, etc.)
    INTERACTIVE_CANVAS,  // Render PDF/image on interactive touch canvas (draw, text, erase, sign, mask)
    CHAT_DOCUMENT,       // ChatPDF / ChatYouTube interactive Q&A interface
    AI_AGENT,            // Offline natural-language workflow agent
    MINDMAP,             // Generate & visualize interactive mind map
    GENERATOR_PDF,       // Structured offline PDF generator
    GENERATOR_PPT,       // Offline presentation maker
    GENERATOR_INVOICE,   // Interactive offline invoice builder
    FORM_W9,             // Built-in offline W-9 form filler
    FORM_W4,             // Built-in offline W-4 form filler
    RICH_EDITOR,         // Word / Markdown offline document editor
    SCANNER              // Camera / photo document scanner -> enhanced PDF
}

enum class ToolId {
    // 1. AI Tools (13)
    AI_AGENT,
    AI_PDF_GENERATOR,
    AI_PRESENTATION_MAKER,
    AI_INVOICE_GENERATOR,
    CHAT_PDF,
    AI_CREATE_MINDMAPS,
    AI_SUMMARIZER,
    AI_ANALYSIS,
    CHAT_YOUTUBE,
    PDF_FORM_FILLER,
    PDF_TRANSLATION,
    IMAGE_TRANSLATION,
    TRANSLATE_SCANNED_PDF,

    // 2. Image Tools (6)
    AI_IMAGE_WATERMARK_REMOVER,
    AI_LOGO_REMOVER,
    AI_STICKER_REMOVER,
    IMAGE_TEXT_REMOVER,
    IMAGE_TEXT_EDITOR,
    IMAGE_HANDWRITING_REMOVER,

    // 3. AI File Processing (18)
    OCR,
    IMAGE_TO_TEXT,
    JPG_TO_WORD,
    IMAGE_TO_EXCEL,
    SCREENSHOT_TO_TEXT,
    HANDWRITING_TO_TEXT,
    CURSIVE_TO_TEXT,
    MATH_TO_LATEX,
    DOCUMENT_DATA_EXTRACTOR,
    BANK_STATEMENT_TO_EXCEL,
    INVOICE_TO_EXCEL,
    RECEIPT_OCR,
    PURCHASE_ORDER_OCR,
    ENHANCE_SCANNED_PDF,
    CLEAN_UP_PDF,
    PDF_SHADOW_REMOVER,
    CROP_SCANNED_PDF,
    HANDWRITTEN_NOTES_ENHANCER,

    // 4. Convert (35)
    PDF_TO_WORD,
    PDF_TO_PPT,
    PDF_TO_EXCEL,
    PDF_TO_TXT,
    PDF_TO_RTF,
    PDF_TO_PNG,
    PDF_TO_JPG,
    PDF_TO_LONG_IMAGE,
    PDF_TO_PDFA,
    PDF_TO_MARKDOWN,
    PDF_TO_SCANNED_PDF,
    WORD_TO_PDF,
    PPT_TO_PDF,
    EXCEL_TO_PDF,
    TXT_TO_PDF,
    RTF_TO_PDF,
    MARKDOWN_TO_PDF,
    ODP_TO_PDF,
    ODS_TO_PDF,
    ODT_TO_PDF,
    HTML_TO_PDF,
    EPUB_TO_PDF,
    OFD_TO_PDF,
    CAJ_TO_PDF,
    JPG_TO_PDF,
    PNG_TO_PDF,
    SVG_TO_PDF,
    TIFF_TO_PDF,
    HEIC_TO_PDF,
    WEBP_TO_PDF,
    CAD_TO_PDF,
    HEIC_TO_JPG,
    HEIC_TO_PNG,
    WEBP_TO_PNG,
    PNG_TO_WEBP,

    // 5. Edit Files (16)
    EDIT_PDF,
    WORD_EDITOR,
    MARKDOWN_EDITOR,
    REPLACE_PDF_TEXT,
    EDIT_SCANNED_PDF_TEXT,
    SCANNED_PDF_EDITOR,
    PDF_ERASER,
    PDF_HANDWRITING_REMOVER,
    REMOVE_PDF_ANNOTATIONS,
    ANNOTATE_PDF,
    MAKE_PDF_FILLABLE,
    FILL_OUT_W9,
    FILL_OUT_W4,
    WATERMARK_PDF,
    PDF_WATERMARK_REMOVER,
    METADATA_EDITOR,

    // 6. PDF Tools (19)
    SPLIT_PDF,
    MERGE_PDF,
    CROP_PDF,
    CUT_PDF,
    ROTATE_PDF,
    REMOVE_PDF_PAGES,
    DESKEW_PDF,
    COMPRESS_PDF,
    RESIZE_PDF,
    PDF_SCANNER,
    REPAIR_PDF,
    FLATTEN_PDF,
    MAKE_PDF_SEARCHABLE,
    TEXT_TO_OUTLINES,
    PROTECT_PDF,
    UNLOCK_PDF,
    SIGN_PDF,
    PDF_COMPARISON,
    PDF_REDACTION
}

data class ToolSpec(
    val id: ToolId,
    val name: String,
    val description: String,
    val category: ToolCategory,
    val subCategory: String,
    val uiMode: ToolUiMode,
    val mimeTypes: List<String> = listOf("application/pdf", "application/octet-stream"),
    val badge: ToolBadge = ToolBadge.NONE,
    val isPopular: Boolean = false
)

data class MindMapNode(
    val title: String,
    val children: List<MindMapNode> = emptyList()
)

data class ToolExecutionResult(
    val success: Boolean,
    val message: String,
    val outputFiles: List<File> = emptyList(),
    val textOutput: String? = null,
    val tableRows: List<List<String>> = emptyList(),
    val mindMapRoot: MindMapNode? = null
)

data class ToolParams(
    val textParam1: String = "",
    val textParam2: String = "",
    val textParam3: String = "",
    val textParam4: String = "",
    val intParam: Int = 0,
    val floatParam: Float = 0.5f,
    val boolParam: Boolean = false,
    val mapParams: Map<String, String> = emptyMap()
)

data class CanvasStroke(
    val points: List<Pair<Float, Float>>, // Normalized 0..1 coordinates
    val colorArgb: Int,
    val strokeWidthNorm: Float,
    val isEraser: Boolean = false
)

data class CanvasTextOverlay(
    val text: String,
    val xNorm: Float,
    val yNorm: Float,
    val colorArgb: Int,
    val fontSizeSp: Float = 16f,
    val fillBackground: Boolean = false,
    val backgroundArgb: Int = 0xFFFFFFFF.toInt()
)

data class CanvasOverlayData(
    val pageIndex: Int = 0,
    val strokes: List<CanvasStroke> = emptyList(),
    val texts: List<CanvasTextOverlay> = emptyList()
)

data class ChatMessage(
    val isUser: Boolean,
    val text: String
)
