package com.docusnap.studio.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

data class InvoiceItem(
    val description: String,
    val quantity: Int,
    val unitPrice: Double
)

object PdfProcessor {

    /** Permanently unlock a password-protected PDF (e.g., e-Aadhaar, bank statement). */
    fun unlockPdf(context: Context, uri: Uri, password: String): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "pdf")
        try {
            PDDocument.load(temp, password).use { doc ->
                doc.isAllSecurityToBeRemoved = true
                val out = FileUtils.newOutputFile(context, "Unlocked", "pdf", "PDFs")
                doc.save(out)
                return out
            }
        } finally {
            temp.delete()
        }
    }

    /** Protect/encrypt a PDF with a user password. */
    fun lockPdf(context: Context, uri: Uri, password: String): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "pdf")
        try {
            PDDocument.load(temp).use { doc ->
                val ap = AccessPermission()
                val spp = StandardProtectionPolicy(password, password, ap).apply {
                    encryptionKeyLength = 128
                }
                doc.protect(spp)
                val out = FileUtils.newOutputFile(context, "Protected", "pdf", "PDFs")
                doc.save(out)
                return out
            }
        } finally {
            temp.delete()
        }
    }

    /** Merge multiple PDF URIs into one single PDF. */
    fun mergePdfs(context: Context, uris: List<Uri>): File {
        val temps = mutableListOf<File>()
        try {
            val merger = PDFMergerUtility()
            val out = FileUtils.newOutputFile(context, "Merged", "pdf", "PDFs")
            merger.destinationFileName = out.absolutePath
            uris.forEach { uri ->
                val t = FileUtils.copyUriToTempFile(context, uri, "pdf")
                temps.add(t)
                merger.addSource(t)
            }
            merger.mergeDocuments(MemoryUsageSetting.setupMainMemoryOnly())
            return out
        } finally {
            temps.forEach { it.delete() }
        }
    }

    /** Extract selected pages from a PDF using 1-based range string like "1,3-5". */
    fun splitPdf(context: Context, uri: Uri, pageSpec: String): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "pdf")
        try {
            PDDocument.load(temp).use { src ->
                val selected = parsePageSpec(pageSpec, src.numberOfPages)
                require(selected.isNotEmpty()) { "Enter valid page numbers (1 to ${src.numberOfPages})" }
                PDDocument().use { dst ->
                    selected.forEach { pageNum ->
                        dst.importPage(src.getPage(pageNum - 1))
                    }
                    val out = FileUtils.newOutputFile(context, "Extracted", "pdf", "PDFs")
                    dst.save(out)
                    return out
                }
            }
        } finally {
            temp.delete()
        }
    }

    /** Rotate all pages and/or reorder by comma-separated 1-based indices. */
    fun rotateAndReorderPdf(context: Context, uri: Uri, rotateDegrees: Int, orderSpec: String): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "pdf")
        try {
            PDDocument.load(temp).use { src ->
                val order = if (orderSpec.isBlank()) {
                    (1..src.numberOfPages).toList()
                } else {
                    parsePageSpec(orderSpec, src.numberOfPages)
                }
                require(order.isNotEmpty()) { "Invalid page order" }
                PDDocument().use { dst ->
                    order.forEach { pageNum ->
                        val imported = dst.importPage(src.getPage(pageNum - 1))
                        val newRot = (imported.rotation + rotateDegrees) % 360
                        imported.rotation = if (newRot < 0) newRot + 360 else newRot
                    }
                    val out = FileUtils.newOutputFile(context, "Rotated_Reordered", "pdf", "PDFs")
                    dst.save(out)
                    return out
                }
            }
        } finally {
            temp.delete()
        }
    }

    /**
     * Vector-preserving PDF compression (never converts pages to flat images):
     * - Keeps all text, fonts, lines, shapes, and vector QR codes 100% sharp & selectable.
     * - Strips bloated XMP metadata and extra catalog info.
     * - Re-optimizes only embedded raster images inside pages when beneficial.
     */
    fun compressPdf(context: Context, uri: Uri, quality: Float = 0.78f, scaleFactor: Float = 1.2f): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "pdf")
        val maxImgDim = when {
            scaleFactor >= 1.45f -> 2200
            scaleFactor >= 1.2f -> 1800
            scaleFactor >= 1.0f -> 1400
            scaleFactor >= 0.85f -> 1100
            else -> 850
        }
        val jpegQ = quality.coerceIn(0.32f, 0.94f)
        try {
            val out = FileUtils.newOutputFile(context, "Compressed", "pdf", "PDFs")
            PDDocument.load(temp, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                // Strip heavy optional metadata streams without touching document content
                try {
                    doc.documentCatalog.metadata = null
                    doc.documentInformation?.let { info ->
                        info.creator = null
                        info.producer = null
                        info.keywords = null
                    }
                } catch (_: Exception) {}

                val optimizedRefs = HashMap<com.tom_roush.pdfbox.cos.COSBase, PDImageXObject>()
                for (page in doc.pages) {
                    val resources = page.resources ?: continue
                    val names = resources.xObjectNames?.toList().orEmpty()
                    for (name in names) {
                        val xObj = try {
                            resources.getXObject(name)
                        } catch (_: Exception) {
                            continue
                        }
                        if (xObj !is PDImageXObject) continue
                        val cosObj = xObj.cosObject
                        val cached = optimizedRefs[cosObj]
                        if (cached != null) {
                            resources.put(name, cached)
                            continue
                        }
                        val imgW = xObj.width
                        val imgH = xObj.height
                        // Skip tiny logos/icons so text, stamps & crisp QR images stay untouched
                        if (imgW < 200 && imgH < 200) continue
                        // Skip images with soft transparency masks so transparent signatures stay clean
                        if (xObj.softMask != null || xObj.mask != null) continue

                        val srcBmp = try {
                            xObj.image
                        } catch (_: Exception) {
                            continue
                        } ?: continue

                        // Keep transparent stamps/signatures intact so JPEG never paints black backgrounds
                        if (srcBmp.hasAlpha()) {
                            srcBmp.recycle()
                            continue
                        }

                        val largest = maxOf(srcBmp.width, srcBmp.height)
                        val scaledBmp = if (largest > maxImgDim) {
                            val ratio = maxImgDim.toFloat() / largest.toFloat()
                            val nw = (srcBmp.width * ratio).toInt().coerceAtLeast(1)
                            val nh = (srcBmp.height * ratio).toInt().coerceAtLeast(1)
                            Bitmap.createScaledBitmap(srcBmp, nw, nh, true).also {
                                if (it !== srcBmp) srcBmp.recycle()
                            }
                        } else {
                            srcBmp
                        }

                        val replacement = try {
                            JPEGFactory.createFromImage(doc, scaledBmp, jpegQ)
                        } catch (_: Exception) {
                            scaledBmp.recycle()
                            continue
                        }
                        scaledBmp.recycle()
                        resources.put(name, replacement)
                        optimizedRefs[cosObj] = replacement
                    }
                }

                doc.save(out)
            }
            // Never return a bloated file if original was already smaller
            return if (out.exists() && out.length() > temp.length()) {
                temp.copyTo(out, overwrite = true)
                out
            } else {
                out
            }
        } finally {
            temp.delete()
        }
    }

    /** Iteratively optimize PDF using vector-preserving passes to get close to targetKb without blurring text. */
    fun compressPdfToTargetKb(context: Context, uri: Uri, targetKb: Int): File {
        val targetBytes = targetKb.coerceIn(20, 50_000) * 1024L
        val attempts = listOf(
            0.92f to 1.5f,
            0.80f to 1.25f,
            0.65f to 1.05f,
            0.50f to 0.9f,
            0.36f to 0.72f
        )
        var bestFile: File? = null
        for ((q, s) in attempts) {
            val candidate = compressPdf(context, uri, q, s)
            if (bestFile == null || candidate.length() < bestFile.length()) {
                bestFile?.delete()
                bestFile = candidate
            } else {
                candidate.delete()
            }
            if (bestFile.length() <= targetBytes) {
                return bestFile
            }
        }
        return bestFile ?: compressPdf(context, uri, 0.50f, 0.9f)
    }

    /** Convert multiple images into a crisp 300 DPI A4 PDF document. */
    fun imagesToPdf(context: Context, uris: List<Uri>, prefix: String = "Images_to_PDF"): File {
        PDDocument().use { doc ->
            uris.forEach { uri ->
                val bmp = FileUtils.decodeBitmap(context, uri, maxDim = 2480) ?: return@forEach
                val pageRect = PDRectangle.A4
                val page = PDPage(pageRect)
                doc.addPage(page)

                val margin = 20f
                val maxW = pageRect.width - margin * 2
                val maxH = pageRect.height - margin * 2
                val scale = min(maxW / bmp.width, maxH / bmp.height)
                val drawW = bmp.width * scale
                val drawH = bmp.height * scale
                val x = (pageRect.width - drawW) / 2f
                val y = (pageRect.height - drawH) / 2f

                val pdImg = JPEGFactory.createFromImage(doc, bmp, 0.94f)
                PDPageContentStream(doc, page).use { cs ->
                    cs.drawImage(pdImg, x, y, drawW, drawH)
                }
                bmp.recycle()
            }
            val out = FileUtils.newOutputFile(context, prefix, "pdf", "PDFs")
            doc.save(out)
            return out
        }
    }

    /** Render all pages of a PDF into HD PNG or JPG image files. */
    fun pdfToImages(context: Context, uri: Uri, format: String = "png", scale: Float = 2.0f): List<File> {
        val temp = FileUtils.copyUriToTempFile(context, uri, "pdf")
        val results = mutableListOf<File>()
        try {
            ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            val bmp = Bitmap.createBitmap(
                                (page.width * scale).toInt(),
                                (page.height * scale).toInt(),
                                Bitmap.Config.ARGB_8888
                            )
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val ext = if (format.equals("jpg", true)) "jpg" else "png"
                            val outFile = FileUtils.newOutputFile(context, "Page_${i + 1}", ext, "Images")
                            val cf = if (ext == "jpg") Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
                            FileOutputStream(outFile).use { bmp.compress(cf, 94, it) }
                            bmp.recycle()
                            results.add(outFile)
                        }
                    }
                }
            }
        } finally {
            temp.delete()
        }
        return results
    }

    /** Add text watermark and/or bottom-center page numbers to every page. */
    fun addWatermarkAndPageNumbers(
        context: Context,
        uri: Uri,
        watermarkText: String,
        addPageNumbers: Boolean
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "pdf")
        try {
            PDDocument.load(temp).use { doc ->
                val total = doc.numberOfPages
                for (i in 0 until total) {
                    val page = doc.getPage(i)
                    val box = page.mediaBox
                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        if (watermarkText.isNotBlank()) {
                            val gs = PDExtendedGraphicsState().apply {
                                nonStrokingAlphaConstant = 0.22f
                            }
                            cs.setGraphicsStateParameters(gs)
                            cs.beginText()
                            cs.setFont(PDType1Font.HELVETICA_BOLD, 42f)
                            cs.setNonStrokingColor(63, 81, 181)
                            val cx = box.width * 0.22f
                            val cy = box.height * 0.35f
                            cs.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(35.0), cx, cy))
                            cs.showText(watermarkText)
                            cs.endText()
                        }

                        if (addPageNumbers) {
                            val gsFull = PDExtendedGraphicsState().apply {
                                nonStrokingAlphaConstant = 0.85f
                            }
                            cs.setGraphicsStateParameters(gsFull)
                            cs.beginText()
                            cs.setFont(PDType1Font.HELVETICA, 11f)
                            cs.setNonStrokingColor(70, 75, 95)
                            cs.newLineAtOffset(box.width / 2f - 28f, 18f)
                            cs.showText("Page ${i + 1} of $total")
                            cs.endText()
                        }
                    }
                }
                val out = FileUtils.newOutputFile(context, "Watermarked", "pdf", "PDFs")
                doc.save(out)
                return out
            }
        } finally {
            temp.delete()
        }
    }

    /** Stamp a transparent E-Signature bitmap onto a chosen PDF page with rotation & stretch support. */
    fun stampSignatureOnPdf(
        context: Context,
        uri: Uri,
        signatureBitmap: Bitmap,
        pageIndexZeroBased: Int,
        xPercent: Float,
        yPercent: Float,
        widthPercent: Float = 0.28f,
        heightRatioScale: Float = 1f,
        rotationDegrees: Float = 0f
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "pdf")
        try {
            val readySig = if (rotationDegrees != 0f) {
                ImageProcessor.rotateBitmap(signatureBitmap, rotationDegrees)
            } else {
                signatureBitmap
            }
            PDDocument.load(temp).use { doc ->
                val idx = pageIndexZeroBased.coerceIn(0, doc.numberOfPages - 1)
                val page = doc.getPage(idx)
                val box = page.mediaBox
                val drawW = box.width * widthPercent.coerceIn(0.08f, 0.75f)
                val ratio = (readySig.height.toFloat() / readySig.width.coerceAtLeast(1)) * heightRatioScale.coerceIn(0.35f, 2.5f)
                val drawH = drawW * ratio
                val x = (box.width - drawW) * xPercent.coerceIn(0f, 1f)
                val y = (box.height - drawH) * (1f - yPercent.coerceIn(0f, 1f))

                val pdImg = LosslessFactory.createFromImage(doc, readySig)
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.drawImage(pdImg, x, y, drawW, drawH)
                }
                val out = FileUtils.newOutputFile(context, "Signed", "pdf", "PDFs")
                doc.save(out)
                return out
            }
        } finally {
            temp.delete()
        }
    }

    /** Redact / permanently mask a rectangle on a PDF page by flattening + blacking out the region. */
    fun redactPdfPage(
        context: Context,
        uri: Uri,
        pageIndexZeroBased: Int,
        rectsNormalized: List<RectF> // 0f..1f coordinates relative to page
    ): File {
        val temp = FileUtils.copyUriToTempFile(context, uri, "pdf")
        try {
            ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    PDDocument().use { outDoc ->
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { page ->
                                val scale = 2.0f
                                val bmp = Bitmap.createBitmap(
                                    (page.width * scale).toInt(),
                                    (page.height * scale).toInt(),
                                    Bitmap.Config.ARGB_8888
                                )
                                val canvas = Canvas(bmp)
                                canvas.drawColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                if (i == pageIndexZeroBased) {
                                    val maskPaint = Paint().apply {
                                        color = Color.BLACK
                                        style = Paint.Style.FILL
                                    }
                                    rectsNormalized.forEach { r ->
                                        canvas.drawRect(
                                            r.left * bmp.width,
                                            r.top * bmp.height,
                                            r.right * bmp.width,
                                            r.bottom * bmp.height,
                                            maskPaint
                                        )
                                    }
                                }

                                val pdPage = PDPage(PDRectangle(page.width.toFloat(), page.height.toFloat()))
                                outDoc.addPage(pdPage)
                                val pdImg = JPEGFactory.createFromImage(outDoc, bmp, 0.88f)
                                PDPageContentStream(outDoc, pdPage).use { cs ->
                                    cs.drawImage(pdImg, 0f, 0f, pdPage.mediaBox.width, pdPage.mediaBox.height)
                                }
                                bmp.recycle()
                            }
                        }
                        val out = FileUtils.newOutputFile(context, "Redacted_Masked", "pdf", "PDFs")
                        outDoc.save(out)
                        return out
                    }
                }
            }
        } finally {
            temp.delete()
        }
    }

    /** Render a single PDF page preview bitmap (for Reader, Slicer, Signer, Redactor). */
    fun renderPagePreview(context: Context, uri: Uri, pageIndex: Int, scale: Float = 1.6f): Pair<Bitmap, Int>? {
        val temp = FileUtils.copyUriToTempFile(context, uri, "pdf")
        return try {
            ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount == 0) return null
                    val idx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(idx).use { page ->
                        val rawW = (page.width * scale).toInt().coerceAtLeast(300)
                        val rawH = (page.height * scale).toInt().coerceAtLeast(300)
                        val maxDim = 2600f
                        val clampFactor = minOf(1f, maxDim / maxOf(rawW, rawH).toFloat())
                        val outW = (rawW * clampFactor).toInt().coerceAtLeast(300)
                        val outH = (rawH * clampFactor).toInt().coerceAtLeast(300)
                        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp to renderer.pageCount
                    }
                }
            }
        } catch (_: Exception) {
            null
        } finally {
            temp.delete()
        }
    }

    /** Create a crisp A4 Invoice / Receipt PDF completely offline. */
    fun createInvoicePdf(
        context: Context,
        businessName: String,
        customerName: String,
        invoiceNo: String,
        dateStr: String,
        items: List<InvoiceItem>,
        gstPercent: Double,
        notes: String
    ): File {
        val pdf = PdfDocument()
        val pageW = 1240
        val pageH = 1754
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val headerBg = Paint().apply { color = Color.rgb(63, 81, 181) }
        canvas.drawRect(0f, 0f, pageW.toFloat(), 190f, headerBg)

        val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            isFakeBoldText = true
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 226, 255)
            textSize = 24f
        }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 35, 55)
            textSize = 24f
        }
        val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(25, 32, 60)
            textSize = 25f
            isFakeBoldText = true
        }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(110, 120, 145)
            textSize = 20f
        }
        val linePaint = Paint().apply {
            color = Color.rgb(215, 222, 238)
            strokeWidth = 2f
        }

        canvas.drawText(businessName.ifBlank { "My Business" }, 64f, 92f, whiteTitle)
        canvas.drawText("TAX INVOICE / RECEIPT", 64f, 140f, whiteSub)
        canvas.drawText("No: $invoiceNo", pageW - 320f, 92f, whiteSub)
        canvas.drawText("Date: $dateStr", pageW - 320f, 134f, whiteSub)

        canvas.drawText("Bill To:", 64f, 260f, muted)
        canvas.drawText(customerName.ifBlank { "Walk-in Customer" }, 64f, 298f, bold)

        var y = 370f
        val tableHeaderBg = Paint().apply { color = Color.rgb(238, 241, 252) }
        canvas.drawRect(64f, y - 34f, pageW - 64f, y + 18f, tableHeaderBg)
        canvas.drawText("Description", 82f, y, bold)
        canvas.drawText("Qty", 760f, y, bold)
        canvas.drawText("Rate", 880f, y, bold)
        canvas.drawText("Amount", 1040f, y, bold)
        y += 58f

        var subtotal = 0.0
        items.forEach { item ->
            val amt = item.quantity * item.unitPrice
            subtotal += amt
            canvas.drawText(item.description.take(40), 82f, y, body)
            canvas.drawText(item.quantity.toString(), 765f, y, body)
            canvas.drawText(String.format("%.2f", item.unitPrice), 880f, y, body)
            canvas.drawText(String.format("%.2f", amt), 1040f, y, body)
            y += 20f
            canvas.drawLine(64f, y, pageW - 64f, y, linePaint)
            y += 38f
        }

        val tax = subtotal * (gstPercent / 100.0)
        val total = subtotal + tax
        y += 24f
        canvas.drawText("Subtotal:", 830f, y, body)
        canvas.drawText(String.format("Rs. %.2f", subtotal), 1005f, y, body)
        y += 42f
        if (gstPercent > 0) {
            canvas.drawText("GST (${gstPercent}%):", 830f, y, body)
            canvas.drawText(String.format("Rs. %.2f", tax), 1005f, y, body)
            y += 46f
        }
        canvas.drawLine(810f, y - 22f, pageW - 64f, y - 22f, linePaint)
        bold.textSize = 30f
        bold.color = Color.rgb(63, 81, 181)
        canvas.drawText("TOTAL:", 830f, y + 18f, bold)
        canvas.drawText(String.format("Rs. %.2f", total), 1000f, y + 18f, bold)

        if (notes.isNotBlank()) {
            canvas.drawText("Notes:", 64f, y + 120f, muted)
            canvas.drawText(notes.take(80), 64f, y + 158f, body)
        }

        pdf.finishPage(page)
        val out = FileUtils.newOutputFile(context, "Invoice_${invoiceNo}", "pdf", "Invoices")
        FileOutputStream(out).use { pdf.writeTo(it) }
        pdf.close()
        return out
    }

    private fun parsePageSpec(spec: String, maxPages: Int): List<Int> {
        val result = mutableListOf<Int>()
        spec.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { part ->
            if (part.contains("-")) {
                val bounds = part.split("-").mapNotNull { it.trim().toIntOrNull() }
                if (bounds.size == 2) {
                    val start = bounds[0].coerceIn(1, maxPages)
                    val end = bounds[1].coerceIn(1, maxPages)
                    if (start <= end) {
                        for (p in start..end) result.add(p)
                    } else {
                        for (p in start downTo end) result.add(p)
                    }
                }
            } else {
                part.toIntOrNull()?.let { p ->
                    if (p in 1..maxPages) result.add(p)
                }
            }
        }
        return result
    }
}
