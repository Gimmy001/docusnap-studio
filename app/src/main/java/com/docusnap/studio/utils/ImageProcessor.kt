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

    /** Generate A4 ID Card Print PDF with 1 to 4 front+back pairs and dashed cutting lines. */
    fun createIdCardA4Pdf(
        context: Context,
        front: Bitmap,
        back: Bitmap?,
        copies: Int,
        prefix: String = "ID_Card_A4"
    ): File {
        // A4 at ~150 DPI for crisp print & lightweight PDF size
        val pageW = 1240
        val pageH = 1754
        // 85.6mm x 54mm at 150 DPI => 505 x 319 px
        val cardW = 505f
        val cardH = 319f
        val hGap = 64f
        val vGap = 54f

        val frontCropped = cropToAspectRatio(front, ID_CARD_RATIO)
        val backCropped = back?.let { cropToAspectRatio(it, ID_CARD_RATIO) }

        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(150, 158, 178)
            style = Paint.Style.STROKE
            strokeWidth = 2f
            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }

        val totalW = if (backCropped != null) cardW * 2 + hGap else cardW
        val startX = (pageW - totalW) / 2f
        val startY = 80f

        for (i in 0 until copies.coerceIn(1, 4)) {
            val y = startY + i * (cardH + vGap)
            val frontRect = RectF(startX, y, startX + cardW, y + cardH)
            canvas.drawBitmap(frontCropped, null, frontRect, null)
            canvas.drawRect(frontRect.left - 4f, frontRect.top - 4f, frontRect.right + 4f, frontRect.bottom + 4f, dashPaint)

            if (backCropped != null) {
                val bx = startX + cardW + hGap
                val backRect = RectF(bx, y, bx + cardW, y + cardH)
                canvas.drawBitmap(backCropped, null, backRect, null)
                canvas.drawRect(backRect.left - 4f, backRect.top - 4f, backRect.right + 4f, backRect.bottom + 4f, dashPaint)
            }
        }

        pdf.finishPage(page)
        val outFile = FileUtils.newOutputFile(context, prefix, "pdf", "ID_Print")
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    /** Generate Passport Photo Print Sheet (A4 or 4x6) with 6/8/12/24 copies. */
    fun createPassportSheetPdf(
        context: Context,
        photo: Bitmap,
        copies: Int,
        sheetType: String, // "A4" or "4x6"
        aspectRatio: Float // 3.5f/4.5f for Passport, 2.0f/2.5f for Stamp
    ): File {
        val cropped = cropToAspectRatio(photo, aspectRatio)
        val (pageW, pageH) = if (sheetType == "4x6") 1200 to 1800 else 1240 to 1754
        val cols = when {
            copies <= 6 -> 3
            copies <= 8 -> 4
            copies <= 12 -> 4
            else -> 6
        }
        val rows = ((copies + cols - 1) / cols).coerceAtLeast(1)
        val margin = 48f
        val gap = 24f

        val availW = pageW - margin * 2 - gap * (cols - 1)
        val availH = pageH - margin * 2 - 70f - gap * (rows - 1)
        val maxCellW = availW / cols
        val maxCellH = availH / rows

        val photoW: Float
        val photoH: Float
        if (maxCellW / maxCellH > aspectRatio) {
            photoH = maxCellH
            photoW = photoH * aspectRatio
        } else {
            photoW = maxCellW
            photoH = photoW / aspectRatio
        }

        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(175, 182, 198)
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }

        val gridW = cols * photoW + (cols - 1) * gap
        val startX = (pageW - gridW) / 2f
        val startY = 48f

        var placed = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (placed >= copies) break
                val left = startX + c * (photoW + gap)
                val top = startY + r * (photoH + gap)
                val dst = RectF(left, top, left + photoW, top + photoH)
                canvas.drawBitmap(cropped, null, dst, null)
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

    /** Compress bitmap to target file size in KB using binary search on JPEG quality (+ gentle scaling if needed). */
    fun compressToExactKb(context: Context, src: Bitmap, targetKb: Int, prefix: String = "Resized"): File {
        val targetBytes = targetKb.coerceIn(10, 2048) * 1024
        var working = src
        var bestBytes: ByteArray? = null

        repeat(4) {
            var low = 8
            var high = 98
            var localBest: ByteArray? = null
            while (low <= high) {
                val mid = (low + high) / 2
                val baos = ByteArrayOutputStream()
                working.compress(Bitmap.CompressFormat.JPEG, mid, baos)
                val bytes = baos.toByteArray()
                if (bytes.size <= targetBytes) {
                    localBest = bytes
                    low = mid + 1
                } else {
                    high = mid - 1
                }
            }
            if (localBest != null) {
                bestBytes = localBest
                if (abs(localBest.size - targetBytes) < targetBytes * 0.15) {
                    return writeBytes(context, bestBytes!!, prefix, "jpg", "Images")
                }
                return writeBytes(context, bestBytes!!, prefix, "jpg", "Images")
            }
            // Downscale by 20% and retry if even quality 8 was larger than targetKb
            val nw = (working.width * 0.8f).roundToInt().coerceAtLeast(160)
            val nh = (working.height * 0.8f).roundToInt().coerceAtLeast(160)
            working = Bitmap.createScaledBitmap(working, nw, nh, true)
        }

        val fallback = ByteArrayOutputStream().also {
            working.compress(Bitmap.CompressFormat.JPEG, 10, it)
        }.toByteArray()
        return writeBytes(context, bestBytes ?: fallback, prefix, "jpg", "Images")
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
