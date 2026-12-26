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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FaceRetouchingNatural
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.docusnap.studio.ui.components.ErrorBanner
import com.docusnap.studio.ui.components.GlassCard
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

// Tool 4: Passport Photo Maker + ML Kit Background Changer
@Composable
fun PassportPhotoScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var foregroundCutout by remember { mutableStateOf<Bitmap?>(null) }
    var selectedBgColor by remember { mutableIntStateOf(AndroidColor.WHITE) }
    var sizePreset by remember { mutableStateOf("Passport (3.5×4.5cm)") }
    var sheetType by remember { mutableStateOf("A4") }
    var copies by remember { mutableIntStateOf(8) }
    var processing by remember { mutableStateOf(false) }
    var processingMsg by remember { mutableStateOf("Processing on-device...") }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val bgOptions = listOf(
        "White" to AndroidColor.WHITE,
        "Sky Blue" to AndroidColor.rgb(187, 222, 251),
        "Royal Blue" to AndroidColor.rgb(33, 150, 243),
        "Red" to AndroidColor.rgb(229, 57, 53)
    )

    val composedBitmap = remember(sourceBitmap, foregroundCutout, selectedBgColor) {
        val fg = foregroundCutout
        if (fg != null) {
            ImageProcessor.applySolidBackground(fg, selectedBgColor)
        } else {
            sourceBitmap
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = FileUtils.decodeBitmap(context, uri, 1600)
                withContext(Dispatchers.Main) {
                    sourceBitmap = bmp
                    foregroundCutout = null
                    resultFile = null
                    error = null
                }
            }
        }
    }

    fun runBgRemoval() {
        val bmp = sourceBitmap ?: return
        processing = true
        processingMsg = "Removing background via ML Kit..."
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
                } else {
                    error = "No clear subject detected. Try a brighter portrait photo."
                }
                processing = false
                segmenter.close()
            }
            .addOnFailureListener { e ->
                error = "ML Kit model unavailable right now: ${e.message}. You can still generate the sheet with the original photo."
                processing = false
                segmenter.close()
            }
    }

    ToolScaffold(
        title = "Passport Photo + BG",
        subtitle = "ML Kit BG removal • Indian 3.5×4.5cm & A4/4×6 sheets",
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
                    modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { runBgRemoval() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Remove Background (On-Device ML Kit)")
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("Background Color Fill", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                bgOptions.forEach { (label, colorInt) ->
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
            Spacer(Modifier.height(12.dp))
            Text("Photo Size Preset", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Passport (3.5×4.5cm)", "Stamp (2×2.5cm)").forEach { preset ->
                    FilterChip(
                        selected = sizePreset == preset,
                        onClick = { sizePreset = preset },
                        label = { Text(preset) }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("Print Sheet & Copies", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("A4", "4x6").forEach { s ->
                    FilterChip(
                        selected = sheetType == s,
                        onClick = { sheetType = s },
                        label = { Text("$s Sheet") }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(6, 8, 12, 24).forEach { c ->
                    FilterChip(
                        selected = copies == c,
                        onClick = { copies = c },
                        label = { Text("$c") }
                    )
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
                        processingMsg = "Creating $sheetType print sheet..."
                        val ratio = if (sizePreset.startsWith("Stamp")) 2.0f / 2.5f else 3.5f / 4.5f
                        scope.launch(Dispatchers.IO) {
                            val out = ImageProcessor.createPassportSheetPdf(context, bmp, copies, sheetType, ratio)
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
                        val ratio = if (sizePreset.startsWith("Stamp")) 2.0f / 2.5f else 3.5f / 4.5f
                        scope.launch(Dispatchers.IO) {
                            val single = ImageProcessor.cropToAspectRatio(bmp, ratio)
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

// Tool 5: Sarkari Form Photo + Signature Combiner
@Composable
fun SarkariCombinerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var signBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var targetKb by remember { mutableIntStateOf(40) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val bmp = FileUtils.decodeBitmap(context, uri, 1200)
            withContext(Dispatchers.Main) { photoBitmap = bmp; resultFile = null }
        }
    }
    val signPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val bmp = FileUtils.decodeBitmap(context, uri, 1200)
            withContext(Dispatchers.Main) { signBitmap = bmp; resultFile = null }
        }
    }

    ToolScaffold(
        title = "Photo + Sign Combiner",
        subtitle = "Merge vertically & auto-compress to 20KB–50KB",
        onBack = onBack,
        isProcessing = processing,
        processingLabel = "Merging & compressing..."
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PickerActionButton(
                    label = if (photoBitmap == null) "Pick Photo" else "Photo ✓",
                    icon = Icons.Outlined.FaceRetouchingNatural,
                    onClick = { photoPicker.launch("image/*") },
                    modifier = Modifier.weight(1f)
                )
                PickerActionButton(
                    label = if (signBitmap == null) "Pick Signature" else "Signature ✓",
                    icon = Icons.Outlined.PhotoSizeSelectLarge,
                    onClick = { signPicker.launch("image/*") },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text("Target Size (Sarkari Form Preset)", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(20, 30, 40, 50).forEach { kb ->
                    FilterChip(
                        selected = targetKb == kb,
                        onClick = { targetKb = kb },
                        label = { Text("${kb} KB") }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val p = photoBitmap
                    val s = signBitmap
                    if (p == null || s == null) {
                        error = "Please select both a Photo and a Signature image."
                        return@Button
                    }
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        val merged = ImageProcessor.combinePhotoAndSignature(p, s)
                        val out = ImageProcessor.compressToExactKb(context, merged, targetKb, "Sarkari_PhotoSign_${targetKb}KB")
                        withContext(Dispatchers.Main) { resultFile = out; processing = false }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Merge & Compress to ≤ ${targetKb} KB") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Form-Ready Combined Image") }
    }
}

// Tool 6: Exact KB Image Resizer
@Composable
fun KbResizerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var srcBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var targetKbText by remember { mutableStateOf("50") }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val bmp = FileUtils.decodeBitmap(context, uri, 1800)
            withContext(Dispatchers.Main) { srcBitmap = bmp; resultFile = null; error = null }
        }
    }

    ToolScaffold(
        title = "Exact KB Resizer",
        subtitle = "Compress any image to exact KB (20, 50, 100 KB)",
        onBack = onBack,
        isProcessing = processing,
        processingLabel = "Optimizing to target KB..."
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (srcBitmap == null) "Pick Image" else "Change Image",
                icon = Icons.Outlined.PhotoSizeSelectLarge,
                onClick = { picker.launch("image/*") },
                isPrimary = true
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("20", "50", "100", "200").forEach { kb ->
                    FilterChip(
                        selected = targetKbText == kb,
                        onClick = { targetKbText = kb },
                        label = { Text("$kb KB") }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = targetKbText,
                onValueChange = { targetKbText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Custom Target Size (KB)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val bmp = srcBitmap ?: run {
                        error = "Please select an image first."
                        return@Button
                    }
                    val targetKb = targetKbText.toIntOrNull() ?: 50
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        val out = ImageProcessor.compressToExactKb(context, bmp, targetKb, "Exact_${targetKb}KB")
                        withContext(Dispatchers.Main) { resultFile = out; processing = false }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Resize to Target KB") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Exact KB Image Ready") }
    }
}
