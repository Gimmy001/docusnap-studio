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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.docusnap.studio.ui.components.ErrorBanner
import com.docusnap.studio.ui.components.GlassCard
import com.docusnap.studio.ui.components.PickerActionButton
import com.docusnap.studio.ui.components.ResultFileCard
import com.docusnap.studio.ui.components.ToolScaffold
import com.docusnap.studio.utils.FileUtils
import com.docusnap.studio.utils.PdfProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// Tool 13: PDF to HD Images
@Composable
fun PdfToImagesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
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
                            val list = PdfProcessor.pdfToImages(context, target, format.lowercase(), scale = 2.0f)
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
            ) { Text("Export Pages as $format") }
        }
        error?.let { ErrorBanner(it) }
        outputs.firstOrNull()?.let { ResultFileCard(it, label = "Exported ${outputs.size} HD image(s)") }
    }
}

// Tool 14: Rotate & Reorder PDF Pages
@Composable
fun PdfRotateReorderScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var rotation by remember { mutableIntStateOf(90) }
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
        }
    }

    ToolScaffold("Rotate & Reorder", "Rotate pages & rearrange order (e.g. 2,1,3)", onBack, processing, "Updating PDF...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "Pick PDF" else fileName,
                icon = Icons.Outlined.RotateRight,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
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
                label = { Text("New Page Order (blank = keep order)") },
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
            ) { Text("Apply & Save PDF") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Updated PDF Saved") }
    }
}

