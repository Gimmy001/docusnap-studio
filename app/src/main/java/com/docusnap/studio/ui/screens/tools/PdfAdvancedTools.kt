package com.docusnap.studio.ui.screens.tools

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.docusnap.studio.ui.components.ErrorBanner
import com.docusnap.studio.ui.components.FullScreenSignaturePadDialog
import com.docusnap.studio.ui.components.GallerySignatureDialog
import com.docusnap.studio.ui.components.GlassCard
import com.docusnap.studio.ui.components.MultiSaveResultCard
import com.docusnap.studio.ui.components.PdfMetaPreviewCard
import com.docusnap.studio.ui.components.PickerActionButton
import com.docusnap.studio.ui.components.ResultFileCard
import com.docusnap.studio.ui.components.ToolScaffold
import com.docusnap.studio.utils.FileUtils
import com.docusnap.studio.utils.PdfProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// Tool 13: PDF to HD Images (with Preview & Save All to Gallery)
@Composable
fun PdfToImagesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var sizeBytes by remember { mutableLongStateOf(0L) }
    var pageCount by remember { mutableIntStateOf(0) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var format by remember { mutableStateOf("PNG") }
    var processing by remember { mutableStateOf(false) }
    var outputs by remember { mutableStateOf<List<File>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            uri = picked
            fileName = FileUtils.getDisplayName(context, picked)
            outputs = emptyList()
            error = null
            scope.launch(Dispatchers.IO) {
                val sz = FileUtils.getUriSizeBytes(context, picked)
                val res = PdfProcessor.renderPagePreview(context, picked, 0, 0.8f)
                withContext(Dispatchers.Main) {
                    sizeBytes = sz
                    previewBitmap = res?.first
                    pageCount = res?.second ?: 0
                }
            }
        }
    }

    ToolScaffold("PDF to HD Images", "Export every PDF page as crisp PNG/JPG", onBack, processing, "Rendering HD pages...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "Pick PDF" else fileName,
                icon = Icons.Outlined.Image,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
            PdfMetaPreviewCard(fileName, previewBitmap, pageCount, sizeBytes)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("PNG", "JPG").forEach { fmt ->
                    FilterChip(selected = format == fmt, onClick = { format = fmt }, label = { Text(fmt) })
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val target = uri ?: run { error = "Pick a PDF first."; return@Button }
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        try {
                            val list = PdfProcessor.pdfToImages(context, target, format.lowercase(), scale = 3.2f)
                            withContext(Dispatchers.Main) { outputs = list }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) { error = e.message ?: "Failed to export images" }
                        } finally {
                            withContext(Dispatchers.Main) { processing = false }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Export 300 DPI Pages as $format") }
        }
        error?.let { ErrorBanner(it) }
        MultiSaveResultCard(files = outputs, label = "300 DPI Images Exported")
    }
}

// Tools 19 & 20: Rotate PDF Pages / Reorder & Delete PDF Pages
@Composable
fun PdfRotateReorderScreen(
    onBack: () -> Unit,
    screenTitle: String = "Rotate PDF Pages",
    defaultRotation: Int = 90
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var sizeBytes by remember { mutableLongStateOf(0L) }
    var pageCount by remember { mutableIntStateOf(0) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var rotation by remember { mutableIntStateOf(defaultRotation) }
    var orderSpec by remember { mutableStateOf("") }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            uri = picked
            fileName = FileUtils.getDisplayName(context, picked)
            resultFile = null
            error = null
            scope.launch(Dispatchers.IO) {
                val sz = FileUtils.getUriSizeBytes(context, picked)
                val res = PdfProcessor.renderPagePreview(context, picked, 0, 0.8f)
                withContext(Dispatchers.Main) {
                    sizeBytes = sz
                    previewBitmap = res?.first
                    pageCount = res?.second ?: 0
                }
            }
        }
    }

    ToolScaffold(screenTitle, "Rotate pages & rearrange/drop order (e.g. 2,1,3)", onBack, processing, "Updating PDF...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "Pick PDF" else fileName,
                icon = Icons.Outlined.RotateRight,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
            PdfMetaPreviewCard(fileName, previewBitmap, pageCount, sizeBytes)
            Spacer(Modifier.height(10.dp))
            Text("Rotate Angle", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 90, 180, 270).forEach { deg ->
                    FilterChip(selected = rotation == deg, onClick = { rotation = deg }, label = { Text("${deg}°") })
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = orderSpec,
                onValueChange = { orderSpec = it },
                label = { Text(if (pageCount > 0) "New Order / Keep Only (1–$pageCount, e.g. 1,3)" else "New Page Order (blank = keep all)") },
                placeholder = { Text("e.g. 3,1,2") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val target = uri ?: run { error = "Pick a PDF first."; return@Button }
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        try {
                            val out = PdfProcessor.rotateAndReorderPdf(context, target, rotation, orderSpec)
                            withContext(Dispatchers.Main) { resultFile = out }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) { error = e.message ?: "Failed to update PDF" }
                        } finally {
                            withContext(Dispatchers.Main) { processing = false }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Apply & Prepare PDF") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Updated PDF Ready") }
    }
}

