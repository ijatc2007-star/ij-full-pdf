package com.lightpdf.offline.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.lightpdf.offline.model.CanvasOverlayData
import com.lightpdf.offline.model.CanvasStroke
import com.lightpdf.offline.model.CanvasTextOverlay
import com.lightpdf.offline.ui.i18n.LocalAppLang
import com.lightpdf.offline.ui.i18n.tr

@Composable
fun InteractiveCanvasEditor(
    previewBitmap: Bitmap,
    pageIndex: Int,
    pageCount: Int,
    currentPageOverlay: CanvasOverlayData,
    isRemovalBrushMode: Boolean,
    defaultEraserMode: Boolean,
    onPageChange: (Int) -> Unit,
    onPageOverlayChanged: (Int, CanvasOverlayData) -> Unit
) {
    val lang = LocalAppLang.current
    var currentPoints by remember(pageIndex) { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    var mode by remember {
        mutableStateOf(
            when {
                isRemovalBrushMode -> "MASK"
                defaultEraserMode -> "ERASER"
                else -> "DRAW"
            }
        )
    }
    var selectedColor by remember {
        mutableStateOf(if (isRemovalBrushMode) Color(0x99FF2D55) else Color(0xFF1A4FFF))
    }
    var brushNorm by remember { mutableFloatStateOf(if (isRemovalBrushMode) 0.035f else 0.012f) }
    var textDraft by remember { mutableStateOf(tr(lang, "نص جديد", "New Text")) }
    var fontSizeSp by remember { mutableFloatStateOf(18f) }

    val strokes = currentPageOverlay.strokes
    val texts = currentPageOverlay.texts

    Column(modifier = Modifier.fillMaxWidth()) {
        if (pageCount > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { if (pageIndex > 0) onPageChange(pageIndex - 1) },
                    enabled = pageIndex > 0
                ) { Text(tr(lang, "الصفحة السابقة", "Prev Page")) }
                Text("${pageIndex + 1} / $pageCount", fontWeight = FontWeight.SemiBold)
                OutlinedButton(
                    onClick = { if (pageIndex + 1 < pageCount) onPageChange(pageIndex + 1) },
                    enabled = pageIndex + 1 < pageCount
                ) { Text(tr(lang, "الصفحة التالية", "Next Page")) }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isRemovalBrushMode) {
                FilterChip(
                    selected = mode == "MASK",
                    onClick = { mode = "MASK" },
                    label = { Text(tr(lang, "فرشاة الإزالة", "Removal Brush")) }
                )
            } else {
                FilterChip(
                    selected = mode == "DRAW",
                    onClick = { mode = "DRAW" },
                    label = { Text(tr(lang, "رسم / توقيع", "Draw / Sign")) }
                )
                FilterChip(
                    selected = mode == "TEXT",
                    onClick = { mode = "TEXT" },
                    label = { Text(tr(lang, "إضافة نص", "Add Text")) }
                )
                FilterChip(
                    selected = mode == "ERASER",
                    onClick = { mode = "ERASER" },
                    label = { Text(tr(lang, "ممحاة بيضاء", "White Eraser")) }
                )
            }
        }

        if (mode == "TEXT") {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = textDraft,
                onValueChange = { textDraft = it },
                label = { Text(tr(lang, "اكتب النص ثم انقر على الصفحة لوضعه", "Type text then tap anywhere on page")) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr(lang, "حجم الخط: ${fontSizeSp.toInt()}", "Font: ${fontSizeSp.toInt()}"), style = MaterialTheme.typography.labelSmall)
                Slider(value = fontSizeSp, onValueChange = { fontSizeSp = it }, valueRange = 10f..40f, modifier = Modifier.weight(1f))
            }
        } else {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isRemovalBrushMode && mode != "ERASER") {
                    val palette = listOf(Color(0xFF0F172A), Color(0xFF1A4FFF), Color(0xFFE11D48), Color(0xFF10B981), Color(0x99FACC15))
                    palette.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (selectedColor == c) 3.dp else 1.dp,
                                    color = if (selectedColor == c) MaterialTheme.colorScheme.primary else Color.LightGray,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = c }
                        )
                    }
                }
                Text(tr(lang, "الحجم", "Size"), style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = brushNorm,
                    onValueChange = { brushNorm = it },
                    valueRange = 0.006f..0.06f,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val aspect = (previewBitmap.width.toFloat() / maxOf(1, previewBitmap.height)).coerceIn(0.55f, 1.8f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .clip(RoundedCornerShape(12.dp))
                .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                .onSizeChanged { canvasSize = it }
                .pointerInput(pageIndex, mode, selectedColor, brushNorm, textDraft, fontSizeSp, currentPageOverlay) {
                    if (mode == "TEXT") {
                        detectTapGestures { offset ->
                            if (textDraft.isNotBlank() && canvasSize.width > 0 && canvasSize.height > 0) {
                                val updated = currentPageOverlay.copy(
                                    pageIndex = pageIndex,
                                    texts = currentPageOverlay.texts + CanvasTextOverlay(
                                        text = textDraft,
                                        xNorm = (offset.x / canvasSize.width).coerceIn(0.02f, 0.92f),
                                        yNorm = (offset.y / canvasSize.height).coerceIn(0.06f, 0.96f),
                                        colorArgb = selectedColor.toArgb(),
                                        fontSizeSp = fontSizeSp,
                                        fillBackground = true
                                    )
                                )
                                onPageOverlayChanged(pageIndex, updated)
                            }
                        }
                    } else {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val xn = (offset.x / maxOf(1, canvasSize.width)).coerceIn(0f, 1f)
                                val yn = (offset.y / maxOf(1, canvasSize.height)).coerceIn(0f, 1f)
                                currentPoints = listOf(xn to yn)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val xn = (change.position.x / maxOf(1, canvasSize.width)).coerceIn(0f, 1f)
                                val yn = (change.position.y / maxOf(1, canvasSize.height)).coerceIn(0f, 1f)
                                currentPoints = currentPoints + (xn to yn)
                            },
                            onDragEnd = {
                                if (currentPoints.isNotEmpty()) {
                                    val newStroke = CanvasStroke(
                                        points = currentPoints,
                                        colorArgb = if (mode == "ERASER") Color.White.toArgb() else selectedColor.toArgb(),
                                        strokeWidthNorm = brushNorm,
                                        isEraser = mode == "ERASER"
                                    )
                                    val updated = currentPageOverlay.copy(
                                        pageIndex = pageIndex,
                                        strokes = currentPageOverlay.strokes + newStroke
                                    )
                                    currentPoints = emptyList()
                                    onPageOverlayChanged(pageIndex, updated)
                                }
                            }
                        )
                    }
                }
        ) {
            Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = "Document Canvas Preview",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val allStrokes = strokes + if (currentPoints.isNotEmpty()) {
                    listOf(
                        CanvasStroke(
                            points = currentPoints,
                            colorArgb = if (mode == "ERASER") Color.White.toArgb() else selectedColor.toArgb(),
                            strokeWidthNorm = brushNorm,
                            isEraser = mode == "ERASER"
                        )
                    )
                } else emptyList()

                for (st in allStrokes) {
                    if (st.points.isEmpty()) continue
                    val p = Path()
                    st.points.forEachIndexed { idx, (xn, yn) ->
                        val x = xn * size.width
                        val y = yn * size.height
                        if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                    }
                    drawPath(
                        path = p,
                        color = Color(st.colorArgb),
                        style = Stroke(
                            width = maxOf(4f, st.strokeWidthNorm * size.width),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                // Draw ACTUAL live text preview (Arabic + English!) right on canvas
                if (texts.isNotEmpty()) {
                    drawIntoCanvas { canvas ->
                        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
                        val bounds = Rect()
                        for (txt in texts) {
                            textPaint.color = txt.colorArgb
                            textPaint.textSize = (txt.fontSizeSp / 380f) * size.width
                            val x = txt.xNorm * size.width
                            val y = txt.yNorm * size.height
                            if (txt.fillBackground) {
                                textPaint.getTextBounds(txt.text, 0, txt.text.length, bounds)
                                bgPaint.color = txt.backgroundArgb
                                canvas.nativeCanvas.drawRect(
                                    x + bounds.left - 6f,
                                    y + bounds.top - 6f,
                                    x + bounds.right + 10f,
                                    y + bounds.bottom + 6f,
                                    bgPaint
                                )
                            }
                            canvas.nativeCanvas.drawText(txt.text, x, y, textPaint)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val updated = if (mode == "TEXT" && texts.isNotEmpty()) {
                        currentPageOverlay.copy(texts = texts.dropLast(1))
                    } else if (strokes.isNotEmpty()) {
                        currentPageOverlay.copy(strokes = strokes.dropLast(1))
                    } else currentPageOverlay
                    onPageOverlayChanged(pageIndex, updated)
                }
            ) { Text(tr(lang, "تراجع", "Undo")) }
            OutlinedButton(
                onClick = {
                    onPageOverlayChanged(pageIndex, CanvasOverlayData(pageIndex = pageIndex))
                }
            ) { Text(tr(lang, "مسح الصفحة", "Clear Page")) }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = tr(lang, "${strokes.size} رسم • ${texts.size} نص", "${strokes.size} strokes • ${texts.size} text"),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
        }
    }
}
