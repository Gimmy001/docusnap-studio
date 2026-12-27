package com.docusnap.studio.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

object ImageProcessor {

    /** Standard ISO/IEC 7810 ID-1 card aspect ratio: 85.6mm x 54mm */
    const val ID_CARD_RATIO = 85.6f / 54f

    fun cropToAspectRatio(src: Bitmap, targetRatio: Float): Bitmap {
        val srcRatio = src.width.toFloat() / src.height.toFloat()
        val cropW: Int
        val cropH: Int
        if (srcRatio > targetRatio) {
            cropH = src.height
            cropW = (cropH * targetRatio).roundToInt().coerceAtMost(src.width)
        } else {
            cropW = src.width
            cropH = (cropW / targetRatio).roundToInt().coerceAtMost(src.height)
        }
        val x = ((src.width - cropW) / 2).coerceAtLeast(0)
        val y = ((src.height - cropH) / 2).coerceAtLeast(0)
        return Bitmap.createBitmap(src, x, y, cropW, cropH)
    }

    fun rotateBitmap(src: Bitmap, degrees: Float): Bitmap {
        val matrix = android.graphics.Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    /** High-contrast Xerox / B&W document enhancer for faded papers. */
    fun applyXeroxCleanup(src: Bitmap, contrast: Float = 1.85f, brightness: Float = -35f, binaryThreshold: Boolean = true): Bitmap {
        val gray = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(gray)
        val cm = ColorMatrix().apply {
            setSaturation(0f)
            val cMatrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, brightness,
                    0f, contrast, 0f, 0f, brightness,
                    0f, 0f, contrast, 0f, brightness,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            postConcat(cMatrix)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(src, 0f, 0f, paint)

        if (!binaryThreshold) return gray

        val w = gray.width
        val h = gray.height
        val pixels = IntArray(w * h)
        gray.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            val lum = Color.red(pixels[i])
            pixels[i] = when {
                lum > 185 -> Color.WHITE
                lum < 110 -> Color.rgb(18, 18, 22)
                else -> Color.rgb(lum, lum, lum)
            }
        }
        gray.setPixels(pixels, 0, w, 0, 0, w, h)
        return gray
    }

    /** Composite a foreground segmented bitmap onto a solid background color. */
    fun applySolidBackground(foreground: Bitmap, bgColor: Int): Bitmap {
        val out = Bitmap.createBitmap(foreground.width, foreground.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(bgColor)
        canvas.drawBitmap(foreground, 0f, 0f, null)
        return out
    }

    /**
     * Stretch/scale bitmap cleanly to exact width:height aspect ratio WITHOUT cropping off edges.
     */
    fun stretchToAspectRatio(src: Bitmap, targetWidth: Float, targetHeight: Float): Bitmap {
        if (targetWidth <= 0f || targetHeight <= 0f) return src
        val targetRatio = targetWidth / targetHeight
        val outW: Int
        val outH: Int
        if (src.width.toFloat() / src.height.toFloat() >= targetRatio) {
            outW = src.width.coerceAtLeast(100)
            outH = (outW / targetRatio).roundToInt().coerceAtLeast(100)
        } else {
            outH = src.height.coerceAtLeast(100)
            outW = (outH * targetRatio).roundToInt().coerceAtLeast(100)
        }
        return Bitmap.createScaledBitmap(src, outW, outH, true)
    }

    /** Generate A4 ID Card Print PDF with 1 to 4 front+back pairs and tight dashed cutting lines. */
    fun createIdCardA4Pdf(
        context: Context,
        front: Bitmap,
        back: Bitmap?,
        copies: Int,
        prefix: String = "ID_Card_A4",
        preserveFullImage: Boolean = false
    ): File {
        // High-DPI A4 (2480 x 3508 = true 300 DPI) — filled cleanly with tight balanced margins!
        val pageW = 2480
        val pageH = 3508
        // Full-width balanced ID layout (85.6:54 ratio preserved, razor-sharp print visibility)
        val cardW = 1140f
        val cardH = 719f
        val hGap = 64f
        val vGap = 68f

        val frontReady = if (preserveFullImage) {
            stretchToAspectRatio(front, cardW, cardH)
        } else {
            cropToAspectRatio(front, ID_CARD_RATIO)
        }
        val backReady = back?.let {
            if (preserveFullImage) stretchToAspectRatio(it, cardW, cardH)
            else cropToAspectRatio(it, ID_CARD_RATIO)
        }

        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 128, 150)
            style = Paint.Style.STROKE
            strokeWidth = 3f
            pathEffect = DashPathEffect(floatArrayOf(16f, 12f), 0f)
        }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            isFilterBitmap = true
            isDither = true
        }

