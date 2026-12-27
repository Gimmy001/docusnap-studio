package com.docusnap.studio.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import java.io.ByteArrayOutputStream
import java.nio.FloatBuffer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * High-performance, 100% offline dual-buffer pixel processing engine for Pro Background Eraser.
 * Supports:
 * - AI confidence mask cutout (smooth anti-aliased threshold around 0.5f)
 * - 8-way BFS flood-fill color eraser with Euclidean RGB distance & 1px feathering
 * - Edge-aware Magic Brush (localized BFS within radius stopping at Sobel/neighbor gradients)
 * - Precision Manual Brush with radial edge feather/softness
 * - Repair Brush copying exact original RGBA pixels back from immutable source buffer
 * - Memory-safe PNG-compressed Undo/Redo snapshot helpers
 */
object ProBgEraserEngine {

    /** Prepare an immutable ARGB_8888 source bitmap capped to [maxLongestEdge] px for 60fps editing. */
    fun prepareOriginalBitmap(src: Bitmap, maxLongestEdge: Int = 1600): Bitmap {
        val longest = max(src.width, src.height)
        val scaled = if (longest > maxLongestEdge) {
            val ratio = maxLongestEdge.toFloat() / longest.toFloat()
            val nw = (src.width * ratio).roundToInt().coerceAtLeast(1)
            val nh = (src.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(src, nw, nh, true)
        } else {
            src
        }
        return if (scaled.config == Bitmap.Config.ARGB_8888 && scaled.hasAlpha()) {
            scaled.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            scaled.copy(Bitmap.Config.ARGB_8888, true).apply {
                setHasAlpha(true)
            }
        }
    }

    /** Create a fresh mutable working buffer copy from [original]. */
    fun createWorkingCopy(original: Bitmap): Bitmap {
        return original.copy(Bitmap.Config.ARGB_8888, true).apply {
            setHasAlpha(true)
        }
    }

    /** Compress bitmap snapshot to lossless PNG bytes for compact Undo/Redo history storage. */
    fun compressSnapshot(bitmap: Bitmap): ByteArray {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
        return baos.toByteArray()
    }

    /** Restore mutable ARGB_8888 bitmap from compressed PNG snapshot bytes. */
    fun decodeSnapshot(bytes: ByteArray): Bitmap? {
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = true
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.also {
            it.setHasAlpha(true)
        }
    }

    /**
     * Apply ML Kit Subject Segmentation foreground confidence mask (`0f..1f`)
     * with crisp subject preservation (> 0.5f) and smooth anti-aliased edge feathering.
     */
    fun applyConfidenceMask(
        original: Bitmap,
        working: Bitmap,
        confidenceMask: FloatBuffer
    ) {
        val w = original.width
        val h = original.height
        val total = w * h
        val origPixels = IntArray(total)
        val outPixels = IntArray(total)
        original.getPixels(origPixels, 0, w, 0, 0, w, h)
        confidenceMask.rewind()

        val lowCutoff = 0.38f
        val highCutoff = 0.62f
        val span = highCutoff - lowCutoff

        for (i in 0 until total) {
            val conf = if (confidenceMask.hasRemaining()) confidenceMask.get() else 0f
            val px = origPixels[i]
            val srcA = Color.alpha(px)
            val newA = when {
                conf <= lowCutoff -> 0
                conf >= highCutoff -> srcA
                else -> (srcA * ((conf - lowCutoff) / span)).roundToInt().coerceIn(0, 255)
            }
            outPixels[i] = if (newA == 0) 0 else Color.argb(
                newA,
                Color.red(px),
                Color.green(px),
                Color.blue(px)
            )
        }
        working.setPixels(outPixels, 0, w, 0, 0, w, h)
    }

    /**
     * 8-Way BFS Flood-Fill Color Eraser:
     * Starting at ([startX], [startY]), erases all connected non-transparent pixels within
     * Euclidean RGB distance <= [threshold] with 1px soft anti-aliased border feathering.
     * Returns count of erased pixels.
     */
    fun autoFloodFillErase(
        working: Bitmap,
        startX: Int,
        startY: Int,
        threshold: Float
    ): Int {
        val w = working.width
        val h = working.height
        if (startX !in 0 until w || startY !in 0 until h) return 0

        val total = w * h
        val pixels = IntArray(total)
        working.getPixels(pixels, 0, w, 0, 0, w, h)

        val seedIdx = startY * w + startX
        val seedPx = pixels[seedIdx]
        if (Color.alpha(seedPx) < 12) return 0

        val r0 = Color.red(seedPx)
        val g0 = Color.green(seedPx)
        val b0 = Color.blue(seedPx)
        val thrSq = threshold * threshold
        val featherLimit = threshold * 1.32f
        val featherSq = featherLimit * featherLimit

        val visited = BooleanArray(total)
        val queue = IntArray(total)
        var head = 0
        var tail = 0

        visited[seedIdx] = true
        queue[tail++] = seedIdx
        var erasedCount = 0

        val dxs = intArrayOf(-1, 0, 1, -1, 1, -1, 0, 1)
        val dys = intArrayOf(-1, -1, -1, 0, 0, 1, 1, 1)

        while (head < tail) {
            val idx = queue[head++]
            val x = idx % w
            val y = idx / w
            val px = pixels[idx]
            val a = Color.alpha(px)
            if (a < 8) continue

            val dr = Color.red(px) - r0
            val dg = Color.green(px) - g0
            val db = Color.blue(px) - b0
            val distSq = (dr * dr + dg * dg + db * db).toFloat()

            if (distSq <= thrSq) {
                pixels[idx] = 0
                erasedCount++
                for (d in 0 until 8) {
                    val nx = x + dxs[d]
                    val ny = y + dys[d]
                    if (nx in 0 until w && ny in 0 until h) {
                        val nIdx = ny * w + nx
                        if (!visited[nIdx]) {
                            visited[nIdx] = true
                            queue[tail++] = nIdx
                        }
                    }
                }
            } else if (distSq <= featherSq) {
                // 1px soft anti-aliased edge feathering along flood border
                val dist = sqrt(distSq)
                val t = ((dist - threshold) / (featherLimit - threshold).coerceAtLeast(1f)).coerceIn(0f, 1f)
                val softA = (a * t).roundToInt().coerceIn(0, a)
                pixels[idx] = if (softA <= 4) 0 else Color.argb(
                    softA,
                    Color.red(px),
                    Color.green(px),
                    Color.blue(px)
                )
            }
        }

        if (erasedCount > 0) {
            working.setPixels(pixels, 0, w, 0, 0, w, h)
        }
        return erasedCount
    }

    /**
     * Magic (Edge-Aware Smart Brush):
     * Within circular brush radius [radiusPx] centered at ([centerX], [centerY]), runs a localized
     * 8-way BFS starting from center that matches center RGB within [threshold] and stops cleanly
     * at strong local gradient boundaries (hair, skin, clothing edges).
     */
    fun magicBrushErase(
        working: Bitmap,
        centerX: Int,
        centerY: Int,
        radiusPx: Float,
        threshold: Float,
        edgeSensitivity: Float = 55f
    ) {
        val w = working.width
        val h = working.height
        if (centerX !in 0 until w || centerY !in 0 until h) return

        val rInt = ceil(radiusPx).toInt().coerceAtLeast(4)
        val minX = max(0, centerX - rInt)
        val maxX = min(w - 1, centerX + rInt)
        val minY = max(0, centerY - rInt)
        val maxY = min(h - 1, centerY + rInt)
        val bw = maxX - minX + 1
        val bh = maxY - minY + 1
        if (bw <= 2 || bh <= 2) return

        val patch = IntArray(bw * bh)
        working.getPixels(patch, 0, bw, minX, minY, bw, bh)

        val localCx = centerX - minX
        val localCy = centerY - minY
        val seedIdx = localCy * bw + localCx
        val seedPx = patch[seedIdx]
        if (Color.alpha(seedPx) < 12) return

        val r0 = Color.red(seedPx)
        val g0 = Color.green(seedPx)
        val b0 = Color.blue(seedPx)
        val radiusSq = radiusPx * radiusPx
        val thrSq = threshold * threshold
        val featherLimit = threshold * 1.25f
        val featherSq = featherLimit * featherLimit

        fun localGradient(lx: Int, ly: Int): Float {
            val left = patch[ly * bw + max(0, lx - 1)]
            val right = patch[ly * bw + min(bw - 1, lx + 1)]
            val up = patch[max(0, ly - 1) * bw + lx]
            val down = patch[min(bh - 1, ly + 1) * bw + lx]
            val gx = abs(Color.red(right) - Color.red(left)) +
                abs(Color.green(right) - Color.green(left)) +
                abs(Color.blue(right) - Color.blue(left))
            val gy = abs(Color.red(down) - Color.red(up)) +
                abs(Color.green(down) - Color.green(up)) +
                abs(Color.blue(down) - Color.blue(up))
            return sqrt((gx * gx + gy * gy).toFloat()) / 3f
        }

        val total = bw * bh
        val visited = BooleanArray(total)
        val queue = IntArray(total)
        var head = 0
        var tail = 0
        visited[seedIdx] = true
        queue[tail++] = seedIdx

        val dxs = intArrayOf(-1, 0, 1, -1, 1, -1, 0, 1)
        val dys = intArrayOf(-1, -1, -1, 0, 0, 1, 1, 1)
        var changed = false

        while (head < tail) {
            val idx = queue[head++]
            val lx = idx % bw
            val ly = idx / bw
            val dxC = lx - localCx
            val dyC = ly - localCy
            if (dxC * dxC + dyC * dyC > radiusSq) continue

            val px = patch[idx]
            val a = Color.alpha(px)
            if (a < 8) continue

            val dr = Color.red(px) - r0
            val dg = Color.green(px) - g0
            val db = Color.blue(px) - b0
            val distSq = (dr * dr + dg * dg + db * db).toFloat()

            if (distSq <= thrSq) {
                patch[idx] = 0
                changed = true
                // Stop expanding past strong subject edges
                if (idx != seedIdx && localGradient(lx, ly) > edgeSensitivity) continue
                for (d in 0 until 8) {
                    val nx = lx + dxs[d]
                    val ny = ly + dys[d]
                    if (nx in 0 until bw && ny in 0 until bh) {
                        val nIdx = ny * bw + nx
                        if (!visited[nIdx]) {
                            visited[nIdx] = true
                            queue[tail++] = nIdx
                        }
                    }
                }
            } else if (distSq <= featherSq) {
                val dist = sqrt(distSq)
                val t = ((dist - threshold) / (featherLimit - threshold).coerceAtLeast(1f)).coerceIn(0f, 1f)
                val softA = (a * t).roundToInt().coerceIn(0, a)
                patch[idx] = if (softA <= 4) 0 else Color.argb(
                    softA,
                    Color.red(px),
                    Color.green(px),
                    Color.blue(px)
                )
                changed = true
            }
        }

        if (changed) {
            working.setPixels(patch, 0, bw, minX, minY, bw, bh)
        }
    }

    /**
     * Manual Precision Eraser Brush with configurable radial feather/softness (`0f..0.5f`).
     */
    fun manualBrushErase(
        working: Bitmap,
        centerX: Float,
        centerY: Float,
        radiusPx: Float,
        softnessFraction: Float
    ) {
        val w = working.width
        val h = working.height
        val r = radiusPx.coerceAtLeast(2f)
        val soft = softnessFraction.coerceIn(0f, 0.5f)
        val innerR = r * (1f - soft)

        val minX = max(0, floor(centerX - r).toInt())
        val maxX = min(w - 1, ceil(centerX + r).toInt())
        val minY = max(0, floor(centerY - r).toInt())
        val maxY = min(h - 1, ceil(centerY + r).toInt())
        val bw = maxX - minX + 1
        val bh = maxY - minY + 1
        if (bw <= 0 || bh <= 0) return

        val patch = IntArray(bw * bh)
        working.getPixels(patch, 0, bw, minX, minY, bw, bh)
        val rSq = r * r
        var changed = false

        for (ly in 0 until bh) {
            val py = minY + ly
            val dy = py - centerY
            val rowOff = ly * bw
            for (lx in 0 until bw) {
                val pxX = minX + lx
                val dx = pxX - centerX
                val dSq = dx * dx + dy * dy
                if (dSq > rSq) continue

                val idx = rowOff + lx
                val px = patch[idx]
                val a = Color.alpha(px)
                if (a == 0) continue

                val newA = if (soft <= 0.01f || dSq <= innerR * innerR) {
                    0
                } else {
                    val dist = sqrt(dSq)
                    val t = ((dist - innerR) / (r - innerR).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    (a * t * t).roundToInt().coerceIn(0, a)
                }
                patch[idx] = if (newA == 0) 0 else Color.argb(
                    newA,
                    Color.red(px),
                    Color.green(px),
                    Color.blue(px)
                )
                changed = true
            }
        }
        if (changed) {
            working.setPixels(patch, 0, bw, minX, minY, bw, bh)
        }
    }

    /**
     * Repair Brush: restores exact original RGBA pixels from [original] back onto [working].
     */
    fun repairBrushRestore(
        original: Bitmap,
        working: Bitmap,
        centerX: Float,
        centerY: Float,
        radiusPx: Float,
        softnessFraction: Float
    ) {
        val w = working.width
        val h = working.height
        val r = radiusPx.coerceAtLeast(2f)
        val soft = softnessFraction.coerceIn(0f, 0.5f)
        val innerR = r * (1f - soft)

        val minX = max(0, floor(centerX - r).toInt())
        val maxX = min(w - 1, ceil(centerX + r).toInt())
        val minY = max(0, floor(centerY - r).toInt())
        val maxY = min(h - 1, ceil(centerY + r).toInt())
        val bw = maxX - minX + 1
        val bh = maxY - minY + 1
        if (bw <= 0 || bh <= 0) return

        val origPatch = IntArray(bw * bh)
        val workPatch = IntArray(bw * bh)
        original.getPixels(origPatch, 0, bw, minX, minY, bw, bh)
        working.getPixels(workPatch, 0, bw, minX, minY, bw, bh)
        val rSq = r * r
        var changed = false

        for (ly in 0 until bh) {
            val py = minY + ly
            val dy = py - centerY
            val rowOff = ly * bw
            for (lx in 0 until bw) {
                val pxX = minX + lx
                val dx = pxX - centerX
                val dSq = dx * dx + dy * dy
                if (dSq > rSq) continue

                val idx = rowOff + lx
                val srcPx = origPatch[idx]
                val curPx = workPatch[idx]
                if (soft <= 0.01f || dSq <= innerR * innerR) {
                    workPatch[idx] = srcPx
                } else {
                    val dist = sqrt(dSq)
                    val strength = 1f - ((dist - innerR) / (r - innerR).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val outA = (Color.alpha(curPx) + (Color.alpha(srcPx) - Color.alpha(curPx)) * strength)
                        .roundToInt().coerceIn(0, 255)
                    val outR = (Color.red(curPx) + (Color.red(srcPx) - Color.red(curPx)) * strength)
                        .roundToInt().coerceIn(0, 255)
                    val outG = (Color.green(curPx) + (Color.green(srcPx) - Color.green(curPx)) * strength)
                        .roundToInt().coerceIn(0, 255)
                    val outB = (Color.blue(curPx) + (Color.blue(srcPx) - Color.blue(curPx)) * strength)
                        .roundToInt().coerceIn(0, 255)
                    workPatch[idx] = Color.argb(outA, outR, outG, outB)
                }
                changed = true
            }
        }
        if (changed) {
            working.setPixels(workPatch, 0, bw, minX, minY, bw, bh)
        }
    }
}
