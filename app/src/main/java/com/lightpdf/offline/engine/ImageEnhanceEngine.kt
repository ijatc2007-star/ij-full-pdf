package com.lightpdf.offline.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import com.lightpdf.offline.model.CanvasOverlayData
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

object ImageEnhanceEngine {

    fun decodeBitmapSafe(file: File, maxDim: Int = 2200): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = android.graphics.ImageDecoder.createSource(file)
                val decoded = android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxDim || h > maxDim) {
                        val ratio = min(maxDim.toFloat() / max(1, w), maxDim.toFloat() / max(1, h))
                        decoder.setTargetSize(max(1, (w * ratio).toInt()), max(1, (h * ratio).toInt()))
                    }
                }
                return if (decoded.config == Bitmap.Config.ARGB_8888 && decoded.isMutable) {
                    decoded
                } else {
                    decoded.copy(Bitmap.Config.ARGB_8888, true).also { decoded.recycle() }
                }
            } catch (_: Exception) {
                // Fall back to BitmapFactory below
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeFile(file.absolutePath, opts)
            ?: throw IllegalArgumentException("Could not decode image: ${file.name}")
        return if (bmp.config == Bitmap.Config.ARGB_8888 && bmp.isMutable) bmp
        else bmp.copy(Bitmap.Config.ARGB_8888, true).also { bmp.recycle() }
    }

    fun saveBitmap(bitmap: Bitmap, output: File, format: String, quality: Int = 92): File {
        val compressFmt = when (format.lowercase()) {
            "png" -> Bitmap.CompressFormat.PNG
            "webp" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            else -> Bitmap.CompressFormat.JPEG
        }
        FileOutputStream(output).use { fos ->
            bitmap.compress(compressFmt, quality.coerceIn(50, 100), fos)
        }
        return output
    }

    /**
     * Adaptive scan enhancement: boosts contrast, whitens light paper, darkens ink.
     */
    fun enhanceScan(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val lum = (0.299f * r + 0.587f * g + 0.114f * b)
            val stretched = ((lum - 45f) * 1.38f + 15f).coerceIn(0f, 255f)
            val nr = if (stretched > 215f) 255 else ((r - 35) * 1.32f + 10f).toInt().coerceIn(0, 255)
            val ng = if (stretched > 215f) 255 else ((g - 35) * 1.32f + 10f).toInt().coerceIn(0, 255)
            val nb = if (stretched > 215f) 255 else ((b - 35) * 1.32f + 10f).toInt().coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Clean up scanned PDF: removes light gray background speckles and bleed-through.
     */
    fun cleanUpScan(src: Bitmap): Bitmap {
        val shadowFree = removeShadow(src)
        val w = shadowFree.width
        val h = shadowFree.height
        val pixels = IntArray(w * h)
        shadowFree.getPixels(pixels, 0, w, 0, 0, w, h)
        shadowFree.recycle()

        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val lum = (r * 77 + g * 150 + b * 29) shr 8
            pixels[i] = if (lum > 200) {
                Color.WHITE
            } else if (lum < 70) {
                Color.rgb(18, 22, 28)
            } else {
                val factor = ((lum - 70) / 130f)
                val v = (24 + factor * 231).toInt().coerceIn(0, 255)
                Color.rgb(v, v, v)
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Illumination normalization: divides image by heavily downscaled background estimate
     * to genuinely remove camera shadows and uneven lighting.
     */
    fun removeShadow(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val bgW = max(8, w / 28)
        val bgH = max(8, h / 28)
        val tiny = Bitmap.createScaledBitmap(src, bgW, bgH, true)
        val bgEstimate = Bitmap.createScaledBitmap(tiny, w, h, true)
        tiny.recycle()

        val srcPx = IntArray(w * h)
        val bgPx = IntArray(w * h)
        src.getPixels(srcPx, 0, w, 0, 0, w, h)
        bgEstimate.getPixels(bgPx, 0, w, 0, 0, w, h)
        bgEstimate.recycle()

        for (i in srcPx.indices) {
            val sc = srcPx[i]
            val bc = bgPx[i]
            val sr = (sc shr 16) and 0xFF
            val sg = (sc shr 8) and 0xFF
            val sb = sc and 0xFF
            val br = max(40, (bc shr 16) and 0xFF)
            val bg = max(40, (bc shr 8) and 0xFF)
            val bb = max(40, bc and 0xFF)
            val nr = min(255, (sr * 250) / br)
            val ng = min(255, (sg * 250) / bg)
            val nb = min(255, (sb * 250) / bb)
            srcPx[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(srcPx, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Auto-crop scanned borders by finding non-white content bounding box with safety padding.
     */
    fun autoCropBitmap(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = 0
        var maxY = 0
        val step = max(1, min(w, h) / 400)

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val c = pixels[y * w + x]
                val lum = (((c shr 16) and 0xFF) + ((c shr 8) and 0xFF) + (c and 0xFF)) / 3
                if (lum < 225 && lum > 18) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
                x += step
            }
            y += step
        }

        if (maxX <= minX + 40 || maxY <= minY + 40) {
            return src.copy(Bitmap.Config.ARGB_8888, false)
        }
        val pad = max(16, min(w, h) / 40)
        val left = (minX - pad).coerceAtLeast(0)
        val top = (minY - pad).coerceAtLeast(0)
        val right = (maxX + pad).coerceAtMost(w)
        val bottom = (maxY + pad).coerceAtMost(h)
        return Bitmap.createBitmap(src, left, top, right - left, bottom - top)
    }

    /**
     * Projection-profile deskew: tests angles in [-7..+7] degrees and picks sharpest text row variance.
     */
    fun deskewBitmap(src: Bitmap): Pair<Bitmap, Float> {
        val sampleW = min(320, src.width)
        val sampleH = max(60, (src.height * sampleW) / max(1, src.width))
        val small = Bitmap.createScaledBitmap(src, sampleW, sampleH, true)

        var bestAngle = 0f
        var bestScore = -1.0
        val angles = listOf(-7f, -5f, -3.5f, -2f, -1f, 0f, 1f, 2f, 3.5f, 5f, 7f)
        for (angle in angles) {
            val rotated = rotateBitmap(small, angle)
            val score = horizontalProjectionVariance(rotated)
            rotated.recycle()
            if (score > bestScore) {
                bestScore = score
                bestAngle = angle
            }
        }
        small.recycle()

        val result = if (abs(bestAngle) < 0.5f) {
            src.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            rotateBitmap(src, bestAngle)
        }
        return result to bestAngle
    }

    private fun horizontalProjectionVariance(bmp: Bitmap): Double {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val rowCounts = DoubleArray(h)
        var sum = 0.0
        for (y in 0 until h) {
            var dark = 0
            val rowOff = y * w
            for (x in 0 until w) {
                val c = px[rowOff + x]
                val lum = (((c shr 16) and 0xFF) + ((c shr 8) and 0xFF) + (c and 0xFF)) / 3
                if (lum < 160) dark++
            }
            rowCounts[y] = dark.toDouble()
            sum += dark
        }
        val mean = sum / max(1, h)
        var variance = 0.0
        for (v in rowCounts) {
            val d = v - mean
            variance += d * d
        }
        return variance / max(1, h)
    }

    fun rotateBitmap(src: Bitmap, degrees: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val matrix = Matrix().apply {
            postRotate(degrees, src.width / 2f, src.height / 2f)
        }
        canvas.drawBitmap(src, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /**
     * Enhances handwritten notes: boosts ink contrast and whitens notebook paper/lines.
     */
    fun enhanceHandwrittenNotes(src: Bitmap): Bitmap {
        val shadowFree = removeShadow(src)
        val w = shadowFree.width
        val h = shadowFree.height
        val px = IntArray(w * h)
        shadowFree.getPixels(px, 0, w, 0, 0, w, h)
        shadowFree.recycle()

        val hsv = FloatArray(3)
        for (i in px.indices) {
            val c = px[i]
            Color.colorToHSV(c, hsv)
            if (hsv[2] > 0.80f && hsv[1] < 0.18f) {
                px[i] = Color.WHITE
            } else {
                hsv[1] = min(1f, hsv[1] * 1.45f)
                hsv[2] = max(0f, hsv[2] * 0.82f)
                px[i] = Color.HSVToColor(hsv)
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(px, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Strips colored pen/pencil handwriting (blue, red, green, purple ink) while preserving black printed text.
     */
    fun removeHandwriting(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)

        val hsv = FloatArray(3)
        for (i in px.indices) {
            val c = px[i]
            Color.colorToHSV(c, hsv)
            val sat = hsv[1]
            val value = hsv[2]
            // Colored ink (high saturation) or faint pencil marks (medium gray) -> replace with white
            if (sat > 0.22f && value > 0.15f) {
                px[i] = Color.WHITE
            } else if (value in 0.55f..0.88f && sat < 0.18f) {
                px[i] = Color.WHITE
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(px, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Removes light/semi-transparent watermarks (gray/pastel overlays) while retaining dark text.
     */
    fun removeLightWatermark(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val hsv = FloatArray(3)
        for (i in px.indices) {
            val c = px[i]
            Color.colorToHSV(c, hsv)
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val lum = (r * 77 + g * 150 + b * 29) shr 8
            // Light gray or light translucent colored watermark
            if (lum > 165 || (hsv[1] > 0.18f && hsv[2] > 0.60f)) {
                px[i] = Color.WHITE
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(px, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Multi-pass boundary-diffusion inpainting for marked strokes (AI Watermark/Logo/Sticker/Text Remover).
     */
    fun inpaintOverlayStrokes(src: Bitmap, overlay: CanvasOverlayData): Bitmap {
        if (overlay.strokes.isEmpty()) {
            return removeLightWatermark(src)
        }
        val w = src.width
        val h = src.height
        val maskBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val maskCanvas = Canvas(maskBmp)
        maskCanvas.drawColor(Color.BLACK)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (stroke in overlay.strokes) {
            if (stroke.points.isEmpty()) continue
            paint.strokeWidth = max(12f, stroke.strokeWidthNorm * w * 1.4f)
            val path = Path()
            stroke.points.forEachIndexed { idx, (xn, yn) ->
                val x = xn * w
                val y = yn * h
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            maskCanvas.drawPath(path, paint)
        }

        val pixels = IntArray(w * h)
        val maskPx = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        maskBmp.getPixels(maskPx, 0, w, 0, 0, w, h)
        maskBmp.recycle()

        val isMasked = BooleanArray(w * h) { (maskPx[it] and 0xFF) > 128 }
        val known = BooleanArray(w * h) { !isMasked[it] }

        // Iterative inward diffusion from unmasked boundary pixels
        val nextPixels = pixels.copyOf()
        val nextKnown = known.copyOf()
        for (pass in 0 until 65) {
            var remaining = 0
            for (y in 1 until h - 1) {
                val row = y * w
                for (x in 1 until w - 1) {
                    val idx = row + x
                    if (!known[idx]) {
                        var sr = 0
                        var sg = 0
                        var sb = 0
                        var count = 0
                        val neighbors = intArrayOf(idx - 1, idx + 1, idx - w, idx + w, idx - w - 1, idx + w + 1)
                        for (n in neighbors) {
                            if (known[n]) {
                                val nc = pixels[n]
                                sr += (nc shr 16) and 0xFF
                                sg += (nc shr 8) and 0xFF
                                sb += nc and 0xFF
                                count++
                            }
                        }
                        if (count > 0) {
                            nextPixels[idx] = (0xFF shl 24) or ((sr / count) shl 16) or ((sg / count) shl 8) or (sb / count)
                            nextKnown[idx] = true
                        } else {
                            remaining++
                        }
                    }
                }
            }
            System.arraycopy(nextPixels, 0, pixels, 0, pixels.size)
            System.arraycopy(nextKnown, 0, known, 0, known.size)
            if (remaining == 0) break
        }

        // 2-pass smooth inside masked region
        for (smooth in 0 until 2) {
            System.arraycopy(pixels, 0, nextPixels, 0, pixels.size)
            for (y in 1 until h - 1) {
                val row = y * w
                for (x in 1 until w - 1) {
                    val idx = row + x
                    if (isMasked[idx]) {
                        var sr = 0
                        var sg = 0
                        var sb = 0
                        val n4 = intArrayOf(idx, idx - 1, idx + 1, idx - w, idx + w)
                        for (n in n4) {
                            val nc = pixels[n]
                            sr += (nc shr 16) and 0xFF
                            sg += (nc shr 8) and 0xFF
                            sb += nc and 0xFF
                        }
                        nextPixels[idx] = (0xFF shl 24) or ((sr / 5) shl 16) or ((sg / 5) shl 8) or (sb / 5)
                    }
                }
            }
            System.arraycopy(nextPixels, 0, pixels, 0, pixels.size)
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Renders drawn strokes, eraser strokes, and text overlays onto a Bitmap (Edit PDF, Sign PDF, Annotate, Image Text Editor).
     */
    fun applyCanvasOverlayToBitmap(src: Bitmap, overlay: CanvasOverlayData): Bitmap {
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (stroke in overlay.strokes) {
            if (stroke.points.isEmpty()) continue
            strokePaint.color = if (stroke.isEraser) Color.WHITE else stroke.colorArgb
            strokePaint.strokeWidth = max(4f, stroke.strokeWidthNorm * w)
            val path = Path()
            stroke.points.forEachIndexed { idx, (xn, yn) ->
                val x = xn * w
                val y = yn * h
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            canvas.drawPath(path, strokePaint)
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        for (item in overlay.texts) {
            textPaint.color = item.colorArgb
            textPaint.textSize = (item.fontSizeSp / 380f) * w
            val x = item.xNorm * w
            val y = item.yNorm * h
            if (item.fillBackground) {
                val bounds = Rect()
                textPaint.getTextBounds(item.text, 0, item.text.length, bounds)
                bgPaint.color = item.backgroundArgb
                canvas.drawRect(
                    x + bounds.left - 8f,
                    y + bounds.top - 8f,
                    x + bounds.right + 12f,
                    y + bounds.bottom + 8f,
                    bgPaint
                )
            }
            canvas.drawText(item.text, x, y, textPaint)
        }
        return out
    }

    /**
     * Makes a clean digital PDF page look realistically scanned (subtle tilt, warm tint, paper grain).
     */
    fun applyScannedLook(src: Bitmap, seed: Int): Bitmap {
        val rng = Random(seed)
        val tilt = (rng.nextFloat() - 0.5f) * 2.4f
        val rotated = rotateBitmap(src, tilt)
        val out = Bitmap.createBitmap(rotated.width, rotated.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = ColorMatrix(
            floatArrayOf(
                0.97f, 0f, 0f, 0f, -4f,
                0f, 0.96f, 0f, 0f, -5f,
                0f, 0f, 0.92f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        canvas.drawBitmap(rotated, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(cm) })
        rotated.recycle()

        // Add subtle paper grain
        val w = out.width
        val h = out.height
        val px = IntArray(w * h)
        out.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices step 2) {
            val noise = rng.nextInt(-8, 9)
            val c = px[i]
            val r = (((c shr 16) and 0xFF) + noise).coerceIn(0, 255)
            val g = (((c shr 8) and 0xFF) + noise).coerceIn(0, 255)
            val b = ((c and 0xFF) + noise).coerceIn(0, 255)
            px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        out.setPixels(px, 0, w, 0, 0, w, h)
        return out
    }
}
