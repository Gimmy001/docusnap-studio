package com.docusnap.studio.ui.screens.tools

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.docusnap.studio.ui.components.ErrorBanner
import com.docusnap.studio.ui.components.GlassCard
import com.docusnap.studio.ui.components.InteractiveCropDialog
import com.docusnap.studio.ui.components.PickerActionButton
import com.docusnap.studio.ui.components.ResultFileCard
import com.docusnap.studio.ui.components.ToolScaffold
import com.docusnap.studio.utils.FileUtils
import com.docusnap.studio.utils.ImageProcessor
import com.docusnap.studio.utils.PdfProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

// Tool 1: Aadhaar / ID Card A4 Print Layout (with interactive crop editor, stretch WxH Set button & clean 300 DPI output)
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdCardA4PrintScreen(
    onBack: () -> Unit,
    initialCopies: Int = 1
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var frontBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var backBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cropTarget by remember { mutableStateOf<String?>(null) } // "front" or "back"
    var customWidthText by remember { mutableStateOf("85.6") }
    var customHeightText by remember { mutableStateOf("54") }
    var preserveFullImage by remember { mutableStateOf(false) }
    var sizeAppliedNote by remember { mutableStateOf<String?>(null) }
    var copies by remember { mutableIntStateOf(initialCopies.coerceIn(1, 4)) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val frontPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = FileUtils.decodeBitmap(context, uri, 2200)
                withContext(Dispatchers.Main) {
                    if (bmp != null) {
                        frontBitmap = bmp
                        cropTarget = "front"
                        preserveFullImage = false
                        sizeAppliedNote = null
                        resultFile = null
                        error = null
                    }
                }
            }
        }
    }
    val backPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = FileUtils.decodeBitmap(context, uri, 2200)
                withContext(Dispatchers.Main) {
                    if (bmp != null) {
                        backBitmap = bmp
                        cropTarget = "back"
                        preserveFullImage = false
                        sizeAppliedNote = null
                        resultFile = null
                        error = null
                    }
                }
            }
        }
    }

    if (cropTarget == "front" && frontBitmap != null) {
        InteractiveCropDialog(
            source = frontBitmap!!,
            initialRatioLabel = "ID Card",
            onDismiss = { cropTarget = null },
            onApply = { cropped -> frontBitmap = cropped; cropTarget = null }
        )
    }
    if (cropTarget == "back" && backBitmap != null) {
        InteractiveCropDialog(
            source = backBitmap!!,
            initialRatioLabel = "ID Card",
            onDismiss = { cropTarget = null },
            onApply = { cropped -> backBitmap = cropped; cropTarget = null }
        )
    }

    ToolScaffold(
        title = "ID Card A4 Print",
        subtitle = "Crop front & back cleanly, print on A4",
        onBack = onBack,
        isProcessing = processing,
        processingLabel = "Generating clean 300 DPI A4 PDF..."
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("1. Pick & Crop Card Sides", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PickerActionButton(
                    label = if (frontBitmap == null) "Front Side" else "Front ✓",
                    icon = Icons.Outlined.Badge,
                    onClick = { frontPicker.launch("image/*") },
                    modifier = Modifier.weight(1f)
                )
                PickerActionButton(
                    label = if (backBitmap == null) "Back (Opt)" else "Back ✓",
                    icon = Icons.Outlined.Badge,
                    onClick = { backPicker.launch("image/*") },
                    modifier = Modifier.weight(1f)
                )
            }
            if (frontBitmap != null || backBitmap != null) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    frontBitmap?.let {
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(
                                bitmap = it.asImageBitmap(),
                                contentDescription = "Front preview",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(98.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { cropTarget = "front" },
                                contentScale = if (preserveFullImage) ContentScale.FillBounds else ContentScale.Fit
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { cropTarget = "front" },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Crop Front")
                            }
                        }
                    }
                    backBitmap?.let {
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(
                                bitmap = it.asImageBitmap(),
                                contentDescription = "Back preview",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(98.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { cropTarget = "back" },
                                contentScale = if (preserveFullImage) ContentScale.FillBounds else ContentScale.Fit
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { cropTarget = "back" },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Crop Back")
                            }
                        }
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("2. Stretch-to-Fit Size (Optional, No Crop)", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customWidthText,
                    onValueChange = { customWidthText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Width") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = customHeightText,
                    onValueChange = { customHeightText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Height") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val w = customWidthText.toFloatOrNull()
                        val h = customHeightText.toFloatOrNull()
                        if (w == null || h == null || w <= 0f || h <= 0f) {
                            error = "Enter valid Width and Height numbers."
                            return@Button
                        }
                        if (frontBitmap == null && backBitmap == null) {
                            error = "Select a card image first."
                            return@Button
                        }
                        error = null
                        frontBitmap = frontBitmap?.let { ImageProcessor.stretchToAspectRatio(it, w, h) }
                        backBitmap = backBitmap?.let { ImageProcessor.stretchToAspectRatio(it, w, h) }
                        preserveFullImage = true
                        sizeAppliedNote = "Stretched cleanly to $customWidthText × $customHeightText without cropping."
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Set") }
            }
            sizeAppliedNote?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(12.dp))
            Text("3. Copies on A4 Sheet", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..4).forEach { count ->
                    FilterChip(
                        selected = copies == count,
                        onClick = { copies = count },
                        label = { Text("$count×") }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val f = frontBitmap
                    if (f == null) {
                        error = "Please select at least the Front side image."
                        return@Button
                    }
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        try {
                            val out = ImageProcessor.createIdCardA4Pdf(
                                context = context,
                                front = f,
                                back = backBitmap,
                                copies = copies,
                                preserveFullImage = preserveFullImage
                            )
                            withContext(Dispatchers.Main) { resultFile = out }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) { error = e.message ?: "Failed to generate PDF" }
                        } finally {
                            withContext(Dispatchers.Main) { processing = false }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Generate Clean A4 PDF")
            }
        }

        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "A4 Print Sheet Ready") }
    }
}

