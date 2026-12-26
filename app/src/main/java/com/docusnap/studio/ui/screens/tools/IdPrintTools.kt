package com.docusnap.studio.ui.screens.tools

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.docusnap.studio.ui.components.ErrorBanner
import com.docusnap.studio.ui.components.GlassCard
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

// Tool 1: Aadhaar / ID Card A4 Print Layout
@Composable
fun IdCardA4PrintScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var frontBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var backBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var copies by remember { mutableIntStateOf(1) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val frontPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = FileUtils.decodeBitmap(context, uri, 1800)
                withContext(Dispatchers.Main) { frontBitmap = bmp; resultFile = null; error = null }
            }
        }
    }
    val backPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = FileUtils.decodeBitmap(context, uri, 1800)
                withContext(Dispatchers.Main) { backBitmap = bmp; resultFile = null; error = null }
            }
        }
    }

    ToolScaffold(
        title = "ID Card A4 Print",
        subtitle = "Standard 85.6 × 54 mm with dashed cut lines",
        onBack = onBack,
        isProcessing = processing,
        processingLabel = "Generating A4 print PDF..."
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("1. Pick Card Sides", style = MaterialTheme.typography.titleMedium)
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
                        Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = "Front preview",
                            modifier = Modifier.weight(1f).height(95.dp).clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                    backBitmap?.let {
                        Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = "Back preview",
                            modifier = Modifier.weight(1f).height(95.dp).clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("2. Copies on A4 Sheet", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..4).forEach { count ->
                    FilterChip(
                        selected = copies == count,
                        onClick = { copies = count },
                        label = { Text("$count ${if (count == 1) "Copy" else "Copies"}") }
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
                            val out = ImageProcessor.createIdCardA4Pdf(context, f, backBitmap, copies)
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
                Text("Generate A4 Print PDF")
            }
        }

        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "A4 Print Sheet Ready") }
    }
}

// Tool 2: e-Aadhaar Smart Bottom-Card Slicer
@Composable
fun EAadhaarSlicerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fullPage by remember { mutableStateOf<Bitmap?>(null) }
    var topPercent by remember { mutableFloatStateOf(0.71f) }
    var copies by remember { mutableIntStateOf(1) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            processing = true
            error = null
            scope.launch(Dispatchers.IO) {
                val rendered = PdfProcessor.renderPagePreview(context, uri, 0, scale = 2.0f)
                withContext(Dispatchers.Main) {
                    processing = false
                    if (rendered != null) {
                        fullPage = rendered.first
                        resultFile = null
                    } else {
                        error = "Could not render PDF. If password-protected, use PDF Unlock first."
                    }
                }
            }
        }
    }

    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = FileUtils.decodeBitmap(context, uri, 2200)
                withContext(Dispatchers.Main) { fullPage = bmp; resultFile = null; error = null }
            }
        }
    }

    ToolScaffold(
        title = "e-Aadhaar Card Slicer",
        subtitle = "Slice bottom card area & arrange cleanly on A4",
        onBack = onBack,
        isProcessing = processing,
        processingLabel = "Slicing e-Aadhaar card..."
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("1. Select Unlocked e-Aadhaar", style = MaterialTheme.typography.titleMedium)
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
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("2. Adjust Cut Line (${(topPercent * 100).toInt()}% from top)", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = topPercent,
                    onValueChange = { topPercent = it },
                    valueRange = 0.50f..0.85f
                )
                val cropY = (page.height * topPercent).toInt().coerceIn(0, page.height - 20)
                val previewSlice = remember(page, topPercent) {
                    Bitmap.createBitmap(page, 0, cropY, page.width, page.height - cropY)
                }
                Image(
                    bitmap = previewSlice.asImageBitmap(),
                    contentDescription = "Sliced bottom card preview",
                    modifier = Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(10.dp))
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
                                val midX = previewSlice.width / 2
                                val front = Bitmap.createBitmap(previewSlice, 0, 0, midX, previewSlice.height)
                                val back = Bitmap.createBitmap(previewSlice, midX, 0, previewSlice.width - midX, previewSlice.height)
                                val out = ImageProcessor.createIdCardA4Pdf(context, front, back, copies, "eAadhaar_Card_A4")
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
                    Text("Arrange Sliced Card on A4 PDF")
                }
            }
        }

        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "e-Aadhaar A4 Sheet Ready") }
    }
}

// Tool 3: Old Xerox / Document Cleaner
@Composable
fun XeroxCleanerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember { mutableStateOf<Bitmap?>(null) }
    var contrast by remember { mutableFloatStateOf(1.85f) }
    var binaryMode by remember { mutableStateOf(true) }
    var cleaned by remember { mutableStateOf<Bitmap?>(null) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = FileUtils.decodeBitmap(context, uri, 1800)
                withContext(Dispatchers.Main) {
                    original = bmp
                    cleaned = bmp?.let { ImageProcessor.applyXeroxCleanup(it, contrast, -35f, binaryMode) }
                    resultFile = null
                }
            }
        }
    }

    ToolScaffold(
        title = "Xerox Doc Cleaner",
        subtitle = "High-contrast B&W enhancement for faded papers",
        onBack = onBack,
        isProcessing = processing
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = "Pick Document Photo",
                icon = Icons.Outlined.AutoFixHigh,
                onClick = { picker.launch("image/*") },
                isPrimary = true
            )
            Spacer(Modifier.height(12.dp))
            Text("Contrast Strength: ${String.format("%.2f", contrast)}", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = contrast,
                onValueChange = { contrast = it },
                valueRange = 1.1f..2.8f,
                onValueChangeFinished = {
                    original?.let { src ->
                        cleaned = ImageProcessor.applyXeroxCleanup(src, contrast, -35f, binaryMode)
                    }
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Crisp White Background Threshold", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = binaryMode,
                    onCheckedChange = {
                        binaryMode = it
                        original?.let { src ->
                            cleaned = ImageProcessor.applyXeroxCleanup(src, contrast, -35f, binaryMode)
                        }
                    }
                )
            }
        }

        cleaned?.let { preview ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Enhanced Preview", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = "Cleaned scan",
                    modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            processing = true
                            scope.launch(Dispatchers.IO) {
                                val out = FileUtils.newOutputFile(context, "XeroxClean", "jpg", "Images")
                                FileOutputStream(out).use { preview.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                                withContext(Dispatchers.Main) { resultFile = out; processing = false }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Save JPG") }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        onClick = {
                            processing = true
                            scope.launch(Dispatchers.IO) {
                                val tmp = File.createTempFile("xerox_", ".jpg", context.cacheDir)
                                FileOutputStream(tmp).use { preview.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                                val out = PdfProcessor.imagesToPdf(context, listOf(Uri.fromFile(tmp)), "XeroxClean")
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
