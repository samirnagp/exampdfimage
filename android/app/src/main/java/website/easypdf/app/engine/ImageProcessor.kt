package website.easypdf.app.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import website.easypdf.app.data.AssetKind
import website.easypdf.app.data.CropBox
import website.easypdf.app.data.EditSettings
import website.easypdf.app.data.ExamId
import website.easypdf.app.data.FitMode
import website.easypdf.app.data.LimitStatus
import website.easypdf.app.data.ProcessedAsset
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

object ImageProcessor {

    /**
     * Safely decodes an image URI with EXIF orientation correction and bounded resolution
     * so large 50MP phone photos never cause OutOfMemoryError.
     */
    fun decodeOrientedBitmap(context: Context, uri: Uri, maxDim: Int = 2048): Bitmap? {
        val resolver = context.contentResolver

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while ((origW / sampleSize) > maxDim * 2 || (origH / sampleSize) > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return raw
        }

        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    }

    /**
     * Rotates the bitmap clockwise by a multiple of 90 degrees.
     */
    fun rotateBitmap(source: Bitmap, degrees: Int): Bitmap {
        val norm = ((degrees % 360) + 360) % 360
        if (norm == 0) return source
        val rm = Matrix().apply { postRotate(norm.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, rm, true)
    }

    /**
     * Computes a smart aspect-fitted crop box centered on the bitmap.
     */
    fun centeredAspectCrop(
        imageWidth: Int,
        imageHeight: Int,
        targetWidth: Int,
        targetHeight: Int,
        insetFraction: Float = 0.04f,
    ): CropBox {
        if (imageWidth <= 0 || imageHeight <= 0 || targetWidth <= 0 || targetHeight <= 0) {
            return CropBox()
        }
        val imgAspect = imageWidth.toFloat() / imageHeight.toFloat()
        val tgtAspect = targetWidth.toFloat() / targetHeight.toFloat()
        val usable = (1f - insetFraction * 2f).coerceIn(0.6f, 1f)

        return if (imgAspect > tgtAspect) {
            val w = ((tgtAspect / imgAspect) * usable).coerceIn(0.2f, 1f)
            val h = usable
            CropBox(
                left = (1f - w) / 2f,
                top = (1f - h) / 2f,
                right = (1f + w) / 2f,
                bottom = (1f + h) / 2f,
            )
        } else {
            val w = usable
            val h = ((imgAspect / tgtAspect) * usable).coerceIn(0.2f, 1f)
            CropBox(
                left = (1f - w) / 2f,
                top = (1f - h) / 2f,
                right = (1f + w) / 2f,
                bottom = (1f + h) / 2f,
            )
        }
    }

    /**
     * Auto-detects ink strokes on a photographed signature sheet and snaps a padded CropBox
     * neatly around the signature, ignoring desk edges and uneven shadows.
     */
    fun autoDetectSignatureCrop(rotated: Bitmap): CropBox {
        val sampleMax = 240
        val scale = min(1f, sampleMax.toFloat() / max(rotated.width, rotated.height))
        val sw = max(24, (rotated.width * scale).roundToInt())
        val sh = max(24, (rotated.height * scale).roundToInt())
        val small = Bitmap.createScaledBitmap(rotated, sw, sh, true)

        val pixels = IntArray(sw * sh)
        small.getPixels(pixels, 0, sw, 0, 0, sw, sh)

        // Normalize illumination using a very coarse background luminance grid (8x8)
        val luma = FloatArray(sw * sh)
        for (i in pixels.indices) {
            val px = pixels[i]
            luma[i] = 0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)
        }
        val bg = estimateLocalBackground(luma, sw, sh, radius = max(8, min(sw, sh) / 6))

        // Ignore outer 4% border to avoid desk shadow / paper edge
        val padX = (sw * 0.04f).roundToInt()
        val padY = (sh * 0.04f).roundToInt()
        var minX = sw
        var minY = sh
        var maxX = 0
        var maxY = 0
        var hits = 0

        for (y in padY until (sh - padY)) {
            for (x in padX until (sw - padX)) {
                val idx = y * sw + x
                val ratio = luma[idx] / max(20f, bg[idx])
                if (ratio < 0.72f) {
                    hits++
                    if (x < minX) minX = x
                    if (y < minY) minY = y
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                }
            }
        }

        if (hits < 12 || maxX <= minX || maxY <= minY) {
            return CropBox(0.06f, 0.25f, 0.94f, 0.75f)
        }

        val boxW = maxX - minX
        val boxH = maxY - minY
        val marginX = max(8f, boxW * 0.10f)
        val marginY = max(8f, boxH * 0.24f)

        return CropBox(
            left = ((minX - marginX) / sw).coerceIn(0f, 0.85f),
            top = ((minY - marginY) / sh).coerceIn(0f, 0.85f),
            right = ((maxX + marginX) / sw).coerceIn(0.15f, 1f),
            bottom = ((maxY + marginY) / sh).coerceIn(0.15f, 1f),
        )
    }

