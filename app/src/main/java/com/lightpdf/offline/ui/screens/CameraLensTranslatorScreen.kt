package com.lightpdf.offline.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lightpdf.offline.engine.FileStorageHelper
import com.lightpdf.offline.engine.OcrEngine
import com.lightpdf.offline.engine.OcrLanguage
import com.lightpdf.offline.engine.OfflineArabicTranslator
import com.lightpdf.offline.engine.PdfCoreEngine
import com.lightpdf.offline.ui.i18n.LocalAppLang
import com.lightpdf.offline.ui.i18n.tr
import com.lightpdf.offline.ui.theme.BrandBlue
import com.lightpdf.offline.ui.theme.BrandEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.min

data class TranslatedLensBlock(
    val original: String,
    val translated: String,
    val leftNorm: Float,
    val topNorm: Float,
    val rightNorm: Float,
    val bottomNorm: Float
)

// Viewfinder region normalized within camera preview (central document window)
private const val ROI_LEFT = 0.06f
private const val ROI_TOP = 0.16f
private const val ROI_RIGHT = 0.94f
private const val ROI_BOTTOM = 0.66f

@Composable
fun CameraLensTranslatorScreen(
    onBack: () -> Unit,
    onPreviewPdf: (File) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lang = LocalAppLang.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var ocrLang by remember { mutableStateOf(OcrLanguage.ENGLISH) }
    var targetLang by remember { mutableStateOf("AR") }
    var isFrozen by remember { mutableStateOf(false) }
    var frozenBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isTorchOn by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    var translatedBlocks by remember { mutableStateOf<List<TranslatedLensBlock>>(emptyList()) }
    var isProcessingFrame by remember { mutableStateOf(false) }
    var usedNeuralPack by remember { mutableStateOf(false) }
    var isArabicPackReady by remember { mutableStateOf(false) }
    var isDownloadingPack by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isArabicPackReady = OfflineArabicTranslator.isArabicEnglishReady()
    }

    // Keep latest mutable refs accessible inside CameraX analyzer thread
    val currentOcrLang by rememberUpdatedState(ocrLang)
    val currentTargetLang by rememberUpdatedState(targetLang)
    val currentIsFrozen by rememberUpdatedState(isFrozen)

    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val busyFlag = remember { AtomicBoolean(false) }
    val lastAnalyzeMs = remember { AtomicLong(0L) }
    val captureFreezeRequested = remember { AtomicBoolean(false) }

    // Maintain a single reusable Tesseract session for current OCR language
    val sessionLock = remember { Any() }
    var liveSession by remember { mutableStateOf<OcrEngine.LiveOcrSession?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            analyzerExecutor.shutdownNow()
            synchronized(sessionLock) {
                liveSession?.close()
                liveSession = null
            }
            frozenBitmap?.recycle()
        }
    }

    fun getOrCreateSession(desired: OcrLanguage): OcrEngine.LiveOcrSession {
        synchronized(sessionLock) {
            val cur = liveSession
            if (cur != null && cur.language == desired) return cur
            cur?.close()
            val created = OcrEngine.LiveOcrSession(context, desired)
            liveSession = created
            return created
        }
    }

    fun rotateAndCropRoi(proxy: ImageProxy): Pair<Bitmap, Bitmap> {
        val raw = proxy.toBitmap()
        val rot = proxy.imageInfo.rotationDegrees
        val oriented = if (rot != 0) {
            val m = Matrix().apply { postRotate(rot.toFloat()) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true).also {
                if (it !== raw) raw.recycle()
            }
        } else raw

        val left = (oriented.width * ROI_LEFT).toInt().coerceIn(0, max(0, oriented.width - 10))
        val top = (oriented.height * ROI_TOP).toInt().coerceIn(0, max(0, oriented.height - 10))
        val width = (oriented.width * (ROI_RIGHT - ROI_LEFT)).toInt().coerceIn(10, oriented.width - left)
        val height = (oriented.height * (ROI_BOTTOM - ROI_TOP)).toInt().coerceIn(10, oriented.height - top)
        val cropped = Bitmap.createBitmap(oriented, left, top, width, height)
        return oriented to cropped
    }

    if (!hasPermission) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B1120))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(48.dp))
                    Text(
                        text = tr(lang, "إذن الكاميرا للترجمة المباشرة", "Camera Permission Needed"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = tr(
                            lang,
                            "امنح التطبيق إذن الكاميرا لتوجيه العدسة نحو أي نص وترجمته فوراً أوفلاين.",
                            "Allow camera access to point the lens at any printed text and translate it live offline."
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onBack) { Text(tr(lang, "رجوع", "Back")) }
                        Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                            Text(tr(lang, "السماح بالكاميرا", "Allow Camera"))
                        }
                    }
                }
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Live CameraX Preview OR Frozen Frame
        if (isFrozen && frozenBitmap != null) {
            Image(
                bitmap = frozenBitmap!!.asImageBitmap(),
                contentDescription = "Frozen Lens Frame",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                    providerFuture.addListener({
                        try {
                            val cameraProvider = providerFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()

                            analysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                                val wantFreeze = captureFreezeRequested.getAndSet(false)
                                val now = System.currentTimeMillis()
                                val shouldProcess = wantFreeze || (!currentIsFrozen && (now - lastAnalyzeMs.get()) >= 1150L)

                                if (!shouldProcess || !busyFlag.compareAndSet(false, true)) {
                                    imageProxy.close()
                                    return@setAnalyzer
                                }

                                var fullBmp: Bitmap? = null
                                var roiBmp: Bitmap? = null
                                try {
                                    lastAnalyzeMs.set(now)
                                    scope.launch(Dispatchers.Main) { isProcessingFrame = true }

                                    val pair = rotateAndCropRoi(imageProxy)
                                    fullBmp = pair.first
                                    roiBmp = pair.second

                                    val session = getOrCreateSession(currentOcrLang)
                                    val ocrLines = session.recognizeLines(roiBmp)

                                    val translatedPair = if (ocrLines.isNotEmpty()) {
                                        runBlocking {
                                            OfflineArabicTranslator.translateLinesOfflineBatch(
                                                context = context,
                                                lines = ocrLines.map { it.text },
                                                targetLangCode = currentTargetLang
                                            )
                                        }
                                    } else {
                                        emptyList<String>() to usedNeuralPack
                                    }

                                    val blocks = ocrLines.mapIndexed { idx, line ->
                                        TranslatedLensBlock(
                                            original = line.text,
                                            translated = translatedPair.first.getOrElse(idx) { line.text },
                                            leftNorm = line.leftNorm,
                                            topNorm = line.topNorm,
                                            rightNorm = line.rightNorm,
                                            bottomNorm = line.bottomNorm
                                        )
                                    }

                                    val keepFrozenBmp = if (wantFreeze) fullBmp.copy(Bitmap.Config.ARGB_8888, false) else null

                                    scope.launch(Dispatchers.Main) {
                                        translatedBlocks = blocks
                                        usedNeuralPack = translatedPair.second
                                        isProcessingFrame = false
                                        if (keepFrozenBmp != null) {
                                            frozenBitmap?.recycle()
                                            frozenBitmap = keepFrozenBmp
                                            isFrozen = true
                                        }
                                    }
                                } catch (_: Exception) {
                                    scope.launch(Dispatchers.Main) { isProcessingFrame = false }
                                } finally {
                                    roiBmp?.recycle()
                                    fullBmp?.recycle()
                                    imageProxy.close()
                                    busyFlag.set(false)
                                }
                            }

                            cameraProvider.unbindAll()
                            val cam = cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis
                            )
                            boundCamera = cam
                        } catch (e: Exception) {
                            Toast.makeText(ctx, "Camera error: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                }
            )
        }

        // 2. AR Lens Viewfinder + Real-Time Translated Floating Overlay Pills
        Canvas(modifier = Modifier.fillMaxSize()) {
            val roiL = size.width * ROI_LEFT
            val roiT = size.height * ROI_TOP
            val roiW = size.width * (ROI_RIGHT - ROI_LEFT)
            val roiH = size.height * (ROI_BOTTOM - ROI_TOP)

            // Dim outside the central focus frame
            val scrim = Color.Black.copy(alpha = 0.42f)
            drawRect(scrim, Offset(0f, 0f), Size(size.width, roiT))
            drawRect(scrim, Offset(0f, roiT + roiH), Size(size.width, size.height - (roiT + roiH)))
            drawRect(scrim, Offset(0f, roiT), Size(roiL, roiH))
            drawRect(scrim, Offset(roiL + roiW, roiT), Size(size.width - (roiL + roiW), roiH))

            // Glowing scanning border
            drawRoundRect(
                color = if (isFrozen) BrandEmerald else Color.White.copy(alpha = 0.85f),
                topLeft = Offset(roiL, roiT),
                size = Size(roiW, roiH),
                cornerRadius = CornerRadius(24f, 24f),
                style = Stroke(width = 4f)
            )

            // Draw translated AR pills directly over detected text line coordinates!
            if (translatedBlocks.isNotEmpty()) {
                drawIntoCanvas { canvas ->
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb(215, 15, 23, 42)
                        style = Paint.Style.FILL
                    }
                    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb(220, 56, 189, 248)
                        style = Paint.Style.STROKE
                        strokeWidth = 2f
                    }
                    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE
                        isFakeBoldText = true
                        textAlign = Paint.Align.CENTER
                    }

                    for (blk in translatedBlocks) {
                        val bx1 = roiL + blk.leftNorm * roiW
                        val by1 = roiT + blk.topNorm * roiH
                        val bx2 = roiL + blk.rightNorm * roiW
                        val by2 = roiT + blk.bottomNorm * roiH

                        val boxH = max(36f, by2 - by1)
                        val boxW = max(120f, bx2 - bx1)
                        textPaint.textSize = (boxH * 0.62f).coerceIn(22f, 44f)

                        // Auto-fit pill width to translated text so Arabic text never clips
                        val measuredW = textPaint.measureText(blk.translated) + 28f
                        val pillW = min(roiW - 12f, max(boxW, measuredW))
                        val cx = ((bx1 + bx2) / 2f).coerceIn(roiL + pillW / 2f + 6f, roiL + roiW - pillW / 2f - 6f)
                        val cy = ((by1 + by2) / 2f).coerceIn(roiT + boxH / 2f + 4f, roiT + roiH - boxH / 2f - 4f)

                        val rect = RectF(cx - pillW / 2f, cy - boxH / 2f - 4f, cx + pillW / 2f, cy + boxH / 2f + 4f)
                        canvas.nativeCanvas.drawRoundRect(rect, 12f, 12f, bgPaint)
                        canvas.nativeCanvas.drawRoundRect(rect, 12f, 12f, borderPaint)

                        val baseline = cy - (textPaint.descent() + textPaint.ascent()) / 2f
                        canvas.nativeCanvas.drawText(blk.translated, cx, baseline, textPaint)
                    }
                }
            }
        }

        // 3. Top Controls Bar (Back, Title, Language Chips, Torch)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.58f))
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column {
                        Text(
                            text = tr(lang, "عدسة الكاميرا للترجمة أوفلاين", "Offline Camera Lens Translator"),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = if (isProcessingFrame)
                                tr(lang, "جاري القراءة والترجمة...", "Scanning & translating...")
                            else if (isFrozen)
                                tr(lang, "اللقطة مجمدة — يمكنك النسخ أو الحفظ", "Frame frozen — copy or save below")
                            else
                                tr(lang, "وجّه العدسة نحو النص للترجمة المباشرة", "Point lens at text for instant translation"),
                            color = Color(0xFFBAE6FD),
                            fontSize = 11.sp
                        )
                    }
                }
                IconButton(
                    onClick = {
                        val next = !isTorchOn
                        isTorchOn = next
                        boundCamera?.cameraControl?.enableTorch(next)
                    }
                ) {
                    Icon(
                        imageVector = if (isTorchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = "Flash",
                        tint = if (isTorchOn) Color(0xFFFACC15) else Color.White
                    )
                }
            }

            // Source OCR Language & Target Translation Language chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(tr(lang, "قراءة:", "Read:"), color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                listOf(
                    OcrLanguage.ENGLISH to "EN",
                    OcrLanguage.ARABIC to "عربي",
                    OcrLanguage.ARABIC_ENGLISH to "عربي+EN"
                ).forEach { (opt, lbl) ->
                    FilterChip(
                        selected = ocrLang == opt,
                        onClick = { ocrLang = opt },
                        label = { Text(lbl, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandBlue,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White.copy(alpha = 0.15f),
                            labelColor = Color.White
                        )
                    )
                }
                Text("→", color = Color.White, fontWeight = FontWeight.Bold)
                listOf("AR" to "العربية", "EN" to "English", "FR" to "FR", "ES" to "ES", "DE" to "DE", "TR" to "TR").forEach { (code, lbl) ->
                    FilterChip(
                        selected = targetLang == code,
                        onClick = { targetLang = code },
                        label = { Text(lbl, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandEmerald,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White.copy(alpha = 0.15f),
                            labelColor = Color.White
                        )
                    )
                }
            }

            // Optional 1-tap download chip if neural offline Arabic pack isn't installed yet
            if (!isArabicPackReady) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(BrandBlue.copy(alpha = 0.85f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = tr(lang, "نزّل حزمة العربية أوفلاين (~30 MB) لترجمة كاملة", "Download Offline Arabic Pack (~30 MB) for full accuracy"),
                        color = Color.White,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(
                        enabled = !isDownloadingPack,
                        onClick = {
                            scope.launch {
                                isDownloadingPack = true
                                OfflineArabicTranslator.downloadArabicAndEnglishPack(requireWifi = false)
                                isArabicPackReady = OfflineArabicTranslator.isArabicEnglishReady()
                                isDownloadingPack = false
                            }
                        }
                    ) {
                        if (isDownloadingPack) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        } else {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr(lang, "تنزيل", "Get"), color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // 4. Bottom Live Results Card + Freeze/Resume, Copy & Save PDF Controls
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(10.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Action Buttons Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (isFrozen) {
                                isFrozen = false
                                frozenBitmap?.recycle()
                                frozenBitmap = null
                            } else {
                                captureFreezeRequested.set(true)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isFrozen) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (isFrozen) tr(lang, "متابعة الكاميرا", "Resume Live")
                            else tr(lang, "تجميد وترجمة", "Freeze & Read"),
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        enabled = translatedBlocks.isNotEmpty(),
                        onClick = {
                            val combined = translatedBlocks.joinToString("\n") { it.translated }
                            clipboard.setText(AnnotatedString(combined))
                            Toast.makeText(context, tr(lang, "تم نسخ الترجمة", "Translation copied"), Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                    }

                    OutlinedButton(
                        enabled = translatedBlocks.isNotEmpty(),
                        onClick = {
                            scope.launch {
                                val textBody = translatedBlocks.joinToString("\n\n") {
                                    "${it.translated}\n(${it.original})"
                                }
                                val out = withContext(Dispatchers.IO) {
                                    val f = FileStorageHelper.createOutputFile(context, "camera_translation_$targetLang", "pdf")
                                    PdfCoreEngine.createPdfFromText(textBody, f, title = "Camera Translation ($targetLang)")
                                }
                                Toast.makeText(context, tr(lang, "تم حفظ ملف PDF", "Saved PDF"), Toast.LENGTH_SHORT).show()
                                onPreviewPdf(out)
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Save PDF")
                    }
                }

                // Live Translated Text Preview Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp, max = 140.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    if (translatedBlocks.isEmpty()) {
                        Text(
                            text = tr(
                                lang,
                                "وجّه الإطار نحو نص إنجليزي أو عربي مطبوع — ستظهر الترجمة فوق النص مباشرة وهنا أوفلاين.",
                                "Aim the box at printed text — live offline translation will appear over the camera and here."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = translatedBlocks.joinToString("\n") { it.translated },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tr(lang, "النص الأصلي: ", "Original: ") + translatedBlocks.joinToString(" | ") { it.original },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
