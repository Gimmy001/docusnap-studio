package com.docusnap.studio.ui.screens.tools

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.CropRotate
import androidx.compose.material.icons.outlined.FaceRetouchingNatural
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.docusnap.studio.ui.components.ErrorBanner
import com.docusnap.studio.ui.components.FullColorPickerDialog
import com.docusnap.studio.ui.components.GlassCard
import com.docusnap.studio.ui.components.InteractiveCropDialog
import com.docusnap.studio.ui.components.ManualTouchUpDialog
import com.docusnap.studio.ui.components.PickerActionButton
import com.docusnap.studio.ui.components.ResultFileCard
import com.docusnap.studio.ui.components.ToolScaffold
import com.docusnap.studio.utils.FileUtils
import com.docusnap.studio.utils.ImageProcessor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

// Tool 4: Passport Photo Maker + Auto Background Remover + Manual Touch-Up + Real Studio Grid
@Composable
fun PassportPhotoScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var foregroundCutout by remember { mutableStateOf<Bitmap?>(null) }
    var selectedBgColor by remember { mutableIntStateOf(AndroidColor.WHITE) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showCropDialog by remember { mutableStateOf(false) }
    var showTouchUpDialog by remember { mutableStateOf(false) }

    var sizePreset by remember { mutableStateOf("Passport (1.3×1.5)") }
    var customWidthText by remember { mutableStateOf("1.3") }
    var customHeightText by remember { mutableStateOf("1.5") }
    var preserveFullImage by remember { mutableStateOf(false) }
    var sheetType by remember { mutableStateOf("A4") }
    var photosPerRow4x6 by remember { mutableIntStateOf(5) }
    var copies by remember { mutableIntStateOf(8) }
    var processing by remember { mutableStateOf(false) }
    var processingMsg by remember { mutableStateOf("Processing...") }
    var statusNote by remember { mutableStateOf<String?>(null) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val bgOptions = listOf(
        AndroidColor.WHITE,
        AndroidColor.rgb(187, 222, 251),
        AndroidColor.rgb(33, 150, 243),
        AndroidColor.rgb(229, 57, 53)
    )

    val composedBitmap = remember(sourceBitmap, foregroundCutout, selectedBgColor) {
        val fg = foregroundCutout
        if (fg != null) {
            ImageProcessor.applySolidBackground(fg, selectedBgColor)
        } else {
            sourceBitmap
        }
    }

    val activeRatio = remember(sizePreset, customWidthText, customHeightText) {
        when (sizePreset) {
            "Stamp (2×2.5)" -> 2.0f / 2.5f
            "Custom" -> {
                val w = customWidthText.toFloatOrNull() ?: 1.3f
                val h = customHeightText.toFloatOrNull() ?: 1.5f
                if (h > 0f) (w / h).coerceIn(0.4f, 2.5f) else 1.3f / 1.5f
            }
            else -> 1.3f / 1.5f
        }
    }

    if (showColorPicker) {
        FullColorPickerDialog(
            initialColor = selectedBgColor,
            onDismiss = { showColorPicker = false },
            onColorSelected = { color ->
                selectedBgColor = color
                showColorPicker = false
            }
        )
    }

    if (showCropDialog && sourceBitmap != null) {
        InteractiveCropDialog(
            source = sourceBitmap!!,
            initialRatioLabel = "Passport",
            onDismiss = { showCropDialog = false },
            onApply = { cropped ->
                sourceBitmap = cropped
                foregroundCutout = null
                preserveFullImage = false
                showCropDialog = false
            }
        )
    }

    if (showTouchUpDialog && (foregroundCutout != null || sourceBitmap != null)) {
        val touchSrc = foregroundCutout ?: sourceBitmap!!
        ManualTouchUpDialog(
            source = touchSrc,
            onDismiss = { showTouchUpDialog = false },
            onApply = { cleaned ->
                foregroundCutout = cleaned
                statusNote = "Manual touch-up applied!"
                showTouchUpDialog = false
            }
        )
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = FileUtils.decodeBitmap(context, uri, 1800)
                withContext(Dispatchers.Main) {
                    sourceBitmap = bmp
                    foregroundCutout = null
                    preserveFullImage = false
                    resultFile = null
                    statusNote = null
                    error = null
                }
            }
        }
    }

    fun runBgRemoval() {
        val bmp = sourceBitmap ?: return
        processing = true
        processingMsg = "Removing background automatically..."
        statusNote = null
        error = null
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        val input = InputImage.fromBitmap(bmp, 0)
        segmenter.process(input)
            .addOnSuccessListener { result ->
                val fg = result.foregroundBitmap
                if (fg != null) {
                    foregroundCutout = fg
                    statusNote = "Background removed! Use Manual Touch-Up to clean tiny spots."
                } else {
                    error = "Could not detect the subject clearly. Try a well-lit front portrait photo."
                }
                processing = false
                segmenter.close()
            }
            .addOnFailureListener {
                error = "Preparing background engine for first-time use. Keep internet ON for 10–20 seconds and tap Remove Background again."
                processing = false
                segmenter.close()
            }
    }

    ToolScaffold(
        title = "Passport Photo + BG",
        subtitle = "Auto BG remover, touch-up & studio print sheet",
        onBack = onBack,
        isProcessing = processing,
        processingLabel = processingMsg
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (sourceBitmap == null) "Pick Portrait Photo" else "Change Photo",
                icon = Icons.Outlined.FaceRetouchingNatural,
                onClick = { picker.launch("image/*") },
                isPrimary = true
            )
            composedBitmap?.let { preview ->
                Spacer(Modifier.height(12.dp))
                Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = "Passport preview",
                    modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(14.dp)),
                    contentScale = if (preserveFullImage) ContentScale.FillBounds else ContentScale.Fit
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { runBgRemoval() },
                        modifier = Modifier.weight(1.25f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Remove BG", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showCropDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.CropRotate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Crop/Edit", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showTouchUpDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Outlined.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Manual Touch-Up (Brush / Restore / Magic Erase)", maxLines = 1)
                }
                statusNote?.let { note ->
                    Spacer(Modifier.height(8.dp))
                    Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("Background Color Fill", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                bgOptions.forEach { colorInt ->
                    val selected = selectedBgColor == colorInt
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(colorInt))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray,
                                shape = CircleShape
                            )
                            .clickable { selectedBgColor = colorInt }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { showColorPicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Outlined.ColorLens, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Custom Color Picker (All Colors)", maxLines = 1)
            }
            Spacer(Modifier.height(12.dp))
            Text("Photo Size & Stretch-to-Fit", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Passport (1.3×1.5)", "Stamp (2×2.5)", "Custom").forEach { preset ->
                    FilterChip(
                        selected = sizePreset == preset,
                        onClick = {
                            sizePreset = preset
                            if (preset == "Passport (1.3×1.5)") {
                                customWidthText = "1.3"; customHeightText = "1.5"
                            } else if (preset == "Stamp (2×2.5)") {
                                customWidthText = "2"; customHeightText = "2.5"
                            }
                        },
                        label = { Text(preset, maxLines = 1) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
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
                            error = "Enter valid Width and Height."
                            return@Button
                        }
                        if (sourceBitmap == null) {
                            error = "Pick a photo first."
                            return@Button
                        }
                        error = null
                        sizePreset = "Custom"
                        sourceBitmap = sourceBitmap?.let { ImageProcessor.stretchToAspectRatio(it, w, h) }
                        foregroundCutout = foregroundCutout?.let { ImageProcessor.stretchToAspectRatio(it, w, h) }
                        preserveFullImage = true
                        statusNote = "Scaled cleanly to $customWidthText × $customHeightText without cropping!"
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Set") }
            }

            Spacer(Modifier.height(10.dp))
            Text("Print Sheet & Copies", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("A4", "4x6").forEach { s ->
                    FilterChip(selected = sheetType == s, onClick = { sheetType = s }, label = { Text("$s Sheet") })
                }
            }
            if (sheetType == "A4") {
                Text("Real Studio Grid: 6 photos per row", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Per Row:", style = MaterialTheme.typography.bodySmall)
                    listOf(3, 4, 5).forEach { pr ->
                        FilterChip(
                            selected = photosPerRow4x6 == pr,
                            onClick = { photosPerRow4x6 = pr },
                            label = { Text("$pr / row") }
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val copyChoices = if (sheetType == "A4") listOf(6, 8, 12, 24) else listOf(5, 8, 10, 15)
                copyChoices.forEach { c ->
                    FilterChip(selected = copies == c, onClick = { copies = c }, label = { Text("$c") })
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val bmp = composedBitmap ?: run {
                            error = "Please select a photo first."
                            return@Button
                        }
                        processing = true
                        processingMsg = "Creating clean $sheetType sheet..."
                        val perRow = if (sheetType == "A4") 6 else photosPerRow4x6
                        scope.launch(Dispatchers.IO) {
                            val out = ImageProcessor.createPassportSheetPdf(
                                context = context,
                                photo = bmp,
                                copies = copies,
                                sheetType = sheetType,
                                aspectRatio = activeRatio,
                                photosPerRow = perRow,
                                preserveFullImage = preserveFullImage
                            )
                            withContext(Dispatchers.Main) { resultFile = out; processing = false }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Generate Sheet PDF") }
                OutlinedButton(
                    onClick = {
                        val bmp = composedBitmap ?: return@OutlinedButton
                        processing = true
                        processingMsg = "Saving single photo..."
                        scope.launch(Dispatchers.IO) {
                            val single = if (preserveFullImage) {
                                ImageProcessor.stretchToAspectRatio(bmp, activeRatio, 1f)
                            } else {
                                ImageProcessor.cropToAspectRatio(bmp, activeRatio)
                            }
                            val out = FileUtils.newOutputFile(context, "PassportSingle", "jpg", "Passport")
                            FileOutputStream(out).use { single.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                            withContext(Dispatchers.Main) { resultFile = out; processing = false }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Save Single") }
            }
        }

        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Passport Photo Ready") }
    }
}

// Tool 5: Canva/PixelLab-style Photo + Signature Studio (Transparent Ink Overlay or Below Photo)
@Composable
fun SarkariCombinerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var rawSignBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var removePaperBg by remember { mutableStateOf(true) }
    var pickedPaperColor by remember { mutableIntStateOf(AndroidColor.WHITE) }
    var paperTolerance by remember { mutableFloatStateOf(65f) }
    var layoutMode by remember { mutableStateOf("Overlay") } // "Overlay" or "Below"
    var sigX by remember { mutableFloatStateOf(0.55f) }
    var sigY by remember { mutableFloatStateOf(0.76f) }
    var sigScale by remember { mutableFloatStateOf(0.36f) }
    var sigRotation by remember { mutableFloatStateOf(0f) }
    var targetKb by remember { mutableIntStateOf(40) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val cleanSignBitmap = remember(rawSignBitmap, removePaperBg, pickedPaperColor, paperTolerance) {
        val raw = rawSignBitmap ?: return@remember null
        if (removePaperBg) ImageProcessor.makePaperTransparent(raw, pickedPaperColor, paperTolerance.toInt())
        else raw
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val bmp = FileUtils.decodeBitmap(context, uri, 1600)
            withContext(Dispatchers.Main) { photoBitmap = bmp; resultFile = null; error = null }
        }
    }
    val signPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val bmp = FileUtils.decodeBitmap(context, uri, 1200)
            withContext(Dispatchers.Main) { rawSignBitmap = bmp; resultFile = null; error = null }
        }
    }

    fun renderComposed(base: Bitmap, sign: Bitmap?): Bitmap {
        if (sign == null) return base
        return if (layoutMode == "Below") {
            val sigStripH = (base.height * 0.28f).toInt().coerceAtLeast(140)
            val out = Bitmap.createBitmap(base.width, base.height + sigStripH + 8, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(out)
            canvas.drawColor(AndroidColor.WHITE)
            canvas.drawBitmap(base, 0f, 0f, null)
            val maxW = base.width * 0.85f
            val maxH = sigStripH * 0.8f
            val sc = minOf(maxW / sign.width.coerceAtLeast(1), maxH / sign.height.coerceAtLeast(1))
            val dw = sign.width * sc
            val dh = sign.height * sc
            val left = (base.width - dw) / 2f
            val top = base.height + 4f + (sigStripH - dh) / 2f
            canvas.drawBitmap(sign, null, android.graphics.RectF(left, top, left + dw, top + dh), null)
            out
        } else {
            val out = base.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = android.graphics.Canvas(out)
            val rotatedSign = if (sigRotation != 0f) ImageProcessor.rotateBitmap(sign, sigRotation) else sign
            val drawW = out.width * sigScale.coerceIn(0.12f, 0.85f)
            val ratio = rotatedSign.height.toFloat() / rotatedSign.width.coerceAtLeast(1)
            val drawH = drawW * ratio
            val cx = out.width * sigX
            val cy = out.height * sigY
            canvas.drawBitmap(
                rotatedSign,
                null,
                android.graphics.RectF(cx - drawW / 2f, cy - drawH / 2f, cx + drawW / 2f, cy + drawH / 2f),
                null
            )
            out
        }
    }

    ToolScaffold(
        title = "Photo + Sign Studio",
        subtitle = "Clean ink signature overlay & exact KB export",
        onBack = onBack,
        isProcessing = processing,
        processingLabel = "Exporting image..."
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PickerActionButton(
                    label = if (photoBitmap == null) "Add Photo" else "Photo ✓",
                    icon = Icons.Outlined.FaceRetouchingNatural,
                    onClick = { photoPicker.launch("image/*") },
                    modifier = Modifier.weight(1f),
                    isPrimary = photoBitmap == null
                )
                PickerActionButton(
                    label = if (rawSignBitmap == null) "Add Signature" else "Sign ✓",
                    icon = Icons.Outlined.AutoAwesome,
                    onClick = { signPicker.launch("image/*") },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Overlay" to "Drag on Photo", "Below" to "Below Photo").forEach { (key, label) ->
                    FilterChip(
                        selected = layoutMode == key,
                        onClick = { layoutMode = key },
                        label = { Text(label) }
                    )
                }
            }

            // Live Interactive Canvas
            photoBitmap?.let { base ->
                val aspect = (base.width.toFloat() / base.height.toFloat()).coerceIn(0.6f, 1.8f)
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141824)),
                    contentAlignment = Alignment.Center
                ) {
                    if (layoutMode == "Overlay") {
                        BoxWithConstraints(
                            modifier = Modifier
                                .aspectRatio(aspect)
                                .fillMaxSize()
                                .pointerInput(cleanSignBitmap) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        sigX = (sigX + drag.x / size.width).coerceIn(0.05f, 0.95f)
                                        sigY = (sigY + drag.y / size.height).coerceIn(0.05f, 0.95f)
                                    }
                                }
                        ) {
                            val boxW = constraints.maxWidth.toFloat()
                            val boxH = constraints.maxHeight.toFloat()
                            Image(
                                bitmap = base.asImageBitmap(),
                                contentDescription = "Base photo",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.FillBounds
                            )
                            cleanSignBitmap?.let { sig ->
                                val sigAspect = (sig.width.toFloat() / sig.height.coerceAtLeast(1).toFloat()).coerceIn(0.5f, 6f)
                                val drawW = boxW * sigScale
                                val drawH = drawW / sigAspect
                                Image(
                                    bitmap = sig.asImageBitmap(),
                                    contentDescription = "Draggable signature",
                                    modifier = Modifier
                                        .fillMaxWidth(sigScale)
                                        .aspectRatio(sigAspect)
                                        .align(Alignment.TopStart)
                                        .graphicsLayer {
                                            translationX = boxW * sigX - drawW / 2f
                                            translationY = boxH * sigY - drawH / 2f
                                            rotationZ = sigRotation
                                        },
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }
                    } else {
                        val preview = remember(base, cleanSignBitmap, layoutMode) { renderComposed(base, cleanSignBitmap) }
                        Image(
                            bitmap = preview.asImageBitmap(),
                            contentDescription = "Combined preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
                if (layoutMode == "Overlay" && cleanSignBitmap != null) {
                    Spacer(Modifier.height(6.dp))
                    Text("Drag photo area to move signature • Size: ${(sigScale * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                    Slider(value = sigScale, onValueChange = { sigScale = it }, valueRange = 0.15f..0.75f)
                    Text("Rotate: ${sigRotation.toInt()}°", style = MaterialTheme.typography.bodySmall)
                    Slider(value = sigRotation, onValueChange = { sigRotation = it }, valueRange = -45f..45f)
                }
            }

            if (rawSignBitmap != null) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Remove Paper Background (Ink Only)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = removePaperBg, onCheckedChange = { removePaperBg = it })
                }
                if (removePaperBg) {
                    val rawSig = rawSignBitmap!!
                    Text(
                        "Tap the paper area below to pick its exact color (works for yellow/shadowed paper):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                .pointerInput(rawSig) {
                                    detectTapGestures { offset ->
                                        val px = (offset.x / size.width * rawSig.width).toInt().coerceIn(0, rawSig.width - 1)
                                        val py = (offset.y / size.height * rawSig.height).toInt().coerceIn(0, rawSig.height - 1)
                                        pickedPaperColor = rawSig.getPixel(px, py)
                                    }
                                }
                        ) {
                            Image(
                                bitmap = rawSig.asImageBitmap(),
                                contentDescription = "Tap paper color",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.FillBounds
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(pickedPaperColor))
                                .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("BG Removal Strength: ${paperTolerance.toInt()}", style = MaterialTheme.typography.bodySmall)
                    Slider(value = paperTolerance, onValueChange = { paperTolerance = it }, valueRange = 20f..140f)
                }
            }

            Spacer(Modifier.height(10.dp))
            Text("Target Export Size", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(20, 30, 40, 50).forEach { kb ->
                    FilterChip(
                        selected = targetKb == kb,
                        onClick = { targetKb = kb },
                        label = { Text("$kb KB") }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val base = photoBitmap ?: run {
                        error = "Please add a base Photo first."
                        return@Button
                    }
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        val composed = renderComposed(base, cleanSignBitmap)
                        val out = ImageProcessor.compressToExactKb(context, composed, targetKb, "PhotoSign_${targetKb}KB")
                        withContext(Dispatchers.Main) { resultFile = out; processing = false }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Save & Compress to ≤ $targetKb KB") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Photo + Sign Ready") }
    }
}

// Tool 6: Exact KB / MB Image Resizer (with Preview, Original Size, Unit Dropdown & Quality Toggle)
@Composable
fun KbResizerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var srcBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var originalSizeBytes by remember { mutableLongStateOf(0L) }
    var targetValueText by remember { mutableStateOf("50") }
    var unit by remember { mutableStateOf("KB") } // "KB" or "MB"
    var unitMenuExpanded by remember { mutableStateOf(false) }
    var prioritizeQuality by remember { mutableStateOf(true) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val bytes = FileUtils.getUriSizeBytes(context, uri)
            val bmp = FileUtils.decodeBitmap(context, uri, 2048)
            withContext(Dispatchers.Main) {
                srcBitmap = bmp
                originalSizeBytes = bytes
                resultFile = null
                error = null
            }
        }
    }

    ToolScaffold(
        title = "Exact KB Resizer",
        subtitle = "Compress image to custom KB or MB size",
        onBack = onBack,
        isProcessing = processing,
        processingLabel = "Optimizing image size..."
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (srcBitmap == null) "Choose Photo" else "Change Photo",
                icon = Icons.Outlined.PhotoSizeSelectLarge,
                onClick = { picker.launch("image/*") },
                isPrimary = true
            )

            srcBitmap?.let { preview ->
                Spacer(Modifier.height(12.dp))
                Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = "Selected photo preview",
                    modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Original Size: ${if (originalSizeBytes > 0) FileUtils.formatSize(originalSizeBytes) else "Ready"}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Prioritize Sharp Quality", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = prioritizeQuality, onCheckedChange = { prioritizeQuality = it })
            }

            Spacer(Modifier.height(10.dp))
            Text("Compress to file size below", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("20" to "KB", "50" to "KB", "100" to "KB", "1" to "MB").forEach { (v, u) ->
                    FilterChip(
                        selected = targetValueText == v && unit == u,
                        onClick = { targetValueText = v; unit = u },
                        label = { Text("$v $u") }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = targetValueText,
                    onValueChange = { targetValueText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Enter size") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    OutlinedButton(
                        onClick = { unitMenuExpanded = true },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("$unit ▾") }
                    DropdownMenu(expanded = unitMenuExpanded, onDismissRequest = { unitMenuExpanded = false }) {
                        DropdownMenuItem(text = { Text("KB") }, onClick = { unit = "KB"; unitMenuExpanded = false })
                        DropdownMenuItem(text = { Text("MB") }, onClick = { unit = "MB"; unitMenuExpanded = false })
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    val bmp = srcBitmap ?: run {
                        error = "Please choose a photo first."
                        return@Button
                    }
                    val num = targetValueText.toFloatOrNull()
                    if (num == null || num <= 0f) {
                        error = "Enter a valid number."
                        return@Button
                    }
                    val targetKb = if (unit == "MB") (num * 1024).toInt() else num.toInt()
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        val out = ImageProcessor.compressToExactKb(
                            context = context,
                            src = bmp,
                            targetKb = targetKb,
                            prefix = "Resized_${targetValueText}$unit",
                            prioritizeSharpQuality = prioritizeQuality
                        )
                        withContext(Dispatchers.Main) { resultFile = out; processing = false }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Compress to ≤ $targetValueText $unit") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Compressed Image Ready") }
    }
}