    /**
     * Progressive high-quality downscaling (halving step by step) prevents jagged aliasing
     * when compressing large camera photos down to tiny 200x230 or 140x60 exam specs.
     */
    private fun progressiveScaleBitmap(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
        var current = source
        while (current.width / 2 >= targetW && current.height / 2 >= targetH) {
            val nextW = max(targetW, current.width / 2)
            val nextH = max(targetH, current.height / 2)
            current = Bitmap.createScaledBitmap(current, nextW, nextH, true)
        }
        return if (current.width == targetW && current.height == targetH) {
            current
        } else {
            Bitmap.createScaledBitmap(current, targetW, targetH, true)
        }
    }

    fun processBitmap(
        source: Bitmap,
        examId: ExamId,
        kind: AssetKind,
        settings: EditSettings,
    ): ProcessedAsset {
        val targetW = settings.width.coerceIn(32, 2400)
        val targetH = settings.height.coerceIn(32, 2400)

        // Step 1: Rotate source
        val rotated = rotateBitmap(source, settings.rotation)

        // Step 2: Slice active visual CropBox cleanly from rotated bitmap
        val cb = settings.cropBox
        val sx = (cb.left.coerceIn(0f, 0.95f) * rotated.width).roundToInt()
        val sy = (cb.top.coerceIn(0f, 0.95f) * rotated.height).roundToInt()
        val sw = ((cb.right.coerceIn(0.05f, 1f) - cb.left.coerceIn(0f, 0.95f)) * rotated.width)
            .roundToInt()
            .coerceIn(8, rotated.width - sx)
        val sh = ((cb.bottom.coerceIn(0.05f, 1f) - cb.top.coerceIn(0f, 0.95f)) * rotated.height)
            .roundToInt()
            .coerceIn(8, rotated.height - sy)

        val cropped = if (cb.isFullFrame) rotated else Bitmap.createBitmap(rotated, sx, sy, sw, sh)

        // Step 3: Optional auto-cleanup on high-res cropped region before resizing (much cleaner edges!)
        val cleaned = if (kind == AssetKind.PHOTO && settings.autoCleanBackground) {
            autoCleanPhotoBackground(cropped, settings.cleanupStrength)
        } else {
            cropped
        }

        // Step 4: Render onto target canvas with exact pixel dimensions
        val outBitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBitmap)
        canvas.drawColor(Color.WHITE)

        val showStamp = kind == AssetKind.PHOTO && settings.addDateStamp &&
            (settings.stampName.isNotBlank() || settings.stampDate.isNotBlank())
        val stampLines = buildList {
            if (settings.stampName.isNotBlank()) add(settings.stampName.trim().uppercase())
            if (settings.stampDate.isNotBlank()) add("DOP: ${settings.stampDate.trim()}")
        }
        val stripHeight = if (showStamp) {
            max(26, (targetH * if (stampLines.size == 2) 0.19f else 0.12f).roundToInt())
        } else {
            0
        }
        val drawAreaH = (targetH - stripHeight).coerceAtLeast(16)