// Tools 21 & 22: Add Page Numbers / Add Text Watermark
@Composable
fun PdfWatermarkScreen(
    onBack: () -> Unit,
    screenTitle: String = "Watermark & Pages",
    defaultWatermark: String = "CONFIDENTIAL",
    defaultAddPageNumbers: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var sizeBytes by remember { mutableLongStateOf(0L) }
    var pageCount by remember { mutableIntStateOf(0) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var watermark by remember { mutableStateOf(defaultWatermark) }
    var addPageNums by remember { mutableStateOf(defaultAddPageNumbers) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            uri = picked
            fileName = FileUtils.getDisplayName(context, picked)
            resultFile = null
            error = null
            scope.launch(Dispatchers.IO) {
                val sz = FileUtils.getUriSizeBytes(context, picked)
                val res = PdfProcessor.renderPagePreview(context, picked, 0, 0.8f)
                withContext(Dispatchers.Main) {
                    sizeBytes = sz
                    previewBitmap = res?.first
                    pageCount = res?.second ?: 0
                }
            }
        }
    }

    ToolScaffold(screenTitle, "Stamp diagonal watermark & bottom page numbers", onBack, processing, "Stamping PDF...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "Pick PDF" else fileName,
                icon = Icons.Outlined.TextFields,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
            PdfMetaPreviewCard(fileName, previewBitmap, pageCount, sizeBytes)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = watermark,
                onValueChange = { watermark = it },
                label = { Text("Watermark Text (blank = none)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Add Bottom Page Numbers", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = addPageNums, onCheckedChange = { addPageNums = it })
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val target = uri ?: run { error = "Pick a PDF first."; return@Button }
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        try {
                            val out = PdfProcessor.addWatermarkAndPageNumbers(context, target, watermark, addPageNums)
                            withContext(Dispatchers.Main) { resultFile = out }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) { error = e.message ?: "Failed to watermark PDF" }
                        } finally {
                            withContext(Dispatchers.Main) { processing = false }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Stamp & Save PDF") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Watermarked PDF Ready") }
    }
}

