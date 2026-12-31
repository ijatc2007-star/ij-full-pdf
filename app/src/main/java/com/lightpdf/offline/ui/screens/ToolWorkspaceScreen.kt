package com.lightpdf.offline.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.lightpdf.offline.engine.ConversionEngine
import com.lightpdf.offline.engine.FileStorageHelper
import com.lightpdf.offline.engine.ImageEnhanceEngine
import com.lightpdf.offline.engine.OcrEngine
import com.lightpdf.offline.engine.OcrLanguage
import com.lightpdf.offline.engine.OfflineArabicTranslator
import com.lightpdf.offline.engine.PdfCoreEngine
import com.lightpdf.offline.engine.ToolDispatcher
import com.lightpdf.offline.model.CanvasOverlayData
import com.lightpdf.offline.model.ChatMessage
import com.lightpdf.offline.model.ToolExecutionResult
import com.lightpdf.offline.model.ToolId
import com.lightpdf.offline.model.ToolParams
import com.lightpdf.offline.model.ToolSpec
import com.lightpdf.offline.model.ToolUiMode
import com.lightpdf.offline.ui.components.InteractiveCanvasEditor
import com.lightpdf.offline.ui.components.ResultCard
import com.lightpdf.offline.ui.i18n.AppLang
import com.lightpdf.offline.ui.i18n.LocalAppLang
import com.lightpdf.offline.ui.i18n.ToolLocalization
import com.lightpdf.offline.ui.i18n.tr
import com.lightpdf.offline.ui.theme.BrandBlue
import com.lightpdf.offline.ui.theme.BrandEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val ocrPoweredTools = setOf(
    ToolId.OCR,
    ToolId.IMAGE_TO_TEXT,
    ToolId.JPG_TO_WORD,
    ToolId.IMAGE_TO_EXCEL,
    ToolId.SCREENSHOT_TO_TEXT,
    ToolId.HANDWRITING_TO_TEXT,
    ToolId.CURSIVE_TO_TEXT,
    ToolId.DOCUMENT_DATA_EXTRACTOR,
    ToolId.BANK_STATEMENT_TO_EXCEL,
    ToolId.INVOICE_TO_EXCEL,
    ToolId.RECEIPT_OCR,
    ToolId.PURCHASE_ORDER_OCR,
    ToolId.MAKE_PDF_SEARCHABLE,
    ToolId.IMAGE_TRANSLATION,
    ToolId.TRANSLATE_SCANNED_PDF,
    ToolId.PDF_TRANSLATION,
    ToolId.EDIT_SCANNED_PDF_TEXT,
    ToolId.PDF_REDACTION
)