        val srcW = cleaned.width.toFloat()
        val srcH = cleaned.height.toFloat()
        val zoom = settings.zoom.coerceIn(1f, 3f)

        val (drawW, drawH) = when (settings.fitMode) {
            FitMode.COVER -> {
                val scale = max(targetW / srcW, drawAreaH / srcH) * zoom
                (srcW * scale) to (srcH * scale)
            }
            FitMode.CONTAIN -> {
                val scale = min(targetW / srcW, drawAreaH / srcH) * zoom
                (srcW * scale) to (srcH * scale)
            }
            FitMode.STRETCH -> (targetW * zoom) to (drawAreaH * zoom)
        }

        val maxOffsetX = max(0f, (drawW - targetW) / 2f)
        val maxOffsetY = max(0f, (drawH - drawAreaH) / 2f)
        val offsetX = if (settings.fitMode == FitMode.CONTAIN && drawW <= targetW) {
            (settings.panX / 100f) * ((targetW - drawW) / 2f)
        } else {
            (settings.panX / 100f) * maxOffsetX
        }
        val offsetY = if (settings.fitMode == FitMode.CONTAIN && drawH <= drawAreaH) {
            (settings.panY / 100f) * ((drawAreaH - drawH) / 2f)
        } else {
            (settings.panY / 100f) * maxOffsetY
        }

        val dx = (targetW - drawW) / 2f - offsetX
        val dy = (drawAreaH - drawH) / 2f - offsetY