// Tools 2, 3 & 4: Smart 300 DPI e-Card Slicer (e-Aadhaar / e-PAN / e-Voter with accurate auto-snap & thick draggable handles)
@Composable
fun EAadhaarSlicerScreen(
    onBack: () -> Unit,
    initialPreset: String = "e-Aadhaar"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fullPage by remember { mutableStateOf<Bitmap?>(null) }
    var cardPreset by remember { mutableStateOf(initialPreset) }
    var leftEdge by remember {
        mutableFloatStateOf(
            when (initialPreset) {
                "e-PAN" -> 0.05f
                "e-Voter" -> 0.04f
                else -> 0.03f
            }
        )
    }
    var rightEdge by remember {
        mutableFloatStateOf(
            when (initialPreset) {
                "e-PAN" -> 0.95f
                "e-Voter" -> 0.96f
                else -> 0.97f
            }
        )
    }
    var topEdge by remember {
        mutableFloatStateOf(
            when (initialPreset) {
                "e-PAN" -> 0.70f
                "e-Voter" -> 0.08f
                else -> 0.72f
            }
        )
    }
    var bottomEdge by remember {
        mutableFloatStateOf(
            when (initialPreset) {
                "e-PAN" -> 0.95f
                "e-Voter" -> 0.28f
                else -> 0.96f
            }
        )
    }
    var splitFrontBack by remember { mutableStateOf(true) }
    var lockIdRatio by remember { mutableStateOf(false) }
    var copies by remember { mutableIntStateOf(1) }
    var activeHandle by remember { mutableStateOf("NONE") }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun applyCardPreset(name: String) {
        cardPreset = name
        when (name) {
            "e-PAN" -> {
                // Bottom front/back card region on e-PAN PDF
                leftEdge = 0.05f; rightEdge = 0.95f
                topEdge = 0.70f; bottomEdge = 0.95f
                splitFrontBack = true
            }
            "e-Voter" -> {
                // Upper-half front/back card region on e-EPIC PDF (ignores bottom instructions block!)
                leftEdge = 0.04f; rightEdge = 0.96f
                topEdge = 0.08f; bottomEdge = 0.28f
                splitFrontBack = true
            }
            else -> { // e-Aadhaar
                leftEdge = 0.03f; rightEdge = 0.97f
                topEdge = 0.72f; bottomEdge = 0.96f
                splitFrontBack = true
            }
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            processing = true
            error = null
            scope.launch(Dispatchers.IO) {
                // Render at true high-DPI (~300 DPI for A4 PDF pages ~595pt wide -> ~1900-2200px wide)
                val rendered = PdfProcessor.renderPagePreview(context, uri, 0, scale = 3.2f)
                withContext(Dispatchers.Main) {
                    processing = false
                    if (rendered != null) {
                        fullPage = rendered.first
                        resultFile = null
                    } else {
                        error = "Could not open PDF. If password-protected, use PDF Unlock first."
                    }
                }
            }
        }
    }

    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = FileUtils.decodeBitmap(context, uri, 2600)
                withContext(Dispatchers.Main) { fullPage = bmp; resultFile = null; error = null }
            }
        }
    }

    ToolScaffold(
        title = "e-Card Slicer",
        subtitle = "300 DPI e-Aadhaar, e-PAN & e-Voter slicer",
        onBack = onBack,
        isProcessing = processing,
        processingLabel = "Rendering 300 DPI card area..."
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("1. Choose Card Type & File", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("e-Aadhaar", "e-PAN", "e-Voter").forEach { name ->
                    FilterChip(
                        selected = cardPreset == name,
                        onClick = { applyCardPreset(name) },
                        label = { Text(name) }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PickerActionButton(
                    label = "Pick PDF",
                    icon = Icons.Outlined.PictureAsPdf,
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.weight(1f),
                    isPrimary = true
                )
                PickerActionButton(
                    label = "Pick Image",
                    icon = Icons.Outlined.ContentCut,
                    onClick = { imgPicker.launch("image/*") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        fullPage?.let { page ->
            var slicerZoom by remember(page) { mutableFloatStateOf(1f) }
            var slicerPanX by remember(page) { mutableFloatStateOf(0f) }
            var slicerPanY by remember(page) { mutableFloatStateOf(0f) }
            val aspect = (page.width.toFloat() / page.height.toFloat()).coerceIn(0.55f, 1.8f)
            val targetPairRatio = if (splitFrontBack) ImageProcessor.ID_CARD_RATIO * 2f else ImageProcessor.ID_CARD_RATIO
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("2. Drag Corners Over Card", style = MaterialTheme.typography.titleMedium)
                    if (slicerZoom > 1.05f) {
                        OutlinedButton(
                            onClick = { slicerZoom = 1f; slicerPanX = 0f; slicerPanY = 0f },
                            shape = RoundedCornerShape(8.dp)
                        ) { Text("Reset ${String.format("%.1f", slicerZoom)}×") }
                    }
                }
                Text(
                    if (cardPreset == "e-Voter") "Auto-snapped to upper-half e-EPIC cards • Pinch 2 fingers to zoom."
                    else "Pinch 2 fingers to zoom in • Drag thick green corners to align.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF141824))
                        .pointerInput(page) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                if (gestureZoom != 1f) {
                                    val next = (slicerZoom * gestureZoom).coerceIn(1f, 4f)
                                    slicerZoom = next
                                    if (next <= 1.05f) { slicerPanX = 0f; slicerPanY = 0f }
                                } else if (slicerZoom > 1.05f) {
                                    slicerPanX = (slicerPanX + pan.x).coerceIn(-size.width * slicerZoom, size.width * slicerZoom)
                                    slicerPanY = (slicerPanY + pan.y).coerceIn(-size.height * slicerZoom, size.height * slicerZoom)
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
                                scaleX = slicerZoom
                                scaleY = slicerZoom
                                translationX = slicerPanX
                                translationY = slicerPanY
                            }
                    ) {
                        Image(
                            bitmap = page.asImageBitmap(),
                            contentDescription = "Card full page",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.FillBounds
                        )
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(page, lockIdRatio, splitFrontBack) {
                                    val tol = 0.13f
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val nx = (start.x / size.width).coerceIn(0f, 1f)
                                            val ny = (start.y / size.height).coerceIn(0f, 1f)
                                            activeHandle = when {
                                                abs(nx - leftEdge) < tol && abs(ny - topEdge) < tol -> "TL"
                                                abs(nx - rightEdge) < tol && abs(ny - topEdge) < tol -> "TR"
                                                abs(nx - leftEdge) < tol && abs(ny - bottomEdge) < tol -> "BL"
                                                abs(nx - rightEdge) < tol && abs(ny - bottomEdge) < tol -> "BR"
                                                abs(ny - topEdge) < tol && nx in leftEdge..rightEdge -> "T"
                                                abs(ny - bottomEdge) < tol && nx in leftEdge..rightEdge -> "B"
                                                abs(nx - leftEdge) < tol && ny in topEdge..bottomEdge -> "L"
                                                abs(nx - rightEdge) < tol && ny in topEdge..bottomEdge -> "R"
                                                nx in leftEdge..rightEdge && ny in topEdge..bottomEdge -> "MOVE"
                                                else -> "NONE"
                                            }
                                        },
                                        onDragEnd = { activeHandle = "NONE" },
                                        onDrag = { change, drag ->
                                            change.consume()
                                            val dx = drag.x / size.width
                                            val dy = drag.y / size.height
                                            val minS = 0.10f
                                            when (activeHandle) {
                                                "MOVE" -> {
                                                    val w = rightEdge - leftEdge
                                                    val h = bottomEdge - topEdge
                                                    leftEdge = (leftEdge + dx).coerceIn(0f, 1f - w)
                                                    rightEdge = leftEdge + w
                                                    topEdge = (topEdge + dy).coerceIn(0f, 1f - h)
                                                    bottomEdge = topEdge + h
                                                }
                                                "L" -> {
                                                    leftEdge = (leftEdge + dx).coerceIn(0f, rightEdge - minS)
                                                    if (lockIdRatio) {
                                                        val hNorm = ((rightEdge - leftEdge) * page.width / targetPairRatio / page.height).coerceIn(minS, 1f - topEdge)
                                                        bottomEdge = (topEdge + hNorm).coerceAtMost(1f)
                                                    }
                                                }
                                                "R" -> {
                                                    rightEdge = (rightEdge + dx).coerceIn(leftEdge + minS, 1f)
                                                    if (lockIdRatio) {
                                                        val hNorm = ((rightEdge - leftEdge) * page.width / targetPairRatio / page.height).coerceIn(minS, 1f - topEdge)
                                                        bottomEdge = (topEdge + hNorm).coerceAtMost(1f)
                                                    }
                                                }
                                                "T" -> topEdge = (topEdge + dy).coerceIn(0f, bottomEdge - minS)
                                                "B" -> bottomEdge = (bottomEdge + dy).coerceIn(topEdge + minS, 1f)
                                                "TL" -> { leftEdge = (leftEdge + dx).coerceIn(0f, rightEdge - minS); topEdge = (topEdge + dy).coerceIn(0f, bottomEdge - minS) }
                                                "TR" -> { rightEdge = (rightEdge + dx).coerceIn(leftEdge + minS, 1f); topEdge = (topEdge + dy).coerceIn(0f, bottomEdge - minS) }
                                                "BL" -> { leftEdge = (leftEdge + dx).coerceIn(0f, rightEdge - minS); bottomEdge = (bottomEdge + dy).coerceIn(topEdge + minS, 1f) }
                                                "BR" -> { rightEdge = (rightEdge + dx).coerceIn(leftEdge + minS, 1f); bottomEdge = (bottomEdge + dy).coerceIn(topEdge + minS, 1f) }
                                            }
                                        }
                                    )
                                }
                        ) {
                            val l = size.width * leftEdge
                            val t = size.height * topEdge
                            val r = size.width * rightEdge
                            val b = size.height * bottomEdge
                            drawRect(Color.Black.copy(alpha = 0.50f), Offset(0f, 0f), Size(size.width, t))
                            drawRect(Color.Black.copy(alpha = 0.50f), Offset(0f, b), Size(size.width, size.height - b))
                            drawRect(Color.Black.copy(alpha = 0.50f), Offset(0f, t), Size(l, b - t))
                            drawRect(Color.Black.copy(alpha = 0.50f), Offset(r, t), Size(size.width - r, b - t))

                            val green = Color(0xFF00E676)
                            drawRect(green, Offset(l, t), Size((r - l).coerceAtLeast(1f), (b - t).coerceAtLeast(1f)), style = Stroke(width = 5f))
                            // Thick edge midpoint bars
                            val midX = (l + r) / 2f
                            val midY = (t + b) / 2f
                            drawLine(green, Offset(midX - 24f, t), Offset(midX + 24f, t), strokeWidth = 9f)
                            drawLine(green, Offset(midX - 24f, b), Offset(midX + 24f, b), strokeWidth = 9f)
                            drawLine(green, Offset(l, midY - 24f), Offset(l, midY + 24f), strokeWidth = 9f)
                            drawLine(green, Offset(r, midY - 24f), Offset(r, midY + 24f), strokeWidth = 9f)
                            // Large corner circles for effortless first-touch grabbing
                            listOf(Offset(l, t), Offset(r, t), Offset(l, b), Offset(r, b)).forEach { pt ->
                                drawCircle(green, radius = 15f, center = pt)
                                drawCircle(Color.White, radius = 7f, center = pt)
                            }
                            if (splitFrontBack) {
                                drawLine(green, Offset(midX, t), Offset(midX, b), strokeWidth = 3.5f)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Split Middle into Front & Back", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = splitFrontBack, onCheckedChange = { splitFrontBack = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Lock ID Card Ratio (85.6:54)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = lockIdRatio, onCheckedChange = { lockIdRatio = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..3).forEach { count ->
                        FilterChip(
                            selected = copies == count,
                            onClick = { copies = count },
                            label = { Text("$count×") }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        processing = true
                        scope.launch(Dispatchers.IO) {
                            try {
                                val x = (page.width * leftEdge).toInt().coerceIn(0, page.width - 20)
                                val y = (page.height * topEdge).toInt().coerceIn(0, page.height - 20)
                                val w = (page.width * (rightEdge - leftEdge)).toInt().coerceIn(20, page.width - x)
                                val h = (page.height * (bottomEdge - topEdge)).toInt().coerceIn(20, page.height - y)
                                val slice = Bitmap.createBitmap(page, x, y, w, h)
                                val prefix = "${cardPreset.replace("-", "")}_300DPI_A4"
                                val out = if (splitFrontBack) {
                                    val mid = slice.width / 2
                                    val front = Bitmap.createBitmap(slice, 0, 0, mid, slice.height)
                                    val back = Bitmap.createBitmap(slice, mid, 0, slice.width - mid, slice.height)
                                    ImageProcessor.createIdCardA4Pdf(context, front, back, copies, prefix, preserveFullImage = true)
                                } else {
                                    ImageProcessor.createIdCardA4Pdf(context, slice, null, copies, prefix, preserveFullImage = true)
                                }
                                withContext(Dispatchers.Main) { resultFile = out }
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) { error = e.message ?: "Failed to slice card" }
                            } finally {
                                withContext(Dispatchers.Main) { processing = false }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Arrange $cardPreset on 300 DPI A4 PDF")
                }
            }
        }

        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "$cardPreset A4 Sheet Ready") }
    }
}

// Tool 3: Xerox Doc Cleaner (B&W Enhance + Selective Color Spot Eraser inside selection box)
@Composable
fun XeroxCleanerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<Bitmap?>(null) }
    var working by remember { mutableStateOf<Bitmap?>(null) }
    var mode by remember { mutableStateOf("Enhance") } // "Enhance" or "Color Eraser"
    var contrast by remember { mutableFloatStateOf(1.65f) }
    var binaryMode by remember { mutableStateOf(false) }

    // Selective color eraser state
    var pickedColor by remember { mutableIntStateOf(AndroidColor.BLACK) }
    var tolerance by remember { mutableFloatStateOf(45f) }
    var boxLeft by remember { mutableFloatStateOf(0.15f) }
    var boxTop by remember { mutableFloatStateOf(0.15f) }
    var boxRight by remember { mutableFloatStateOf(0.85f) }
    var boxBottom by remember { mutableFloatStateOf(0.85f) }

    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = FileUtils.decodeBitmap(context, uri, 1800)
                withContext(Dispatchers.Main) {
                    original = bmp
                    working = bmp
                    resultFile = null
                }
            }
        }
    }

    ToolScaffold(
        title = "Xerox Doc Cleaner",
        subtitle = "B&W enhance & selective color spot eraser",
        onBack = onBack,
        isProcessing = processing
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (original == null) "Pick Document Photo" else "Change Document Photo",
                icon = Icons.Outlined.AutoFixHigh,
                onClick = { picker.launch("image/*") },
                isPrimary = true
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Enhance", "Color Eraser").forEach { tab ->
                    FilterChip(
                        selected = mode == tab,
                        onClick = { mode = tab },
                        label = { Text(tab) }
                    )
                }
            }

            if (mode == "Enhance") {
                Spacer(Modifier.height(8.dp))
                Text("Contrast Strength: ${String.format("%.2f", contrast)}", style = MaterialTheme.typography.titleSmall)
                Slider(value = contrast, onValueChange = { contrast = it }, valueRange = 1.0f..2.6f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Crisp B&W Threshold", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = binaryMode, onCheckedChange = { binaryMode = it })
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val src = original ?: return@Button
                        processing = true
                        scope.launch(Dispatchers.IO) {
                            val out = ImageProcessor.applyXeroxCleanup(src, contrast, -25f, binaryMode)
                            withContext(Dispatchers.Main) { working = out; processing = false }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Apply B&W Enhancement") }
            } else {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Tap any spot on the image below to pick the exact color to erase, then adjust the box so other text stays untouched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Picked Color:", style = MaterialTheme.typography.bodySmall)
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(pickedColor))
                            .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                    Text("Tolerance: ${tolerance.toInt()}", style = MaterialTheme.typography.bodySmall)
                }
                Slider(value = tolerance, onValueChange = { tolerance = it }, valueRange = 10f..140f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Left ${(boxLeft * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(value = boxLeft, onValueChange = { boxLeft = it.coerceAtMost(boxRight - 0.05f) }, valueRange = 0f..0.95f)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Right ${(boxRight * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(value = boxRight, onValueChange = { boxRight = it.coerceAtLeast(boxLeft + 0.05f) }, valueRange = 0.05f..1f)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Top ${(boxTop * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(value = boxTop, onValueChange = { boxTop = it.coerceAtMost(boxBottom - 0.05f) }, valueRange = 0f..0.95f)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Bottom ${(boxBottom * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(value = boxBottom, onValueChange = { boxBottom = it.coerceAtLeast(boxTop + 0.05f) }, valueRange = 0.05f..1f)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val src = working ?: return@Button
                            processing = true
                            scope.launch(Dispatchers.IO) {
                                val region = RectF(boxLeft, boxTop, boxRight, boxBottom)
                                val out = ImageProcessor.removeColorInRegion(src, pickedColor, tolerance.toInt(), region)
                                withContext(Dispatchers.Main) { working = out; processing = false }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Erase Color in Box") }
                    OutlinedButton(
                        onClick = { working = original },
                        shape = RoundedCornerShape(12.dp)
                    ) { Icon(Icons.Outlined.Refresh, contentDescription = "Reset") }
                }
            }
        }

        working?.let { preview ->
            val aspect = (preview.width.toFloat() / preview.height.toFloat()).coerceIn(0.55f, 1.8f)
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(if (mode == "Color Eraser") "Tap Image to Pick Color" else "Enhanced Preview", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF141824)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(aspect)
                            .fillMaxSize()
                            .pointerInput(preview, mode) {
                                if (mode == "Color Eraser") {
                                    detectTapGestures { offset ->
                                        val px = (offset.x / size.width * preview.width).toInt().coerceIn(0, preview.width - 1)
                                        val py = (offset.y / size.height * preview.height).toInt().coerceIn(0, preview.height - 1)
                                        pickedColor = preview.getPixel(px, py)
                                    }
                                }
                            }
                    ) {
                        Image(
                            bitmap = preview.asImageBitmap(),
                            contentDescription = "Document preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.FillBounds
                        )
                        if (mode == "Color Eraser") {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRect(
                                    color = Color(0xFFFF5252),
                                    topLeft = Offset(size.width * boxLeft, size.height * boxTop),
                                    size = Size(
                                        (size.width * (boxRight - boxLeft)).coerceAtLeast(1f),
                                        (size.height * (boxBottom - boxTop)).coerceAtLeast(1f)
                                    ),
                                    style = Stroke(width = 3.5f)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            processing = true
                            scope.launch(Dispatchers.IO) {
                                val out = FileUtils.newOutputFile(context, "CleanedDoc", "jpg", "Images")
                                FileOutputStream(out).use { preview.compress(Bitmap.CompressFormat.JPEG, 93, it) }
                                withContext(Dispatchers.Main) { resultFile = out; processing = false }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Save JPG") }
                    Button(
                        onClick = {
                            processing = true
                            scope.launch(Dispatchers.IO) {
                                val tmp = File.createTempFile("clean_", ".jpg", context.cacheDir)
                                FileOutputStream(tmp).use { preview.compress(Bitmap.CompressFormat.JPEG, 93, it) }
                                val out = PdfProcessor.imagesToPdf(context, listOf(Uri.fromFile(tmp)), "CleanedDoc")
                                tmp.delete()
                                withContext(Dispatchers.Main) { resultFile = out; processing = false }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Save PDF") }
                }
            }
        }

        resultFile?.let { ResultFileCard(it, label = "Cleaned Document Saved") }
    }
}