        val totalW = if (backReady != null) cardW * 2 + hGap else cardW
        val startX = (pageW - totalW) / 2f
        val startY = 72f

        for (i in 0 until copies.coerceIn(1, 4)) {
            val y = startY + i * (cardH + vGap)
            val frontRect = RectF(startX, y, startX + cardW, y + cardH)
            canvas.drawBitmap(frontReady, null, frontRect, bitmapPaint)
            canvas.drawRect(frontRect, dashPaint)

            if (backReady != null) {
                val bx = startX + cardW + hGap
                val backRect = RectF(bx, y, bx + cardW, y + cardH)
                canvas.drawBitmap(backReady, null, backRect, bitmapPaint)
                canvas.drawRect(backRect, dashPaint)
            }
        }

        pdf.finishPage(page)
        val outFile = FileUtils.newOutputFile(context, prefix, "pdf", "ID_Print")
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    /**
     * Generate Real Studio Passport Photo Print Sheet:
     * - A4 Sheet: STRICT 6 photos per row across the top first (6 = 1 row, 8 = 6+2, 12 = 2x6, 24 = 4x6).
     * - 4x6 Sheet: supports 5-per-row (or 3/4/5) real studio layout!
     */
    fun createPassportSheetPdf(
        context: Context,
        photo: Bitmap,
        copies: Int,
        sheetType: String, // "A4" or "4x6"
        aspectRatio: Float, // e.g., 1.3f/1.5f for Passport
        photosPerRow: Int = if (sheetType == "A4") 6 else 5,
        preserveFullImage: Boolean = false
    ): File {
        val ready = if (preserveFullImage) {
            stretchToAspectRatio(photo, aspectRatio, 1f)
        } else {
            cropToAspectRatio(photo, aspectRatio)
        }
        // High-DPI print sheet (300 DPI)
        val (pageW, pageH) = if (sheetType == "4x6") 1800 to 1200 else 2480 to 3508
        val cols = photosPerRow.coerceIn(1, 8)
        val totalRows = ((copies + cols - 1) / cols).coerceAtLeast(1)

        val margin = if (sheetType == "4x6") 60f else 90f
        val gap = if (sheetType == "4x6") 28f else 36f

        val availW = pageW - margin * 2 - gap * (cols - 1)
        val maxCellW = availW / cols
        val photoW = maxCellW
        val photoH = photoW / aspectRatio

        // Safety clamp if many rows exceed page height
        val maxAvailH = pageH - margin * 2 - gap * (totalRows - 1)
        val finalPhotoH: Float
        val finalPhotoW: Float
        if (photoH * totalRows > maxAvailH) {
            finalPhotoH = maxAvailH / totalRows
            finalPhotoW = finalPhotoH * aspectRatio
        } else {
            finalPhotoW = photoW
            finalPhotoH = photoH
        }

        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(165, 172, 188)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            isFilterBitmap = true
            isDither = true
        }

        // Start cleanly from top-left aligned studio grid
        val startX = margin
        val startY = margin

        var placed = 0
        for (r in 0 until totalRows) {
            for (c in 0 until cols) {
                if (placed >= copies) break
                val left = startX + c * (finalPhotoW + gap)
                val top = startY + r * (finalPhotoH + gap)
                val dst = RectF(left, top, left + finalPhotoW, top + finalPhotoH)
                canvas.drawBitmap(ready, null, dst, bitmapPaint)
                canvas.drawRect(dst, borderPaint)
                placed++
            }
        }