        val crispScaled = progressiveScaleBitmap(
            cleaned,
            max(16, drawW.roundToInt().coerceAtMost(2400)),
            max(16, drawH.roundToInt().coerceAtMost(2400)),
        )

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(
                buildBrightnessContrastMatrix(
                    brightnessPercent = settings.brightness,
                    contrastPercent = settings.contrast,
                )
            )
        }

        canvas.drawBitmap(
            crispScaled,
            Rect(0, 0, crispScaled.width, crispScaled.height),
            RectF(dx, dy, dx + drawW, dy + drawH),
            paint,
        )

        // Signature scanner normalization + paper whitening
        if (kind == AssetKind.SIGNATURE && (settings.whitenPaper || settings.autoCleanBackground)) {
            applyAdaptiveSignatureCleanup(
                bitmap = outBitmap,
                areaHeight = drawAreaH,
                threshold = settings.threshold,
                removeShadows = settings.autoCleanBackground,
                strength = settings.cleanupStrength,
            )
        }

        if (showStamp && stampLines.isNotEmpty()) {
            drawDateStamp(canvas, targetW, targetH, stripHeight, stampLines)
        }

        // Step 5: Binary-search JPEG compression strictly targeting [minKB, maxKB]
        val minBytes = max(0, settings.minKB * 1024)
        val maxBytes = max(minBytes + 1024, settings.maxKB * 1024)
        val aimBytes = (maxBytes * 0.86f).roundToInt()

        var encoded = encodeJpeg(outBitmap, 95)
        if (encoded.size > maxBytes) {
            var lo = 8
            var hi = 94
            var best = encodeJpeg(outBitmap, lo)
            repeat(8) {
                val mid = (lo + hi) / 2
                val candidate = encodeJpeg(outBitmap, mid)
                if (candidate.size <= maxBytes) {
                    best = candidate
                    if (candidate.size >= aimBytes) return@repeat
                    lo = mid + 1
                } else {
                    hi = mid - 1
                }
            }
            encoded = best
        }

        var paddedToMin = false
        if (encoded.size < minBytes) {
            val q99 = encodeJpeg(outBitmap, 99)
            if (q99.size in (encoded.size + 1)..maxBytes) {
                encoded = q99
            }
            if (encoded.size < minBytes) {
                val safeTarget = min(maxBytes - 256, minBytes + 512)
                encoded = padJpegToMinBytes(encoded, max(minBytes, safeTarget))
                paddedToMin = true
            }
        }

        val sizeKB = (encoded.size / 1024f * 10f).roundToInt() / 10f
        val status = when {
            encoded.size < minBytes -> LimitStatus.UNDER
            encoded.size > maxBytes -> LimitStatus.OVER
            else -> LimitStatus.OK
        }
        val filename = "${examId.displayName}_${kind.fileTag}_${targetW}x${targetH}_${sizeKB.roundToInt()}KB.jpg"

        return ProcessedAsset(
            bytes = encoded,
            previewBitmap = outBitmap,
            width = targetW,
            height = targetH,
            sizeKB = sizeKB,
            paddedToMin = paddedToMin,
            withinLimit = status == LimitStatus.OK,
            limitStatus = status,
            filename = filename,
        )
    }

    /**
     * Brightens and levels dull/shaded passport photo backgrounds toward clean studio white
     * by sampling border colors while shielding the central face/torso region and skin hues.
     */
    private fun autoCleanPhotoBackground(src: Bitmap, strength: Int): Bitmap {
        val factorStrength = (strength.coerceIn(10, 100)) / 100f
        val w = src.width
        val h = src.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        // Sample border background color (top strip + upper left/right margins)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        val bandY = max(2, h / 10)
        val bandX = max(2, w / 10)
        for (y in 0 until h) {
            val isTop = y < bandY
            val isUpperSide = y < (h * 0.55f).toInt()
            if (!isTop && !isUpperSide) continue
            for (x in 0 until w) {
                if (isTop || x < bandX || x >= w - bandX) {
                    val px = pixels[y * w + x]
                    rSum += Color.red(px)
                    gSum += Color.green(px)
                    bSum += Color.blue(px)
                    count++
                }
            }
        }
        if (count == 0L) return src

        val bgR = (rSum / count).toFloat()
        val bgG = (gSum / count).toFloat()
        val bgB = (bSum / count).toFloat()

        val colorTolerance = 34f + factorStrength * 52f
        val cx = w * 0.5f
        val cy = h * 0.58f
        val rx = w * 0.34f
        val ry = h * 0.44f

        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val px = pixels[idx]
                val r = Color.red(px).toFloat()
                val g = Color.green(px).toFloat()
                val b = Color.blue(px).toFloat()

                val dr = r - bgR
                val dg = g - bgG
                val db = b - bgB
                val dist = sqrt(dr * dr + dg * dg + db * db)

                // Protect central face/shoulders oval gently so bright cheeks or white shirts stay natural
                val nx = (x - cx) / rx
                val ny = (y - cy) / ry
                val ellipseDist = sqrt(nx * nx + ny * ny)
                val centerGuard = if (ellipseDist < 0.85f) 0f else ((ellipseDist - 0.85f) / 0.4f).coerceIn(0f, 1f)

                // Slight luminance check to avoid erasing dark hair/clothing touching margins
                val luma = 0.299f * r + 0.587f * g + 0.114f * b
                val lumaGuard = ((luma - 70f) / 60f).coerceIn(0f, 1f)

                if (dist < colorTolerance) {
                    val similarity = 1f - (dist / colorTolerance)
                    val blend = (similarity * similarity * factorStrength * centerGuard * lumaGuard)
                        .coerceIn(0f, 0.96f)
                    val nr = (r + (255f - r) * blend).roundToInt().coerceIn(0, 255)
                    val ng = (g + (255f - g) * blend).roundToInt().coerceIn(0, 255)
                    val nb = (b + (255f - b) * blend).roundToInt().coerceIn(0, 255)
                    pixels[idx] = Color.rgb(nr, ng, nb)
                }
            }
        }

        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Scanner-grade signature cleanup:
     * 1. Estimates smooth local paper illumination field (removes uneven phone shadows).
     * 2. Divides luminance by local background so gray/yellow paper normalizes to pure white.
     * 3. Deepens ink strokes smoothly while preserving anti-aliasing and blue/black hue.
     */
    private fun applyAdaptiveSignatureCleanup(
        bitmap: Bitmap,
        areaHeight: Int,
        threshold: Int,
        removeShadows: Boolean,
        strength: Int,
    ) {
        val w = bitmap.width
        val h = min(bitmap.height, areaHeight)
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val luma = FloatArray(w * h)
        for (i in pixels.indices) {
            val px = pixels[i]
            luma[i] = 0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)
        }

        val bgField = if (removeShadows) {
            estimateLocalBackground(luma, w, h, radius = max(10, min(w, h) / 4))
        } else {
            null
        }

        val normFactor = (strength.coerceIn(20, 100) / 100f)
        val threshNorm = (threshold.toFloat() / 255f).coerceIn(0.45f, 0.94f)

        for (i in pixels.indices) {
            val px = pixels[i]
            val r = Color.red(px)
            val g = Color.green(px)
            val b = Color.blue(px)

            val relLuma = if (bgField != null) {
                val rawNorm = luma[i] / max(32f, bgField[i])
                val origNorm = luma[i] / 255f
                rawNorm * normFactor + origNorm * (1f - normFactor)
            } else {
                luma[i] / 255f
            }

            if (relLuma >= threshNorm) {
                pixels[i] = Color.WHITE
            } else {
                // Darken ink smoothly while preserving anti-aliased edges and original pen color
                val inkRatio = (relLuma / threshNorm).coerceIn(0f, 1f)
                val boost = max(0.10f, inkRatio * inkRatio * 0.76f)
                // Softly reduce yellow/brown paper tint inside stroke fringes
                val neutralBoost = boost * (1f - (1f - inkRatio) * 0.18f)
                val nr = (r * neutralBoost).roundToInt().coerceIn(0, 255)
                val ng = (g * neutralBoost).roundToInt().coerceIn(0, 255)
                val nb = (b * boost).roundToInt().coerceIn(0, 255)
                pixels[i] = Color.rgb(nr, ng, nb)
            }
        }

        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    /**
     * Fast separable box-max/avg background estimator to flatten uneven lighting across paper.
     */
    private fun estimateLocalBackground(
        luma: FloatArray,
        w: Int,
        h: Int,
        radius: Int,
    ): FloatArray {
        val temp = FloatArray(w * h)
        val out = FloatArray(w * h)
        val step = max(1, radius / 4)

        // Horizontal pass (take soft 80th-percentile-like weighted upper average)
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                var sum = 0f
                var cnt = 0
                var maxVal = 0f
                val x0 = max(0, x - radius)
                val x1 = min(w - 1, x + radius)
                var xi = x0
                while (xi <= x1) {
                    val v = luma[rowOff + xi]
                    sum += v
                    if (v > maxVal) maxVal = v
                    cnt++
                    xi += step
                }
                val avg = if (cnt > 0) sum / cnt else luma[rowOff + x]
                temp[rowOff + x] = avg * 0.45f + maxVal * 0.55f
            }
        }

        // Vertical pass
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = 0f
                var cnt = 0
                var maxVal = 0f
                val y0 = max(0, y - radius)
                val y1 = min(h - 1, y + radius)
                var yi = y0
                while (yi <= y1) {
                    val v = temp[yi * w + x]
                    sum += v
                    if (v > maxVal) maxVal = v
                    cnt++
                    yi += step
                }
                val avg = if (cnt > 0) sum / cnt else temp[y * w + x]
                out[y * w + x] = avg * 0.5f + maxVal * 0.5f
            }
        }
        return out
    }

    private fun encodeJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(5, 100), baos)
        return baos.toByteArray()
    }

    private fun buildBrightnessContrastMatrix(
        brightnessPercent: Int,
        contrastPercent: Int,
    ): ColorMatrix {
        val bScale = brightnessPercent / 100f
        val cScale = contrastPercent / 100f
        val translate = (-0.5f * cScale + 0.5f) * 255f
        return ColorMatrix(
            floatArrayOf(
                cScale * bScale, 0f, 0f, 0f, translate,
                0f, cScale * bScale, 0f, 0f, translate,
                0f, 0f, cScale * bScale, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            )
        )
    }

    private fun drawDateStamp(
        canvas: Canvas,
        width: Int,
        height: Int,
        stripHeight: Int,
        lines: List<String>,
    ) {
        val topY = (height - stripHeight).toFloat()
        val bgPaint = Paint().apply { color = Color.WHITE }
        canvas.drawRect(0f, topY, width.toFloat(), height.toFloat(), bgPaint)

        val borderPaint = Paint().apply {
            color = Color.parseColor("#0B1C30")
            strokeWidth = max(1f, height * 0.004f)
        }
        canvas.drawLine(0f, topY, width.toFloat(), topY, borderPaint)

        val fontSize = max(
            9f,
            min(stripHeight / (lines.size + 0.55f), width / 9.5f)
        )
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = fontSize
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }

        val fm = textPaint.fontMetrics
        val baselineShift = -(fm.ascent + fm.descent) / 2f

        if (lines.size == 1) {
            canvas.drawText(lines[0], width / 2f, topY + stripHeight / 2f + baselineShift, textPaint)
        } else {
            canvas.drawText(lines[0], width / 2f, topY + stripHeight * 0.34f + baselineShift, textPaint)
            canvas.drawText(lines[1], width / 2f, topY + stripHeight * 0.72f + baselineShift, textPaint)
        }
    }

    private fun padJpegToMinBytes(src: ByteArray, minBytes: Int): ByteArray {
        if (src.size >= minBytes || src.size < 4) return src
        if ((src[0].toInt() and 0xFF) != 0xFF || (src[1].toInt() and 0xFF) != 0xD8) return src

        var insertOffset = 2
        while (insertOffset + 3 < src.size) {
            if ((src[insertOffset].toInt() and 0xFF) != 0xFF) break
            val marker = src[insertOffset + 1].toInt() and 0xFF
            if (marker == 0xD8 || marker == 0xD9 || marker in 0xD0..0xD7 || marker == 0x01) {
                insertOffset += 2
                continue
            }
            if (marker == 0xDA) break
            val segLen = ((src[insertOffset + 2].toInt() and 0xFF) shl 8) or
                (src[insertOffset + 3].toInt() and 0xFF)
            if (segLen < 2) break
            insertOffset += 2 + segLen
        }

        val chunks = mutableListOf<ByteArray>()
        var remaining = minBytes - src.size
        while (remaining > 0) {
            val payloadLen = min(65500, max(0, remaining - 4))
            val totalLen = payloadLen + 2
            val seg = ByteArray(payloadLen + 4)
            seg[0] = 0xFF.toByte()
            seg[1] = 0xFE.toByte()
            seg[2] = ((totalLen shr 8) and 0xFF).toByte()
            seg[3] = (totalLen and 0xFF).toByte()
            for (i in 4 until seg.size) seg[i] = 0x20
            chunks.add(seg)
            remaining -= seg.size
        }

        val added = chunks.sumOf { it.size }
        val out = ByteArray(src.size + added)
        System.arraycopy(src, 0, out, 0, insertOffset)
        var pos = insertOffset
        for (chunk in chunks) {
            System.arraycopy(chunk, 0, out, pos, chunk.size)
            pos += chunk.size
        }
        System.arraycopy(src, insertOffset, out, pos, src.size - insertOffset)
        return out
    }
}