private val translationTools = setOf(
    ToolId.PDF_TRANSLATION,
    ToolId.IMAGE_TRANSLATION,
    ToolId.TRANSLATE_SCANNED_PDF
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolWorkspaceScreen(
    tool: ToolSpec,
    onBack: () -> Unit,
    onPreviewPdf: (File) -> Unit,
    onOpenCameraLens: () -> Unit = {}
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val scope = rememberCoroutineScope()

    val selectedFiles = remember(tool.id) { mutableStateListOf<File>() }
    var isRunning by remember(tool.id) { mutableStateOf(false) }
    var result by remember(tool.id) { mutableStateOf<ToolExecutionResult?>(null) }

    var text1 by remember(tool.id) { mutableStateOf("") }
    var text2 by remember(tool.id) { mutableStateOf("") }
    var text3 by remember(tool.id) { mutableStateOf("") }
    var text4 by remember(tool.id) { mutableStateOf(if (tool.id in ocrPoweredTools) "ara+eng" else "") }
    var intParam by remember(tool.id) {
        mutableIntStateOf(
            when (tool.id) {
                ToolId.ROTATE_PDF -> 90
                ToolId.COMPRESS_PDF -> 55
                ToolId.AI_SUMMARIZER -> 5
                else -> 0
            }
        )
    }
    var floatParam by remember(tool.id) {
        mutableFloatStateOf(
            when (tool.id) {
                ToolId.WATERMARK_PDF -> 0.25f
                ToolId.CROP_PDF -> 10f
                else -> 0.5f
            }
        )
    }
    var boolParam by remember(tool.id) { mutableStateOf(false) }

    // Offline Arabic translation model state (shown inside translation tools)
    var isArabicPackReady by remember(tool.id) { mutableStateOf(false) }
    var isDownloadingPack by remember(tool.id) { mutableStateOf(false) }
    LaunchedEffect(tool.id) {
        if (tool.id in translationTools) {
            isArabicPackReady = OfflineArabicTranslator.isArabicEnglishReady()
        }
    }

    val formFields = remember(tool.id) {
        mutableStateOf(
            when (tool.id) {
                ToolId.AI_INVOICE_GENERATOR -> mapOf(
                    "company" to "IJ Studio",
                    "client" to "Client Name",
                    "invoiceNo" to "INV-2026-001",
                    "date" to "2026-12-30",
                    "currency" to "$",
                    "tax" to "5",
                    "items" to "Design Services, 2, 150\nConsulting Hours, 3, 100"
                )
                ToolId.FILL_OUT_W9 -> mapOf(
                    "name" to "", "business" to "", "classification" to "Individual/sole proprietor",
                    "address" to "", "cityStateZip" to "", "tin" to "", "signature" to "", "date" to "2026-12-30"
                )
                ToolId.FILL_OUT_W4 -> mapOf(
                    "name" to "", "ssn" to "", "address" to "",
                    "filingStatus" to "Single or Married filing separately",
                    "multipleJobs" to "No", "dependents" to "0", "otherIncome" to "0",
                    "deductions" to "0", "extraWithholding" to "0", "signature" to "", "date" to "2026-12-30"
                )
                else -> emptyMap()
            }
        )
    }

    // Multi-page canvas overlay map!
    var canvasBitmap by remember(tool.id) { mutableStateOf<Bitmap?>(null) }
    var canvasPageIndex by remember(tool.id) { mutableIntStateOf(0) }
    var canvasPageCount by remember(tool.id) { mutableIntStateOf(1) }
    val canvasOverlaysByPage = remember(tool.id) { mutableStateMapOf<Int, CanvasOverlayData>() }

    val chatMessages = remember(tool.id) { mutableStateListOf<ChatMessage>() }
    var chatInput by remember(tool.id) { mutableStateOf("") }

    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && pendingCameraFile != null && pendingCameraFile!!.length() > 0) {
            selectedFiles.add(pendingCameraFile!!)
        }
    }

    val singlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val f = withContext(Dispatchers.IO) { FileStorageHelper.copyUriToWorkFile(context, uri) }
                if (tool.uiMode == ToolUiMode.TWO_PDF_COMPARE) {
                    if (selectedFiles.size >= 2) selectedFiles.clear()
                    selectedFiles.add(f)
                } else {
                    selectedFiles.clear()
                    selectedFiles.add(f)
                    canvasOverlaysByPage.clear()
                }
                result = null
                canvasPageIndex = 0

                if (tool.id == ToolId.WORD_EDITOR) {
                    text1 = f.nameWithoutExtension
                    text2 = withContext(Dispatchers.IO) { ConversionEngine.extractTextFromDocx(f) }
                } else if (tool.id == ToolId.MARKDOWN_EDITOR) {
                    text1 = f.nameWithoutExtension
                    text2 = withContext(Dispatchers.IO) { f.readText() }
                } else if (tool.id == ToolId.METADATA_EDITOR && FileStorageHelper.isPdfFile(f)) {
                    val meta = withContext(Dispatchers.IO) { PdfCoreEngine.readMetadata(f) }
                    text1 = meta["Title"].orEmpty()
                    text2 = meta["Author"].orEmpty()
                    text3 = meta["Subject"].orEmpty()
                    text4 = meta["Keywords"].orEmpty()
                } else if (tool.id == ToolId.PDF_FORM_FILLER && FileStorageHelper.isPdfFile(f)) {
                    val detected = withContext(Dispatchers.IO) { PdfCoreEngine.readFormFields(f) }
                    if (detected.isNotEmpty()) {
                        text1 = detected.entries.joinToString("\n") { "${it.key}=${it.value}" }
                    }
                } else if (tool.id == ToolId.EDIT_SCANNED_PDF_TEXT) {
                    isRunning = true
                    text1 = withContext(Dispatchers.IO) {
                        OcrEngine.ocrFile(context, f, OcrLanguage.fromCode(text4))
                    }
                    isRunning = false
                }
            }
        }
    }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) {
                    uris.map { FileStorageHelper.copyUriToWorkFile(context, it) }
                }
                selectedFiles.addAll(copied)
                result = null
            }
        }
    }

    LaunchedEffect(selectedFiles.firstOrNull(), canvasPageIndex) {
        if (tool.uiMode != ToolUiMode.INTERACTIVE_CANVAS) return@LaunchedEffect
        val file = selectedFiles.firstOrNull() ?: return@LaunchedEffect
        try {
            val (cnt, bmp) = withContext(Dispatchers.IO) {
                if (FileStorageHelper.isPdfFile(file)) {
                    PdfCoreEngine.getPageCount(file) to PdfCoreEngine.renderPageBitmap(file, canvasPageIndex, scale = 1.6f)
                } else {
                    1 to ImageEnhanceEngine.decodeBitmapSafe(file, maxDim = 1600)
                }
            }
            canvasBitmap?.recycle()
            canvasPageCount = cnt
            canvasBitmap = bmp
        } catch (_: Exception) {
        }
    }

    DisposableEffect(tool.id) {
        onDispose { canvasBitmap?.recycle() }
    }

    fun launchPicker() {
        // Use universal */* for ANY_DOCUMENT or mixed pickers so Android OEM pickers never grey out files!
        val mimes = tool.mimeTypes.toTypedArray()
        when (tool.uiMode) {
            ToolUiMode.MULTI_PDF, ToolUiMode.MULTI_IMAGE, ToolUiMode.SCANNER, ToolUiMode.AI_AGENT ->
                multiPicker.launch(mimes)
            else -> singlePicker.launch(mimes)
        }
    }

    fun runTool() {
        scope.launch {
            isRunning = true
            result = null
            val params = ToolParams(
                textParam1 = text1,
                textParam2 = text2,
                textParam3 = text3,
                textParam4 = text4,
                intParam = intParam,
                floatParam = floatParam,
                boolParam = boolParam,
                mapParams = formFields.value
            )
            result = ToolDispatcher.execute(
                context = context,
                toolId = tool.id,
                inputFiles = selectedFiles.toList(),
                params = params,
                canvasOverlaysByPage = canvasOverlaysByPage.toMap()
            )
            isRunning = false
        }
    }

    val toolTitle = ToolLocalization.name(tool, lang)
    val toolDesc = ToolLocalization.description(tool, lang)
    val catTitle = ToolLocalization.categoryTitle(tool.category, lang)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(toolTitle, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            text = "$catTitle • ${tr(lang, "مجاني وأوفلاين 100%", "100% Free & Offline")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Text(
                    text = toolDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }

            // Inline Offline Arabic Pack Download Banner inside Translation Tools
            if (tool.id in translationTools) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isArabicPackReady) BrandEmerald.copy(alpha = 0.10f) else BrandBlue.copy(alpha = 0.08f)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isArabicPackReady) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDownload,
                                contentDescription = null,
                                tint = if (isArabicPackReady) BrandEmerald else BrandBlue
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isArabicPackReady)
                                    tr(lang, "القاموس العصبي العربي ↔ الإنجليزي جاهز 100% أوفلاين", "Offline Arabic ↔ English Neural Pack Ready")
                                else
                                    tr(lang, "نزّل القاموس العربي أوفلاين (~30 MB) للترجمة الكاملة بدون إنترنت", "Download Offline Arabic Pack (~30 MB) for full neural translation"),
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (!isArabicPackReady) {
                            Button(
                                enabled = !isDownloadingPack,
                                onClick = {
                                    scope.launch {
                                        isDownloadingPack = true
                                        OfflineArabicTranslator.downloadArabicAndEnglishPack(requireWifi = false)
                                        isArabicPackReady = OfflineArabicTranslator.isArabicEnglishReady()
                                        isDownloadingPack = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (isDownloadingPack) tr(lang, "جاري التنزيل...", "Downloading...")
                                    else tr(lang, "تنزيل القاموس العربي أوفلاين الآن", "Download Offline Arabic Pack")
                                )
                            }
                        }
                    }
                }
            }

            // Direct Live Camera Lens button inside Image Translation tool
            if (tool.id == ToolId.IMAGE_TRANSLATION) {
                Button(
                    onClick = onOpenCameraLens,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tr(lang, "توجيه عدسة الكاميرا للترجمة المباشرة", "Point Camera Lens for Live Translation"),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // OCR Language Selector
            if (tool.id in ocrPoweredTools) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr(lang, "لغة التعرف الضوئي OCR (أوفلاين بالكامل)", "Offline OCR Language (Tesseract 5)"),
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OcrLanguage.entries.forEach { ocrOpt ->
                            FilterChip(
                                selected = OcrLanguage.fromCode(text4) == ocrOpt,
                                onClick = { text4 = ocrOpt.tessCode },
                                label = { Text(if (lang == AppLang.AR) ocrOpt.labelAr else ocrOpt.labelEn) }
                            )
                        }
                    }
                }
            }

            val needsFilePicker = tool.uiMode !in setOf(
                ToolUiMode.GENERATOR_PDF,
                ToolUiMode.GENERATOR_PPT,
                ToolUiMode.GENERATOR_INVOICE,
                ToolUiMode.FORM_W9,
                ToolUiMode.FORM_W4
            )

            if (needsFilePicker) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { launchPicker() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            when (tool.uiMode) {
                                ToolUiMode.MULTI_PDF -> tr(lang, "إضافة ملفات PDF", "Add PDF Files")
                                ToolUiMode.MULTI_IMAGE -> tr(lang, "اختيار الصور", "Select Images")
                                ToolUiMode.TWO_PDF_COMPARE -> tr(lang, "اختر PDF (${selectedFiles.size}/2)", "Pick PDF (${selectedFiles.size}/2)")
                                ToolUiMode.SCANNER -> tr(lang, "إضافة من المعرض", "Add From Gallery")
                                ToolUiMode.RICH_EDITOR -> tr(lang, "استيراد ملف (اختياري)", "Import File (Optional)")
                                ToolUiMode.MINDMAP, ToolUiMode.CHAT_DOCUMENT -> tr(lang, "تحميل ملف (اختياري)", "Load File (Optional)")
                                else -> tr(lang, "اختر ملفاً", "Select File")
                            }
                        )
                    }

                    if (tool.uiMode == ToolUiMode.SCANNER) {
                        OutlinedButton(onClick = {
                            try {
                                val imgFile = File(FileStorageHelper.workDir(context), "scan_${System.currentTimeMillis()}.jpg")
                                pendingCameraFile = imgFile
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imgFile)
                                cameraLauncher.launch(uri)
                            } catch (_: Exception) {
                            }
                        }) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = "Camera")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr(lang, "الكاميرا", "Camera"))
                        }
                    }
                }

                if (selectedFiles.isNotEmpty()) {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = tr(lang, "الملفات المختارة (${selectedFiles.size})", "Selected Files (${selectedFiles.size})"),
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelLarge
                            )
                            selectedFiles.forEachIndexed { idx, file ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${file.name} (${FileStorageHelper.formatFileSize(file.length())})",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { selectedFiles.removeAt(idx) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when (tool.uiMode) {
                ToolUiMode.INTERACTIVE_CANVAS -> {
                    val bmp = canvasBitmap
                    if (bmp != null) {
                        val isRemoval = tool.id in setOf(
                            ToolId.AI_IMAGE_WATERMARK_REMOVER,
                            ToolId.AI_LOGO_REMOVER,
                            ToolId.AI_STICKER_REMOVER,
                            ToolId.IMAGE_TEXT_REMOVER
                        )
                        val curOverlay = canvasOverlaysByPage[canvasPageIndex] ?: CanvasOverlayData(pageIndex = canvasPageIndex)
                        InteractiveCanvasEditor(
                            previewBitmap = bmp,
                            pageIndex = canvasPageIndex,
                            pageCount = canvasPageCount,
                            currentPageOverlay = curOverlay,
                            isRemovalBrushMode = isRemoval,
                            defaultEraserMode = tool.id == ToolId.PDF_ERASER,
                            onPageChange = { canvasPageIndex = it },
                            onPageOverlayChanged = { pIdx, ov -> canvasOverlaysByPage[pIdx] = ov }
                        )
                    } else {
                        Text(
                            text = tr(lang, "اختر ملفاً بالأعلى لفتح لوحة التحرير التفاعلية.", "Select a file above to open the interactive offline canvas."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ToolUiMode.CHAT_DOCUMENT -> {
                    if (tool.id == ToolId.CHAT_YOUTUBE || selectedFiles.isEmpty()) {
                        OutlinedTextField(
                            value = text2,
                            onValueChange = { text2 = it },
                            label = {
                                Text(
                                    if (tool.id == ToolId.CHAT_YOUTUBE)
                                        tr(lang, "الصق نص الفيديو أو ملف الترجمة (.srt/.vtt)", "Paste YouTube Transcript / Subtitles (.srt/.vtt)")
                                    else
                                        tr(lang, "أو الصق نص المستند هنا", "Or Paste Document Text")
                                )
                            },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val quickPrompts = if (lang == AppLang.AR) {
                            listOf("تلخيص المستند", "الكلمات المفتاحية والإحصائيات", "أهم التواريخ", "الاستنتاجات الرئيسية")
                        } else {
                            listOf("Summarize", "Key topics & stats", "Important dates", "Main conclusions")
                        }
                        quickPrompts.forEach { prompt ->
                            FilterChip(selected = false, onClick = { chatInput = prompt }, label = { Text(prompt) })
                        }
                    }
                    chatMessages.forEach { msg ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (msg.isUser) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface
                                )
                                .padding(12.dp)
                        ) {
                            Column {
                                Text(
                                    text = if (msg.isUser) tr(lang, "أنت", "You") else "IJ FULL PDF AI",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(text = msg.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = chatInput,
                            onValueChange = { chatInput = it },
                            placeholder = { Text(tr(lang, "اكتب سؤالك هنا أوفلاين...", "Ask a question offline...")) },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        Button(
                            enabled = !isRunning && chatInput.isNotBlank(),
                            onClick = {
                                val q = chatInput.trim()
                                chatInput = ""
                                chatMessages.add(ChatMessage(true, q))
                                scope.launch {
                                    isRunning = true
                                    val res = ToolDispatcher.execute(
                                        context,
                                        tool.id,
                                        selectedFiles.toList(),
                                        ToolParams(textParam1 = q, textParam2 = text2, textParam4 = "ara+eng")
                                    )
                                    chatMessages.add(ChatMessage(false, res.textOutput ?: res.message))
                                    isRunning = false
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                        }
                    }
                }

                ToolUiMode.AI_AGENT -> {
                    OutlinedTextField(
                        value = text1,
                        onValueChange = { text1 = it },
                        label = { Text(tr(lang, "اكتب المهمة بالعربية أو الإنجليزية", "Describe your offline PDF task")) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val presets = if (lang == AppLang.AR) {
                            listOf("استخراج النص عربي", "ترجمة عربي", "دمج وضغط", "إزالة الظل وجعل PDF قابل للبحث", "تحويل وورد", "تحويل إكسل", "تلخيص")
                        } else {
                            listOf("ocr", "translate", "compress and watermark CONFIDENTIAL", "remove shadow and make searchable", "merge and compress", "convert to word", "summarize")
                        }
                        presets.forEach { cmd ->
                            FilterChip(selected = text1 == cmd, onClick = { text1 = cmd }, label = { Text(cmd) })
                        }
                    }
                }

                ToolUiMode.MINDMAP -> {
                    OutlinedTextField(value = text1, onValueChange = { text1 = it }, label = { Text(tr(lang, "العنوان الرئيسي للخريطة", "Central Topic Title")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = text2, onValueChange = { text2 = it }, label = { Text(tr(lang, "أو الصق ملاحظات وعناوين (اختياري عند اختيار PDF)", "Or Paste Outline / Notes")) }, minLines = 4, modifier = Modifier.fillMaxWidth())
                }

                ToolUiMode.GENERATOR_PDF -> {
                    OutlinedTextField(value = text1, onValueChange = { text1 = it }, label = { Text(tr(lang, "عنوان المستند", "Document Title")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Report", "Resume", "Proposal", "Study Notes", "Letter").forEach { tpl ->
                            FilterChip(selected = text2 == tpl || (text2.isEmpty() && tpl == "Report"), onClick = { text2 = tpl }, label = { Text(tpl) })
                        }
                    }
                    OutlinedTextField(value = text3, onValueChange = { text3 = it }, label = { Text(tr(lang, "محتوى المستند والفقرات", "Document Content / Sections")) }, minLines = 6, modifier = Modifier.fillMaxWidth())
                }

                ToolUiMode.GENERATOR_PPT -> {
                    OutlinedTextField(value = text1, onValueChange = { text1 = it }, label = { Text(tr(lang, "موضوع العرض التقديمي", "Presentation Topic")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = text2, onValueChange = { text2 = it }, label = { Text(tr(lang, "محتوى الشرائح (افصل بين الشرائح بسطر فارغ)", "Slides Outline (separate slides with blank line)")) }, minLines = 6, modifier = Modifier.fillMaxWidth())
                }

                ToolUiMode.GENERATOR_INVOICE -> {
                    FormFieldsBlock(
                        fields = listOf(
                            "company" to tr(lang, "اسم شركتك / متجرك", "Your Company / Name"),
                            "client" to tr(lang, "اسم العميل", "Bill To (Client)"),
                            "invoiceNo" to tr(lang, "رقم الفاتورة", "Invoice Number"),
                            "date" to tr(lang, "تاريخ الفاتورة", "Invoice Date"),
                            "currency" to tr(lang, "العملة ($, ر.س, ر.ي)", "Currency Symbol (e.g. $, SAR, YER)"),
                            "tax" to tr(lang, "نسبة الضريبة (%)", "Tax Rate (%)"),
                            "items" to tr(lang, "البنود (كل سطر: الاسم, الكمية, السعر)", "Line Items (Name, Qty, UnitPrice per line)")
                        ),
                        state = formFields.value,
                        onUpdate = { k, v -> formFields.value = formFields.value + (k to v) }
                    )
                }

                ToolUiMode.FORM_W9 -> {
                    FormFieldsBlock(
                        fields = listOf(
                            "name" to "1. Name (as shown on tax return)",
                            "business" to "2. Business Name (optional)",
                            "classification" to "3. Tax Classification",
                            "address" to "5. Street Address",
                            "cityStateZip" to "6. City, State, ZIP",
                            "tin" to "Part I: SSN or EIN",
                            "signature" to "Part II: Signature Name",
                            "date" to "Date"
                        ),
                        state = formFields.value,
                        onUpdate = { k, v -> formFields.value = formFields.value + (k to v) }
                    )
                }

                ToolUiMode.FORM_W4 -> {
                    FormFieldsBlock(
                        fields = listOf(
                            "name" to "Step 1(a) Full Name",
                            "ssn" to "Step 1(b) Social Security Number",
                            "address" to "Step 1(a) Home Address",
                            "filingStatus" to "Step 1(c) Filing Status",
                            "multipleJobs" to "Step 2 Multiple Jobs (Yes/No)",
                            "dependents" to "Step 3 Claim Dependents ($)",
                            "otherIncome" to "Step 4(a) Other Income ($)",
                            "deductions" to "Step 4(b) Deductions ($)",
                            "extraWithholding" to "Step 4(c) Extra Withholding ($)",
                            "signature" to "Step 5 Employee Signature",
                            "date" to "Date"
                        ),
                        state = formFields.value,
                        onUpdate = { k, v -> formFields.value = formFields.value + (k to v) }
                    )
                }

                ToolUiMode.RICH_EDITOR -> {
                    OutlinedTextField(value = text1, onValueChange = { text1 = it }, label = { Text(tr(lang, "اسم الملف", "Document File Name")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = text2, onValueChange = { text2 = it }, label = { Text(if (tool.id == ToolId.MARKDOWN_EDITOR) "Markdown" else tr(lang, "محتوى المستند", "Document Content")) }, minLines = 8, modifier = Modifier.fillMaxWidth())
                }

                else -> {
                    ToolSpecificOptions(
                        toolId = tool.id,
                        lang = lang,
                        text1 = text1, onText1 = { text1 = it },
                        text2 = text2, onText2 = { text2 = it },
                        text3 = text3, onText3 = { text3 = it },
                        text4 = text4, onText4 = { text4 = it },
                        intParam = intParam, onIntParam = { intParam = it },
                        floatParam = floatParam, onFloatParam = { floatParam = it },
                        boolParam = boolParam, onBoolParam = { boolParam = it }
                    )
                }
            }

            if (tool.uiMode != ToolUiMode.CHAT_DOCUMENT) {
                Button(
                    onClick = { runTool() },
                    enabled = !isRunning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.height(22.dp).width(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(tr(lang, "جاري التنفيذ أوفلاين...", "Processing Offline..."))
                    } else {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(tr(lang, "تشغيل: $toolTitle", "Run $toolTitle"), fontWeight = FontWeight.Bold)
                    }
                }
            }

            result?.let { res ->
                ResultCard(result = res, onPreviewPdf = onPreviewPdf)
            }
        }
    }
}

@Composable
private fun FormFieldsBlock(
    fields: List<Pair<String, String>>,
    state: Map<String, String>,
    onUpdate: (String, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        fields.forEach { (key, label) ->
            val multiLine = key == "items"
            OutlinedTextField(
                value = state[key].orEmpty(),
                onValueChange = { onUpdate(key, it) },
                label = { Text(label) },
                minLines = if (multiLine) 4 else 1,
                singleLine = !multiLine,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ToolSpecificOptions(
    toolId: ToolId,
    lang: AppLang,
    text1: String, onText1: (String) -> Unit,
    text2: String, onText2: (String) -> Unit,
    text3: String, onText3: (String) -> Unit,
    text4: String, onText4: (String) -> Unit,
    intParam: Int, onIntParam: (Int) -> Unit,
    floatParam: Float, onFloatParam: (Float) -> Unit,
    boolParam: Boolean, onBoolParam: (Boolean) -> Unit
) {
    when (toolId) {
        ToolId.TXT_TO_PDF, ToolId.HTML_TO_PDF, ToolId.MARKDOWN_TO_PDF -> {
            OutlinedTextField(
                value = text1,
                onValueChange = onText1,
                label = { Text(tr(lang, "أو الصق النص/الكود مباشرة هنا (اختياري)", "Or paste text/HTML/Markdown directly (optional)")) },
                minLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        }

        ToolId.ROTATE_PDF -> {
            Text(tr(lang, "زاوية التدوير", "Rotation Angle"), fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(90, 180, 270).forEach { deg ->
                    FilterChip(selected = intParam == deg, onClick = { onIntParam(deg) }, label = { Text("${deg}°") })
                }
            }
            OutlinedTextField(
                value = text1,
                onValueChange = onText1,
                label = { Text(tr(lang, "الصفحات (اتركه فارغاً للكل، مثال: 1, 3-5)", "Pages (blank for all, e.g. 1, 3-5)")) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        ToolId.SPLIT_PDF -> {
            OutlinedTextField(
                value = text1,
                onValueChange = onText1,
                label = { Text(tr(lang, "نطاق الصفحات (اتركه فارغاً لتقسيم كل صفحة)", "Page range (blank to split every page)")) },
                placeholder = { Text("1-3, 5") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        ToolId.REMOVE_PDF_PAGES -> {
            OutlinedTextField(
                value = text1,
                onValueChange = onText1,
                label = { Text(tr(lang, "أرقام الصفحات للحذف (مثال: 2, 4-6)", "Pages to remove (e.g. 2, 4-6)")) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        ToolId.COMPRESS_PDF -> {
            Text(tr(lang, "جودة الضغط: $intParam%", "Compression Quality: $intParam%"), fontWeight = FontWeight.SemiBold)
            Slider(value = intParam.toFloat().coerceIn(20f, 90f), onValueChange = { onIntParam(it.toInt()) }, valueRange = 20f..90f)
        }

        ToolId.CROP_PDF -> {
            Text(tr(lang, "نسبة قص الهوامش: ${floatParam.toInt()}%", "Margin Crop: ${floatParam.toInt()}%"), fontWeight = FontWeight.SemiBold)
            Slider(value = floatParam.coerceIn(2f, 30f), onValueChange = onFloatParam, valueRange = 2f..30f)
        }

        ToolId.CUT_PDF -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (boolParam) tr(lang, "قص أفقي (أعلى / أسفل)", "Cut Horizontally (Top / Bottom)")
                    else tr(lang, "قص عمودي (يمين / يسار)", "Cut Vertically (Left / Right)")
                )
                Switch(checked = boolParam, onCheckedChange = onBoolParam)
            }
        }

        ToolId.RESIZE_PDF -> {
            Text(tr(lang, "مقاس الصفحة المطلوب", "Target Page Size"), fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("A4", "LETTER", "LEGAL", "A3", "A5").forEach { sz ->
                    FilterChip(selected = text1 == sz || (text1.isEmpty() && sz == "A4"), onClick = { onText1(sz) }, label = { Text(sz) })
                }
            }
        }

        ToolId.WATERMARK_PDF -> {
            OutlinedTextField(
                value = text1,
                onValueChange = onText1,
                label = { Text(tr(lang, "نص العلامة المائية (عربي أو إنجليزي)", "Watermark Text (Arabic or English)")) },
                placeholder = { Text(tr(lang, "سري للغاية / CONFIDENTIAL", "CONFIDENTIAL")) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Text(tr(lang, "الشفافية: ${(floatParam * 100).toInt()}%", "Opacity: ${(floatParam * 100).toInt()}%"), fontWeight = FontWeight.SemiBold)
            Slider(value = floatParam.coerceIn(0.1f, 0.85f), onValueChange = onFloatParam, valueRange = 0.1f..0.85f)
        }

        ToolId.PROTECT_PDF -> {
            OutlinedTextField(value = text1, onValueChange = onText1, label = { Text(tr(lang, "كلمة مرور الفتح (مطلوبة)", "Open Password (required)")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = text2, onValueChange = onText2, label = { Text(tr(lang, "كلمة مرور المالك (اختيارية)", "Owner Password (optional)")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }

        ToolId.UNLOCK_PDF -> {
            OutlinedTextField(value = text1, onValueChange = onText1, label = { Text(tr(lang, "كلمة المرور الحالية", "Current PDF Password")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }

        ToolId.REPLACE_PDF_TEXT -> {
            OutlinedTextField(value = text1, onValueChange = onText1, label = { Text(tr(lang, "النص المراد البحث عنه", "Find Text")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = text2, onValueChange = onText2, label = { Text(tr(lang, "الاستبدال بـ", "Replace With")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }

        ToolId.EDIT_SCANNED_PDF_TEXT -> {
            OutlinedTextField(
                value = text1,
                onValueChange = onText1,
                label = { Text(tr(lang, "النص المستخرج بالـ OCR (عدّله ثم اضغط تشغيل)", "OCR Extracted Text (edit freely, then click Run)")) },
                minLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
        }

        ToolId.PDF_REDACTION -> {
            OutlinedTextField(
                value = text1,
                onValueChange = onText1,
                label = { Text(tr(lang, "الكلمات الحساسة للطمس البصري (مفصولة بفاصلة)", "Sensitive Words to Visually Redact (comma-separated)")) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }

        ToolId.MAKE_PDF_FILLABLE -> {
            OutlinedTextField(
                value = text1,
                onValueChange = onText1,
                label = { Text(tr(lang, "أسماء الحقول التفاعلية (مفصولة بفاصلة)", "Interactive Field Names (comma-separated)")) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        ToolId.PDF_FORM_FILLER -> {
            OutlinedTextField(
                value = text1,
                onValueChange = onText1,
                label = { Text(tr(lang, "قيم الحقول (تُكتشف تلقائياً عند اختيار PDF أو اكتب: الحقل=القيمة)", "Form Fields (auto-detected on PDF select, or Field=Value per line)")) },
                minLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
        }

        ToolId.METADATA_EDITOR -> {
            OutlinedTextField(value = text1, onValueChange = onText1, label = { Text(tr(lang, "العنوان (Title)", "Title")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = text2, onValueChange = onText2, label = { Text(tr(lang, "المؤلف (Author)", "Author")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = text3, onValueChange = onText3, label = { Text(tr(lang, "الموضوع (Subject)", "Subject")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = text4, onValueChange = onText4, label = { Text(tr(lang, "الكلمات المفتاحية (Keywords)", "Keywords")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }

        ToolId.AI_SUMMARIZER -> {
            Text(tr(lang, "عدد جمل الملخص: $intParam", "Summary Length: $intParam sentences"), fontWeight = FontWeight.SemiBold)
            Slider(value = intParam.toFloat().coerceIn(2f, 12f), onValueChange = { onIntParam(it.toInt()) }, valueRange = 2f..12f)
        }

        ToolId.PDF_TRANSLATION, ToolId.IMAGE_TRANSLATION, ToolId.TRANSLATE_SCANNED_PDF -> {
            Text(tr(lang, "اللغة المستهدفة", "Target Language"), fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("AR" to "العربية", "EN" to "English", "FR" to "Français", "ES" to "Español", "DE" to "Deutsch", "TR" to "Türkçe").forEach { (code, name) ->
                    FilterChip(selected = text1 == code || (text1.isEmpty() && code == "AR"), onClick = { onText1(code) }, label = { Text(name) })
                }
            }
            OutlinedTextField(
                value = text2,
                onValueChange = onText2,
                label = { Text(tr(lang, "قاموس مخصص إضافي (اختياري: كلمة=ترجمة)", "Extra Custom Glossary (optional: word=translation)")) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }

        else -> {}
    }
}