        pdf.finishPage(page)
        val outFile = FileUtils.newOutputFile(context, "Passport_${sheetType}_${copies}", "pdf", "Passport")
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    /** Vertically combine passport photo + signature for Sarkari/SSC/UPSC forms. */
    fun combinePhotoAndSignature(photo: Bitmap, signature: Bitmap): Bitmap {
        val targetW = 600
        val photoH = (targetW / (3.5f / 4.5f)).roundToInt() // ~771 px
        val sigH = 220
        val out = Bitmap.createBitmap(targetW, photoH + sigH + 16, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)

        val photoCropped = cropToAspectRatio(photo, 3.5f / 4.5f)
        canvas.drawBitmap(photoCropped, null, Rect(0, 0, targetW, photoH), null)

        val dividerPaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 3f
        }
        canvas.drawLine(0f, photoH + 6f, targetW.toFloat(), photoH + 6f, dividerPaint)

        // Fit signature cleanly with padding
        val pad = 16
        val sigScale = min((targetW - pad * 2f) / signature.width, (sigH - pad * 2f) / signature.height)
        val sw = signature.width * sigScale
        val sh = signature.height * sigScale
        val sx = (targetW - sw) / 2f
        val sy = photoH + 14f + (sigH - sh) / 2f
        canvas.drawBitmap(signature, null, RectF(sx, sy, sx + sw, sy + sh), null)
        return out
    }

    /**
     * Compress bitmap to target file size in KB while keeping faces, text, and gradients razor-sharp.
     * - When [prioritizeSharpQuality] is true, progressively downscales dimensions with bilinear filtering
     *   first while keeping JPEG quality high (80–94%, never below 65% unless target < 15 KB).
     * - Hits just under [targetKb] (e.g., 47–49 KB for a 50 KB target) with zero ugly 8x8 blocking.
     */
    fun compressToExactKb(
        context: Context,
        src: Bitmap,
        targetKb: Int,
        prefix: String = "Resized",
        prioritizeSharpQuality: Boolean = true
    ): File {
        val safeTargetKb = targetKb.coerceIn(10, 5120)
        val targetBytes = safeTargetKb * 1024
        val qualityFloor = if (safeTargetKb < 15) 40 else if (prioritizeSharpQuality) 65 else 48
        val highPassMinQ = if (safeTargetKb < 15) 55 else if (prioritizeSharpQuality) 78 else 58

        // Multi-step progressive downscale (prevents single-jump bilinear softening on large 3000x4000 photos)
        fun scaleToMaxSide(bmp: Bitmap, maxSide: Int): Bitmap {
            val longest = maxOf(bmp.width, bmp.height)
            if (longest <= maxSide) return bmp
            val ratio = maxSide.toFloat() / longest.toFloat()
            val targetW = (bmp.width * ratio).roundToInt().coerceAtLeast(160)
            val targetH = (bmp.height * ratio).roundToInt().coerceAtLeast(160)
            var current = bmp
            var curW = bmp.width
            var curH = bmp.height
            while (curW / 2 >= targetW && curH / 2 >= targetH) {
                curW /= 2
                curH /= 2
                val next = Bitmap.createScaledBitmap(current, curW, curH, true)
                if (current !== bmp && current !== next) current.recycle()
                current = next
            }
            if (current.width != targetW || current.height != targetH) {
                val finalBmp = Bitmap.createScaledBitmap(current, targetW, targetH, true)
                if (current !== bmp && current !== finalBmp) current.recycle()
                current = finalBmp
            }
            return current
        }

        // Subtle unsharp-mask micro-sharpening (restores crispness to eyes, hair, text & buttons without halos)
        fun applyMicroSharpen(bmp: Bitmap, amount: Float = 0.28f): Bitmap {
            val w = bmp.width
            val h = bmp.height
            if (w < 8 || h < 8 || amount <= 0f) return bmp
            val srcPx = IntArray(w * h)
            val outPx = IntArray(w * h)
            bmp.getPixels(srcPx, 0, w, 0, 0, w, h)
            System.arraycopy(srcPx, 0, outPx, 0, srcPx.size)
            for (y in 1 until h - 1) {
                val row = y * w
                for (x in 1 until w - 1) {
                    val idx = row + x
                    val c = srcPx[idx]
                    val l = srcPx[idx - 1]
                    val r = srcPx[idx + 1]
                    val u = srcPx[idx - w]
                    val d = srcPx[idx + w]

                    val cR = (c shr 16) and 0xFF
                    val cG = (c shr 8) and 0xFF
                    val cB = c and 0xFF

                    val avgR = (((l shr 16) and 0xFF) + ((r shr 16) and 0xFF) + ((u shr 16) and 0xFF) + ((d shr 16) and 0xFF)) / 4
                    val avgG = (((l shr 8) and 0xFF) + ((r shr 8) and 0xFF) + ((u shr 8) and 0xFF) + ((d shr 8) and 0xFF)) / 4
                    val avgB = ((l and 0xFF) + (r and 0xFF) + (u and 0xFF) + (d and 0xFF)) / 4

                    val nR = (cR + ((cR - avgR) * amount)).roundToInt().coerceIn(0, 255)
                    val nG = (cG + ((cG - avgG) * amount)).roundToInt().coerceIn(0, 255)
                    val nB = (cB + ((cB - avgB) * amount)).roundToInt().coerceIn(0, 255)
                    outPx[idx] = (c and -0x1000000) or (nR shl 16) or (nG shl 8) or nB
                }
            }
            return Bitmap.createBitmap(outPx, w, h, Bitmap.Config.ARGB_8888)
        }

        fun binarySearchQuality(bmp: Bitmap, minQ: Int, maxQ: Int): ByteArray? {
            var low = minQ
            var high = maxQ
            var best: ByteArray? = null
            while (low <= high) {
                val mid = (low + high) / 2
                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, mid, baos)
                val bytes = baos.toByteArray()
                if (bytes.size <= targetBytes) {
                    best = bytes
                    low = mid + 1
                } else {
                    high = mid - 1
                }
            }
            return best
        }

        val initialMaxSide = if (prioritizeSharpQuality) {
            when {
                safeTargetKb <= 25 -> 560
                safeTargetKb <= 55 -> 680
                safeTargetKb <= 110 -> 1024
                safeTargetKb <= 250 -> 1440
                safeTargetKb <= 600 -> 1920
                else -> 2480
            }
        } else {
            2048
        }

        var working = scaleToMaxSide(src, initialMaxSide)

        // Pass 1: Keep JPEG quality high (82-94%) with progressive downscale + subtle micro-sharpening
        val pass1MinQ = if (prioritizeSharpQuality && safeTargetKb >= 15) 82 else highPassMinQ
        repeat(7) {
            val encodeTarget = if (prioritizeSharpQuality && working !== src) {
                applyMicroSharpen(working, 0.28f)
            } else {
                working
            }
            val highHit = binarySearchQuality(encodeTarget, pass1MinQ, 94)
            if (encodeTarget !== working && encodeTarget !== src) encodeTarget.recycle()
            if (highHit != null) {
                if (working !== src) working.recycle()
                return writeBytes(context, highHit, prefix, "jpg", "Images")
            }
            val nextMax = (maxOf(working.width, working.height) * 0.88f).roundToInt()
            if (nextMax < 260) return@repeat
            val nextBmp = scaleToMaxSide(working, nextMax)
            if (working !== src && working !== nextBmp) working.recycle()
            working = nextBmp
        }

        // Pass 2: Slight quality relaxation (floor 65% unless target < 15 KB) with micro-sharpening
        val softTarget = if (prioritizeSharpQuality && working !== src) applyMicroSharpen(working, 0.24f) else working
        val softHit = binarySearchQuality(softTarget, qualityFloor, 84)
        if (softTarget !== working && softTarget !== src) softTarget.recycle()
        if (softHit != null) {
            if (working !== src) working.recycle()
            return writeBytes(context, softHit, prefix, "jpg", "Images")
        }

        // Final gentle resize fallback (still respecting qualityFloor for clean visuals)
        repeat(4) {
            val nextMax = (maxOf(working.width, working.height) * 0.82f).roundToInt().coerceAtLeast(160)
            val nextBmp = scaleToMaxSide(working, nextMax)
            if (working !== src && working !== nextBmp) working.recycle()
            working = nextBmp
            val hitTarget = if (prioritizeSharpQuality && working !== src) applyMicroSharpen(working, 0.22f) else working
            val hit = binarySearchQuality(hitTarget, qualityFloor, 80)
            if (hitTarget !== working && hitTarget !== src) hitTarget.recycle()
            if (hit != null) {
                if (working !== src) working.recycle()
                return writeBytes(context, hit, prefix, "jpg", "Images")
            }
        }

        val fallback = ByteArrayOutputStream().also {
            working.compress(Bitmap.CompressFormat.JPEG, qualityFloor, it)
        }.toByteArray()
        if (working !== src) working.recycle()
        return writeBytes(context, fallback, prefix, "jpg", "Images")
    }

    fun convertFormat(context: Context, src: Bitmap, format: String, quality: Int = 92): File {
        val (compressFormat, ext) = when (format.lowercase()) {
            "png" -> Bitmap.CompressFormat.PNG to "png"
            "webp" -> {
                val wf = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                wf to "webp"
            }
            else -> Bitmap.CompressFormat.JPEG to "jpg"
        }
        val outFile = FileUtils.newOutputFile(context, "Converted", ext, "Images")
        FileOutputStream(outFile).use { src.compress(compressFormat, quality, it) }
        return outFile
    }

    /** Re-encodes pixel data into a fresh file, completely stripping GPS, camera, and EXIF metadata. */
    fun stripExifAndSave(context: Context, src: Bitmap, prefix: String = "PrivacyClean"): File {
        val outFile = FileUtils.newOutputFile(context, prefix, "jpg", "Images")
        FileOutputStream(outFile).use { src.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        return outFile
    }

    fun readExifSummary(context: Context, uri: Uri): List<Pair<String, String>> {
        val tags = listOf(
            ExifInterface.TAG_MAKE to "Camera Make",
            ExifInterface.TAG_MODEL to "Device Model",
            ExifInterface.TAG_DATETIME to "Date Taken",
            ExifInterface.TAG_GPS_LATITUDE to "GPS Latitude",
            ExifInterface.TAG_GPS_LONGITUDE to "GPS Longitude",
            ExifInterface.TAG_SOFTWARE to "Software",
            ExifInterface.TAG_IMAGE_WIDTH to "Width",
            ExifInterface.TAG_IMAGE_LENGTH to "Height"
        )
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                tags.mapNotNull { (tag, label) ->
                    exif.getAttribute(tag)?.takeIf { it.isNotBlank() }?.let { label to it }
                }
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Replace pixels matching targetColor (within tolerance) inside a normalized selection box with white. */
    fun removeColorInRegion(
        src: Bitmap,
        targetColor: Int,
        tolerance: Int,
        regionNormalized: RectF
    ): Bitmap {
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val w = out.width
        val h = out.height
        val x0 = (w * regionNormalized.left).toInt().coerceIn(0, w)
        val y0 = (h * regionNormalized.top).toInt().coerceIn(0, h)
        val x1 = (w * regionNormalized.right).toInt().coerceIn(x0, w)
        val y1 = (h * regionNormalized.bottom).toInt().coerceIn(y0, h)
        val tr = Color.red(targetColor)
        val tg = Color.green(targetColor)
        val tb = Color.blue(targetColor)
        val tolSq = tolerance * tolerance * 3

        val rw = x1 - x0
        val rh = y1 - y0
        if (rw <= 0 || rh <= 0) return out
        val pixels = IntArray(rw * rh)
        out.getPixels(pixels, 0, rw, x0, y0, rw, rh)
        for (i in pixels.indices) {
            val c = pixels[i]
            val dr = Color.red(c) - tr
            val dg = Color.green(c) - tg
            val db = Color.blue(c) - tb
            if (dr * dr + dg * dg + db * db <= tolSq) {
                pixels[i] = Color.WHITE
            }
        }
        out.setPixels(pixels, 0, rw, x0, y0, rw, rh)
        return out
    }

    fun flipHorizontal(src: Bitmap): Bitmap {
        val m = android.graphics.Matrix().apply { preScale(-1f, 1f) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    /**
     * Apply on-device ColorMatrix tone adjustments & optional preset filter.
     * All parameters are centered around 0f (range -1f..1f), except saturation (0f..2f, default 1f).
     */
    fun applyToneAndFilter(
        src: Bitmap,
        exposure: Float = 0f,
        brightness: Float = 0f,
        contrast: Float = 0f,
        saturation: Float = 1f,
        warmth: Float = 0f,
        highlights: Float = 0f,
        shadows: Float = 0f,
        filterName: String = "Original"
    ): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        var b = brightness * 70f + exposure * 55f + shadows * 30f - highlights * 12f
        var c = (1f + contrast * 0.65f + exposure * 0.15f + highlights * 0.15f).coerceIn(0.4f, 2.0f)
        var s = saturation.coerceIn(0f, 2.2f)
        var rMul = 1f + warmth * 0.20f
        var gMul = 1f + warmth * 0.04f
        var bMul = 1f - warmth * 0.20f

        when (filterName) {
            "Vivid" -> { s *= 1.35f; c *= 1.12f; b += 6f }
            "Warm" -> { rMul *= 1.12f; gMul *= 1.03f; bMul *= 0.88f; b += 5f }
            "Cool" -> { rMul *= 0.90f; bMul *= 1.14f; c *= 1.05f }
            "Clear Doc" -> { s = 0f; c *= 1.35f; b += 18f }
            "B&W" -> { s = 0f; c *= 1.18f }
        }

        val satMatrix = ColorMatrix().apply { setSaturation(s) }
        val offset = (1f - c) * 128f + b
        val toneMatrix = ColorMatrix(
            floatArrayOf(
                c * rMul, 0f, 0f, 0f, offset,
                0f, c * gMul, 0f, 0f, offset,
                0f, 0f, c * bMul, 0f, offset,
                0f, 0f, 0f, 1f, 0f
            )
        )
        satMatrix.postConcat(toneMatrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(satMatrix)
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    /**
     * Remove white/gray paper background around a signature photo so only clean dark ink remains transparent.
     * Supports optional eyedropper-picked paper color for tinted/shadowed papers.
     */
    fun makePaperTransparent(
        src: Bitmap,
        paperColor: Int = Color.WHITE,
        tolerance: Int = 65
    ): Bitmap {
        val w = src.width
        val h = src.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val pr = Color.red(paperColor)
        val pg = Color.green(paperColor)
        val pb = Color.blue(paperColor)
        val tolSq = tolerance * tolerance * 3
        val softEdgeSq = (tolerance + 30) * (tolerance + 30) * 3

        for (i in pixels.indices) {
            val c = pixels[i]
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            val lum = (0.299f * r + 0.587f * g + 0.114f * b)

            val dr = r - pr
            val dg = g - pg
            val db = b - pb
            val distSq = dr * dr + dg * dg + db * db

            pixels[i] = when {
                distSq <= tolSq || lum > (255 - tolerance * 1.15f) -> Color.TRANSPARENT
                distSq <= softEdgeSq -> {
                    val alpha = ((distSq - tolSq).toFloat() / (softEdgeSq - tolSq).coerceAtLeast(1) * 255f)
                        .toInt().coerceIn(0, 255)
                    Color.argb(alpha, r, g, b)
                }
                else -> Color.argb(255, r, g, b)
            }
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    private fun writeBytes(context: Context, bytes: ByteArray, prefix: String, ext: String, folder: String): File {
        val out = FileUtils.newOutputFile(context, prefix, ext, folder)
        FileOutputStream(out).use { it.write(bytes) }
        return out
    }
}