// Tool 15: Add Page Numbers / Watermark
@Composable
fun PdfWatermarkScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var watermark by remember { mutableStateOf("CONFIDENTIAL") }
    var addPageNums by remember { mutableStateOf(true) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            uri = picked
            fileName = FileUtils.getDisplayName(context, picked)
            resultFile = null
            error = null
        }
    }

    ToolScaffold("Watermark & Pages", "Stamp diagonal text watermark & page numbers", onBack, processing, "Stamping PDF...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "Pick PDF" else fileName,
                icon = Icons.Outlined.TextFields,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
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

// Tool 16: Live E-Signature Pad & Stamp on PDF
@Composable
fun PdfSignScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var pageNumberText by remember { mutableStateOf("1") }
    var xPercent by remember { mutableFloatStateOf(0.85f) }
    var yPercent by remember { mutableFloatStateOf(0.88f) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            uri = picked
            fileName = FileUtils.getDisplayName(context, picked)
            resultFile = null
            error = null
        }
    }

    fun renderSignatureBitmap(allStrokes: List<List<Offset>>): Bitmap {
        val w = 800
        val h = 320
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bmp)
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(20, 42, 120)
            style = AndroidPaint.Style.STROKE
            strokeWidth = 9f
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
        }
        val maxX = allStrokes.flatten().maxOfOrNull { it.x }?.coerceAtLeast(1f) ?: 1f
        val maxY = allStrokes.flatten().maxOfOrNull { it.y }?.coerceAtLeast(1f) ?: 1f
        allStrokes.forEach { pts ->
            if (pts.size > 1) {
                val p = AndroidPath()
                p.moveTo(pts.first().x / maxX * (w - 40) + 20, pts.first().y / maxY * (h - 40) + 20)
                pts.drop(1).forEach { pt ->
                    p.lineTo(pt.x / maxX * (w - 40) + 20, pt.y / maxY * (h - 40) + 20)
                }
                canvas.drawPath(p, paint)
            }
        }
        return bmp
    }

    ToolScaffold("E-Signature on PDF", "Draw signature & stamp onto any PDF page", onBack, processing, "Stamping signature...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "Pick PDF to Sign" else fileName,
                icon = Icons.Outlined.Draw,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
            Spacer(Modifier.height(10.dp))
            Text("Draw Your Signature Below", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White)
                    .border(1.dp, Color.LightGray, RoundedCornerShape(12.dp))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset -> currentStroke = listOf(offset) },
                            onDrag = { change, _ ->
                                change.consume()
                                currentStroke = currentStroke + change.position
                            },
                            onDragEnd = {
                                if (currentStroke.isNotEmpty()) {
                                    strokes.add(currentStroke)
                                    currentStroke = emptyList()
                                }
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                    (strokes + listOf(currentStroke)).forEach { pts ->
                        if (pts.size > 1) {
                            val path = Path().apply {
                                moveTo(pts.first().x, pts.first().y)
                                pts.drop(1).forEach { lineTo(it.x, it.y) }
                            }
                            drawPath(
                                path = path,
                                color = Color(0xFF142A78),
                                style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { strokes.clear(); currentStroke = emptyList() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Clear Pad") }
                OutlinedTextField(
                    value = pageNumberText,
                    onValueChange = { pageNumberText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Page #") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text("Horizontal Position: ${(xPercent * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            Slider(value = xPercent, onValueChange = { xPercent = it }, valueRange = 0f..1f)
            Text("Vertical Position: ${(yPercent * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            Slider(value = yPercent, onValueChange = { yPercent = it }, valueRange = 0f..1f)
            Button(
                onClick = {
                    val target = uri ?: run { error = "Pick a PDF first."; return@Button }
                    if (strokes.isEmpty()) { error = "Draw your signature first."; return@Button }
                    processing = true
                    error = null
                    val pageIdx = ((pageNumberText.toIntOrNull() ?: 1) - 1).coerceAtLeast(0)
                    scope.launch(Dispatchers.IO) {
                        try {
                            val sigBmp = renderSignatureBitmap(strokes.toList())
                            val out = PdfProcessor.stampSignatureOnPdf(context, target, sigBmp, pageIdx, xPercent, yPercent)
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
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Signed PDF Saved") }
    }
}

// Tool 17: Redact / Mask Sensitive Info (e.g., Masked Aadhaar)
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
    var width by remember { mutableFloatStateOf(0.32f) }
    var height by remember { mutableFloatStateOf(0.06f) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            uri = picked
            pageIndex = 0
            resultFile = null
            processing = true
            scope.launch(Dispatchers.IO) {
                val res = PdfProcessor.renderPagePreview(context, picked, 0, 1.5f)
                withContext(Dispatchers.Main) {
                    processing = false
                    if (res != null) { preview = res.first; pageCount = res.second }
                    else error = "Could not load PDF (unlock it first if password protected)."
                }
            }
        }
    }

    ToolScaffold("Redact / Mask PDF", "Permanently black out sensitive Aadhaar digits", onBack, processing, "Masking PDF...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton("Pick PDF to Mask", Icons.Outlined.Security, { picker.launch(arrayOf("application/pdf")) }, isPrimary = true)
            preview?.let { bmp ->
                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF preview",
                        modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.FillBounds
                    )
                    Canvas(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(size.width * left, size.height * top),
                            size = androidx.compose.ui.geometry.Size(size.width * width, size.height * height)
                        )
                    }
                }
                Text("Mask X: ${(left * 100).toInt()}% • Width: ${(width * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(value = left, onValueChange = { left = it }, valueRange = 0f..0.9f)
                Slider(value = width, onValueChange = { width = it }, valueRange = 0.05f..0.9f)
                Text("Mask Y: ${(top * 100).toInt()}% • Height: ${(height * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(value = top, onValueChange = { top = it }, valueRange = 0f..0.95f)
                Slider(value = height, onValueChange = { height = it }, valueRange = 0.02f..0.3f)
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
                ) { Text("Flatten & Permanently Mask PDF") }
            }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Masked PDF Saved Securely") }
    }
}

// Tool 18: Built-in Fast PDF Reader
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
            val res = PdfProcessor.renderPagePreview(context, target, idx, scale = 1.9f)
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

    ToolScaffold("Fast PDF Reader", if (totalPages > 0) "Page ${pageIndex + 1} of $totalPages" else "View any PDF offline", onBack, processing, "Rendering page...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "Open PDF File" else fileName,
                icon = Icons.Outlined.MenuBook,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
        }
        pageBitmap?.let { bmp ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "PDF page ${pageIndex + 1}",
                    modifier = Modifier.fillMaxWidth().height(460.dp).clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Fit
                )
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