// Tool 16: E-Signature on PDF — Full-Screen 9:16 Pad + Gallery BG Remover + PixelLab 3-Handle Transform
@Composable
fun PdfSignScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }

    var signatureBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingGallerySig by remember { mutableStateOf<Bitmap?>(null) }
    var showFullPad by remember { mutableStateOf(false) }

    // Transform state on PDF page
    var xPercent by remember { mutableFloatStateOf(0.65f) }
    var yPercent by remember { mutableFloatStateOf(0.80f) }
    var sigWidthPercent by remember { mutableFloatStateOf(0.28f) }
    var sigHeightRatioScale by remember { mutableFloatStateOf(1.0f) }
    var sigRotationDegrees by remember { mutableFloatStateOf(0f) }

    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun loadPage(target: Uri, idx: Int) {
        processing = true
        scope.launch(Dispatchers.IO) {
            val res = PdfProcessor.renderPagePreview(context, target, idx, scale = 1.6f)
            withContext(Dispatchers.Main) {
                processing = false
                if (res != null) {
                    pageBitmap = res.first
                    pageCount = res.second
                    pageIndex = idx.coerceIn(0, (res.second - 1).coerceAtLeast(0))
                } else {
                    error = "Could not load PDF (unlock it first if password protected)."
                }
            }
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            uri = picked
            fileName = FileUtils.getDisplayName(context, picked)
            resultFile = null
            error = null
            loadPage(picked, 0)
        }
    }

    val sigGalleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { picked ->
        if (picked != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = FileUtils.decodeBitmap(context, picked, 1400)
                withContext(Dispatchers.Main) {
                    if (bmp != null) pendingGallerySig = bmp
                }
            }
        }
    }

    if (showFullPad) {
        FullScreenSignaturePadDialog(
            onDismiss = { showFullPad = false },
            onDone = { bmp ->
                signatureBitmap = bmp
                sigWidthPercent = 0.28f
                sigHeightRatioScale = 1f
                sigRotationDegrees = 0f
                showFullPad = false
            }
        )
    }

    pendingGallerySig?.let { raw ->
        GallerySignatureDialog(
            source = raw,
            onDismiss = { pendingGallerySig = null },
            onDone = { cleanBmp ->
                signatureBitmap = cleanBmp
                sigWidthPercent = 0.28f
                sigHeightRatioScale = 1f
                sigRotationDegrees = 0f
                pendingGallerySig = null
            }
        )
    }

    ToolScaffold(
        title = "E-Signature on PDF",
        subtitle = "Full-screen pad, gallery BG remover & live transform",
        onBack = onBack,
        isProcessing = processing,
        processingLabel = "Stamping signature..."
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "1. Pick PDF to Sign" else fileName,
                icon = Icons.Outlined.Draw,
                onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
            Spacer(Modifier.height(10.dp))
            Text("2. Create or Import Signature", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { showFullPad = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Outlined.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open Signature Pad", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { sigGalleryPicker.launch("image/*") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Signature", maxLines = 1)
                }
            }
            signatureBitmap?.let { sig ->
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFF3F5FB))
                        .border(1.dp, Color(0xFFD0D7EC), RoundedCornerShape(10.dp))
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = sig.asImageBitmap(),
                        contentDescription = "Active signature",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }

        pageBitmap?.let { bmp ->
            val aspect = (bmp.width.toFloat() / bmp.height.toFloat()).coerceIn(0.55f, 1.8f)
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "3. Position & Transform on Page ${pageIndex + 1} / $pageCount",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    "Drag box to move • Bottom-left dot: scale • Right dot: width • Bottom arc: rotate",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF141824)),
                    contentAlignment = Alignment.Center
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .aspectRatio(aspect)
                            .fillMaxSize()
                    ) {
                        val bw = constraints.maxWidth.toFloat()
                        val bh = constraints.maxHeight.toFloat()
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "PDF page preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.FillBounds
                        )
                        signatureBitmap?.let { sig ->
                            val sigAspect = (sig.width.toFloat() / sig.height.coerceAtLeast(1).toFloat()).coerceIn(0.4f, 6f)
                            val drawW = (bw * sigWidthPercent).coerceIn(40f, bw * 0.85f)
                            val drawH = ((drawW / sigAspect) * sigHeightRatioScale).coerceIn(24f, bh * 0.65f)
                            val posX = (bw - drawW) * xPercent.coerceIn(0f, 1f)
                            val posY = (bh - drawH) * yPercent.coerceIn(0f, 1f)

                            // PixelLab-style transform wrapper
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .graphicsLayer {
                                        translationX = posX
                                        translationY = posY
                                        rotationZ = sigRotationDegrees
                                    }
                                    .pointerInput(sigWidthPercent, sigHeightRatioScale, sigRotationDegrees) {
                                        detectDragGestures { change, drag ->
                                            change.consume()
                                            val rad = Math.toRadians(sigRotationDegrees.toDouble())
                                            val cosA = cos(rad).toFloat()
                                            val sinA = sin(rad).toFloat()
                                            val worldDx = drag.x * cosA - drag.y * sinA
                                            val worldDy = drag.x * sinA + drag.y * cosA
                                            val availW = (bw - drawW).coerceAtLeast(1f)
                                            val availH = (bh - drawH).coerceAtLeast(1f)
                                            xPercent = (xPercent + worldDx / availW).coerceIn(0f, 1f)
                                            yPercent = (yPercent + worldDy / availH).coerceIn(0f, 1f)
                                        }
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width((drawW / context.resources.displayMetrics.density).dp)
                                        .height((drawH / context.resources.displayMetrics.density).dp)
                                        .border(1.8.dp, Color(0xFF3F51B5), RoundedCornerShape(4.dp))
                                ) {
                                    Image(
                                        bitmap = sig.asImageBitmap(),
                                        contentDescription = "Signature preview",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.FillBounds
                                    )
                                }

                                // 1) Bottom-left corner blue/white dot: Proportional Zoom / Scale
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .size(26.dp)
                                        .graphicsLayer {
                                            translationX = -10.dp.toPx()
                                            translationY = 10.dp.toPx()
                                        }
                                        .background(Color(0xFF2196F3), CircleShape)
                                        .border(2.dp, Color.White, CircleShape)
                                        .pointerInput(Unit) {
                                            detectDragGestures { change, drag ->
                                                change.consume()
                                                val delta = (drag.y - drag.x) / bw
                                                sigWidthPercent = (sigWidthPercent + delta).coerceIn(0.10f, 0.72f)
                                            }
                                        }
                                )

                                // 2) Right-center white dot: Horizontal Width Stretch / Compress
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .size(22.dp)
                                        .graphicsLayer {
                                            translationX = 11.dp.toPx()
                                        }
                                        .background(Color.White, CircleShape)
                                        .border(2.dp, Color(0xFF3F51B5), CircleShape)
                                        .pointerInput(Unit) {
                                            detectDragGestures { change, drag ->
                                                change.consume()
                                                val dw = drag.x / bw
                                                val oldW = sigWidthPercent
                                                val newW = (oldW + dw).coerceIn(0.10f, 0.75f)
                                                if (oldW > 0.01f) {
                                                    sigHeightRatioScale = (sigHeightRatioScale * (oldW / newW)).coerceIn(0.35f, 2.4f)
                                                }
                                                sigWidthPercent = newW
                                            }
                                        }
                                )

                                // 3) Bottom-center curved arc handle: Free-Angle Rotation
                                Canvas(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .size(34.dp)
                                        .graphicsLayer {
                                            translationY = 26.dp.toPx()
                                        }
                                        .pointerInput(Unit) {
                                            detectDragGestures { change, drag ->
                                                change.consume()
                                                val mag = hypot(drag.x, drag.y)
                                                if (mag > 0f) {
                                                    sigRotationDegrees = (sigRotationDegrees - drag.x * 0.55f) % 360f
                                                }
                                            }
                                        }
                                ) {
                                    drawArc(
                                        color = Color(0xFFFFCA28),
                                        startAngle = 25f,
                                        sweepAngle = 130f,
                                        useCenter = false,
                                        style = Stroke(width = 6f, cap = StrokeCap.Round),
                                        topLeft = Offset(4f, 0f),
                                        size = Size(size.width - 8f, size.height - 6f)
                                    )
                                }
                            }
                        }
                    }
                }
                if (pageCount > 1) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { uri?.let { loadPage(it, pageIndex - 1) } }, enabled = pageIndex > 0, shape = RoundedCornerShape(10.dp)) { Text("Prev") }
                        Text("Page ${pageIndex + 1} / $pageCount", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { uri?.let { loadPage(it, pageIndex + 1) } }, enabled = pageIndex < pageCount - 1, shape = RoundedCornerShape(10.dp)) { Text("Next") }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Scale: ${(sigWidthPercent * 100).toInt()}% • Rotate: ${sigRotationDegrees.toInt()}°",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = { sigWidthPercent = 0.28f; sigHeightRatioScale = 1f; sigRotationDegrees = 0f },
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Reset Box") }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val target = uri ?: run { error = "Pick a PDF first."; return@Button }
                        val sigBmp = signatureBitmap ?: run { error = "Create or add your signature first."; return@Button }
                        processing = true
                        error = null
                        scope.launch(Dispatchers.IO) {
                            try {
                                val out = PdfProcessor.stampSignatureOnPdf(
                                    context = context,
                                    uri = target,
                                    signatureBitmap = sigBmp,
                                    pageIndexZeroBased = pageIndex,
                                    xPercent = xPercent,
                                    yPercent = yPercent,
                                    widthPercent = sigWidthPercent,
                                    heightRatioScale = sigHeightRatioScale,
                                    rotationDegrees = sigRotationDegrees
                                )
                                withContext(Dispatchers.Main) { resultFile = out }
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) { error = e.message ?: "Failed to stamp signature" }
                            } finally {
                                withContext(Dispatchers.Main) { processing = false }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Stamp Signature & Save PDF") }
            }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Signed PDF Ready") }
    }
}

// Tool 17: Redact / Mask PDF (Exact Aspect Ratio + Multi-Page Prev/Next + Direct Draggable Box)
@Composable
fun PdfRedactScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var left by remember { mutableFloatStateOf(0.28f) }
    var top by remember { mutableFloatStateOf(0.45f) }
    var width by remember { mutableFloatStateOf(0.34f) }
    var height by remember { mutableFloatStateOf(0.06f) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun loadPage(target: Uri, idx: Int) {
        processing = true
        scope.launch(Dispatchers.IO) {
            val res = PdfProcessor.renderPagePreview(context, target, idx, 1.5f)
            withContext(Dispatchers.Main) {
                processing = false
                if (res != null) {
                    preview = res.first
                    pageCount = res.second
                    pageIndex = idx.coerceIn(0, (res.second - 1).coerceAtLeast(0))
                } else {
                    error = "Could not load PDF (unlock it first if password protected)."
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            uri = picked
            resultFile = null
            error = null
            loadPage(picked, 0)
        }
    }

    ToolScaffold("Redact / Mask PDF", "Permanently black out sensitive info on any page", onBack, processing, "Masking PDF...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton("Pick PDF to Mask", Icons.Outlined.Security, { picker.launch(arrayOf("application/pdf")) }, isPrimary = true)
            preview?.let { bmp ->
                var redactZoom by remember(bmp) { mutableFloatStateOf(1f) }
                var redactPanX by remember(bmp) { mutableFloatStateOf(0f) }
                var redactPanY by remember(bmp) { mutableFloatStateOf(0f) }
                val aspect = (bmp.width.toFloat() / bmp.height.toFloat()).coerceIn(0.55f, 1.8f)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pinch 2 fingers to zoom • Drag mask box", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (redactZoom > 1.05f) {
                        OutlinedButton(onClick = { redactZoom = 1f; redactPanX = 0f; redactPanY = 0f }, shape = RoundedCornerShape(8.dp)) {
                            Text("Reset ${String.format("%.1f", redactZoom)}×")
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF141824))
                        .pointerInput(bmp) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                if (gestureZoom != 1f) {
                                    val next = (redactZoom * gestureZoom).coerceIn(1f, 4f)
                                    redactZoom = next
                                    if (next <= 1.05f) { redactPanX = 0f; redactPanY = 0f }
                                } else if (redactZoom > 1.05f) {
                                    redactPanX = (redactPanX + pan.x).coerceIn(-size.width * redactZoom, size.width * redactZoom)
                                    redactPanY = (redactPanY + pan.y).coerceIn(-size.height * redactZoom, size.height * redactZoom)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(aspect)
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = redactZoom
                                scaleY = redactZoom
                                translationX = redactPanX
                                translationY = redactPanY
                            }
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "PDF preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.FillBounds
                        )
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(width, height) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        left = (left + drag.x / size.width).coerceIn(0f, 1f - width)
                                        top = (top + drag.y / size.height).coerceIn(0f, 1f - height)
                                    }
                                }
                        ) {
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset(size.width * left, size.height * top),
                                size = Size(size.width * width, size.height * height)
                            )
                            drawRect(
                                color = Color(0xFFFF5252),
                                topLeft = Offset(size.width * left, size.height * top),
                                size = Size(size.width * width, size.height * height),
                                style = Stroke(width = 2.5f)
                            )
                        }
                    }
                }
                if (pageCount > 1) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { uri?.let { loadPage(it, pageIndex - 1) } }, enabled = pageIndex > 0, shape = RoundedCornerShape(10.dp)) { Text("Prev") }
                        Text("Page ${pageIndex + 1} / $pageCount", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = { uri?.let { loadPage(it, pageIndex + 1) } }, enabled = pageIndex < pageCount - 1, shape = RoundedCornerShape(10.dp)) { Text("Next") }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Mask Width: ${(width * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(value = width, onValueChange = { width = it; left = left.coerceAtMost(1f - it) }, valueRange = 0.05f..0.9f)
                Text("Mask Height: ${(height * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(value = height, onValueChange = { height = it; top = top.coerceAtMost(1f - it) }, valueRange = 0.02f..0.35f)
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        val target = uri ?: return@Button
                        processing = true
                        scope.launch(Dispatchers.IO) {
                            val rect = RectF(left, top, (left + width).coerceAtMost(1f), (top + height).coerceAtMost(1f))
                            val out = PdfProcessor.redactPdfPage(context, target, pageIndex, listOf(rect))
                            withContext(Dispatchers.Main) { resultFile = out; processing = false }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Flatten & Permanently Mask Page ${pageIndex + 1}") }
            }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Masked PDF Saved Securely") }
    }
}

// Tool 18: Built-in Fast PDF Reader (with two-finger Pinch-to-Zoom & Pan)
@Composable
fun PdfReaderScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var totalPages by remember { mutableIntStateOf(0) }
    var processing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun loadPage(target: Uri, idx: Int) {
        processing = true
        scope.launch(Dispatchers.IO) {
            val res = PdfProcessor.renderPagePreview(context, target, idx, scale = 2.2f)
            withContext(Dispatchers.Main) {
                processing = false
                if (res != null) {
                    pageBitmap = res.first
                    totalPages = res.second
                    pageIndex = idx.coerceIn(0, (res.second - 1).coerceAtLeast(0))
                } else {
                    error = "Could not render PDF. Use PDF Unlock first if encrypted."
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            uri = picked
            fileName = FileUtils.getDisplayName(context, picked)
            error = null
            loadPage(picked, 0)
        }
    }

    ToolScaffold("Fast PDF Reader", if (totalPages > 0) "Page ${pageIndex + 1} of $totalPages • Pinch to zoom" else "Open, inspect & zoom PDF pages", onBack, processing, "Rendering page...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "Open PDF File" else fileName,
                icon = Icons.Outlined.MenuBook,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
        }
        pageBitmap?.let { bmp ->
            var readerZoom by remember(bmp) { mutableFloatStateOf(1f) }
            var readerPanX by remember(bmp) { mutableFloatStateOf(0f) }
            var readerPanY by remember(bmp) { mutableFloatStateOf(0f) }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                if (readerZoom > 1.05f) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = { readerZoom = 1f; readerPanX = 0f; readerPanY = 0f }, shape = RoundedCornerShape(8.dp)) {
                            Text("Reset ${String.format("%.1f", readerZoom)}×")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(460.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF141824))
                        .pointerInput(bmp) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                if (gestureZoom != 1f) {
                                    val next = (readerZoom * gestureZoom).coerceIn(1f, 4.5f)
                                    readerZoom = next
                                    if (next <= 1.05f) { readerPanX = 0f; readerPanY = 0f }
                                } else if (readerZoom > 1.05f) {
                                    readerPanX = (readerPanX + pan.x).coerceIn(-size.width * readerZoom, size.width * readerZoom)
                                    readerPanY = (readerPanY + pan.y).coerceIn(-size.height * readerZoom, size.height * readerZoom)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF page ${pageIndex + 1}",
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = readerZoom
                                scaleY = readerZoom
                                translationX = readerPanX
                                translationY = readerPanY
                            },
                        contentScale = ContentScale.Fit
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { uri?.let { loadPage(it, pageIndex - 1) } },
                        enabled = pageIndex > 0,
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Prev") }
                    Text("Page ${pageIndex + 1} / $totalPages", style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(
                        onClick = { uri?.let { loadPage(it, pageIndex + 1) } },
                        enabled = pageIndex < totalPages - 1,
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Next") }
                }
            }
        }
        error?.let { ErrorBanner(it) }
    }
}
