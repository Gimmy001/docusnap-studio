package com.docusnap.studio.ui.screens.tools

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CropRotate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.LayersClear
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.docusnap.studio.ui.components.ErrorBanner
import com.docusnap.studio.ui.components.GlassCard
import com.docusnap.studio.ui.components.InteractiveCropDialog
import com.docusnap.studio.ui.components.MultiSaveResultCard
import com.docusnap.studio.ui.components.PickerActionButton
import com.docusnap.studio.ui.components.ResultFileCard
import com.docusnap.studio.ui.components.ToolScaffold
import com.docusnap.studio.utils.FileUtils
import com.docusnap.studio.utils.ImageProcessor
import com.docusnap.studio.utils.InvoiceItem
import com.docusnap.studio.utils.PdfProcessor
import com.docusnap.studio.utils.QrUtils
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

// Tool 19: Image Format Converter (JPG/PNG/WebP) with Preview & Original Size
@Composable
fun FormatConverterScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var srcBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var originalSize by remember { mutableLongStateOf(0L) }
    var format by remember { mutableStateOf("PNG") }
    var quality by remember { mutableFloatStateOf(92f) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val size = FileUtils.getUriSizeBytes(context, uri)
            val bmp = FileUtils.decodeBitmap(context, uri, 2048)
            withContext(Dispatchers.Main) {
                srcBitmap = bmp
                originalSize = size
                resultFile = null
            }
        }
    }

    ToolScaffold("Convert & EXIF Clean", "JPG, PNG, WebP & strip GPS/EXIF", onBack, processing) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (srcBitmap == null) "Pick Image" else "Change Image",
                icon = Icons.Outlined.Transform,
                onClick = { picker.launch("image/*") },
                isPrimary = true
            )
            srcBitmap?.let { bmp ->
                Spacer(Modifier.height(12.dp))
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Selected image preview",
                    modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${bmp.width} × ${bmp.height} px" + if (originalSize > 0) " • ${FileUtils.formatSize(originalSize)}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("JPG", "PNG", "WebP").forEach { fmt ->
                    FilterChip(selected = format == fmt, onClick = { format = fmt }, label = { Text(fmt) })
                }
            }
            if (format != "PNG") {
                Spacer(Modifier.height(8.dp))
                Text("Quality: ${quality.toInt()}%", style = MaterialTheme.typography.titleSmall)
                Slider(value = quality, onValueChange = { quality = it }, valueRange = 20f..100f)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "GPS location & camera EXIF metadata are automatically removed on export.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val bmp = srcBitmap ?: return@Button
                    processing = true
                    scope.launch(Dispatchers.IO) {
                        val out = ImageProcessor.convertFormat(context, bmp, format, quality.toInt())
                        withContext(Dispatchers.Main) { resultFile = out; processing = false }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Convert & Clean EXIF ($format)") }
        }
        resultFile?.let { ResultFileCard(it, label = "Converted & EXIF Cleaned ($format)") }
    }
}

// Tool 20: EXIF Metadata Stripper with Preview
@Composable
fun ExifStripperScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var srcBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var originalSize by remember { mutableLongStateOf(0L) }
    var exifTags by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val size = FileUtils.getUriSizeBytes(context, uri)
            val tags = ImageProcessor.readExifSummary(context, uri)
            val bmp = FileUtils.decodeBitmap(context, uri, 2048)
            withContext(Dispatchers.Main) {
                exifTags = tags
                srcBitmap = bmp
                originalSize = size
                resultFile = null
            }
        }
    }

    ToolScaffold("EXIF Stripper", "Remove GPS, camera & device metadata", onBack, processing) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (srcBitmap == null) "Pick Photo to Inspect" else "Change Photo",
                icon = Icons.Outlined.LayersClear,
                onClick = { picker.launch("image/*") },
                isPrimary = true
            )
            srcBitmap?.let { bmp ->
                Spacer(Modifier.height(12.dp))
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Photo preview",
                    modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Fit
                )
                if (originalSize > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Original: ${FileUtils.formatSize(originalSize)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (exifTags.isEmpty()) "No EXIF metadata found." else "Detected Metadata (${exifTags.size} tags):",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                exifTags.forEach { (k, v) ->
                    Text("• $k: $v", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        processing = true
                        scope.launch(Dispatchers.IO) {
                            val out = ImageProcessor.stripExifAndSave(context, bmp)
                            withContext(Dispatchers.Main) { resultFile = out; processing = false }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Strip All EXIF & Save Clean Copy") }
            }
        }
        resultFile?.let { ResultFileCard(it, label = "EXIF Metadata Stripped") }
    }
}

// Tool 21: Batch Image Compressor with Thumbnail Strip & Save All
@Composable
fun BatchCompressScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var quality by remember { mutableFloatStateOf(65f) }
    var processing by remember { mutableStateOf(false) }
    var savedFiles by remember { mutableStateOf<List<File>>(emptyList()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { list ->
        if (list.isNotEmpty()) { uris = list; savedFiles = emptyList() }
    }

    ToolScaffold("Batch Compressor", "Compress multiple images at once", onBack, processing, "Compressing images...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (uris.isEmpty()) "Select Multiple Images" else "${uris.size} Image(s) Selected",
                icon = Icons.Outlined.HideImage,
                onClick = { picker.launch("image/*") },
                isPrimary = true
            )
            if (uris.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(uris) { idx, imgUri ->
                        Box(modifier = Modifier.size(width = 86.dp, height = 104.dp)) {
                            AsyncImage(
                                model = imgUri,
                                contentDescription = "Selected image ${idx + 1}",
                                modifier = Modifier.matchParentSize().clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .clickable { uris = uris.toMutableList().also { list -> list.removeAt(idx) } },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("JPEG Quality: ${quality.toInt()}%", style = MaterialTheme.typography.titleSmall)
            Slider(value = quality, onValueChange = { quality = it }, valueRange = 20f..95f)
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    if (uris.isEmpty()) return@Button
                    processing = true
                    scope.launch(Dispatchers.IO) {
                        val outputs = mutableListOf<File>()
                        uris.forEachIndexed { idx, uri ->
                            val bmp = FileUtils.decodeBitmap(context, uri, 1800) ?: return@forEachIndexed
                            val out = FileUtils.newOutputFile(context, "Batch_${idx + 1}", "jpg", "Images")
                            FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.JPEG, quality.toInt(), it) }
                            outputs.add(out)
                        }
                        withContext(Dispatchers.Main) { savedFiles = outputs; processing = false }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Compress All (${uris.size})") }
        }
        MultiSaveResultCard(files = savedFiles, label = "Batch Compression Complete")
    }
}

// Tool 22: Crop & Rotate Image (Minimal Gallery-style Studio Editor)
@Composable
fun CropRotateScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf<Bitmap?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val bmp = FileUtils.decodeBitmap(context, uri, 2048)
            withContext(Dispatchers.Main) {
                if (bmp != null) {
                    working = bmp
                    showEditor = true
                    resultFile = null
                }
            }
        }
    }

    if (showEditor && working != null) {
        InteractiveCropDialog(
            source = working!!,
            initialRatioLabel = "Free",
            onDismiss = { showEditor = false },
            onApply = { edited ->
                working = edited
                showEditor = false
            }
        )
    }

    ToolScaffold("Crop & Rotate", "Free crop, adjust, filter & straighten", onBack, processing) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton("Pick Image", Icons.Outlined.CropRotate, { picker.launch("image/*") }, isPrimary = true)
            working?.let { bmp ->
                Spacer(Modifier.height(12.dp))
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Preview",
                    modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Dimensions: ${bmp.width} × ${bmp.height} px",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showEditor = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.CropRotate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Studio Editor")
                    }
                    OutlinedButton(
                        onClick = { working = ImageProcessor.rotateBitmap(bmp, 90f) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.RotateRight, contentDescription = null)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        processing = true
                        scope.launch(Dispatchers.IO) {
                            val out = FileUtils.newOutputFile(context, "Edited", "jpg", "Images")
                            FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                            withContext(Dispatchers.Main) { resultFile = out; processing = false }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Save Edited Image") }
            }
        }
        resultFile?.let { ResultFileCard(it, label = "Edited Image Ready") }
    }
}

// Tool 23: QR Code & Barcode Generator
@Composable
fun QrGeneratorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var formatName by remember { mutableStateOf("QR Code") }
    var generated by remember { mutableStateOf<Bitmap?>(null) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    ToolScaffold("QR & Barcode Maker", "Create QR, Code128 & EAN-13", onBack) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Enter URL, UPI link, Text, or Digits") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("QR Code", "Code 128", "EAN-13").forEach { fmt ->
                    FilterChip(selected = formatName == fmt, onClick = { formatName = fmt }, label = { Text(fmt) })
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val (fmt, w, h) = when (formatName) {
                        "Code 128" -> Triple(BarcodeFormat.CODE_128, 900, 320)
                        "EAN-13" -> Triple(BarcodeFormat.EAN_13, 900, 340)
                        else -> Triple(BarcodeFormat.QR_CODE, 720, 720)
                    }
                    val bmp = QrUtils.generateCode(text, fmt, w, h)
                    if (bmp != null) {
                        generated = bmp
                        error = null
                        resultFile = null
                    } else {
                        error = "Invalid input for $formatName (EAN-13 requires 12 or 13 digits)."
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Generate $formatName")
            }
        }
        generated?.let { bmp ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Generated code",
                    modifier = Modifier.fillMaxWidth().height(230.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val out = FileUtils.newOutputFile(context, "QR_${formatName.replace(" ", "")}", "png", "Images")
                        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        resultFile = out
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Prepare PNG to Save") }
            }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Code Image Ready") }
    }
}

// Tool 24: Live QR/Barcode Scanner with Torch Toggle, Error Display & Smart Open Link
@Composable
fun LiveQrScannerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var scannedValue by remember { mutableStateOf<String?>(null) }
    var scannerError by remember { mutableStateOf<String?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPermission = granted
    }

    ToolScaffold("Live QR Scanner", "Instant camera QR & barcode scanner", onBack) {
        if (!hasCameraPermission) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Camera permission is required for live QR/Barcode scanning.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Grant Camera Permission") }
            }
        } else {
            val executor = remember { Executors.newSingleThreadExecutor() }
            DisposableEffect(Unit) { onDispose { executor.shutdown() } }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener({
                                val provider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }
                                val scanner = BarcodeScanning.getClient()
                                val analysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                    .also { ia ->
                                        ia.setAnalyzer(executor) { imageProxy ->
                                            val mediaImage = imageProxy.image
                                            if (mediaImage != null) {
                                                val input = InputImage.fromMediaImage(
                                                    mediaImage,
                                                    imageProxy.imageInfo.rotationDegrees
                                                )
                                                scanner.process(input)
                                                    .addOnSuccessListener { barcodes ->
                                                        val raw = barcodes.firstOrNull()?.rawValue
                                                        if (!raw.isNullOrBlank()) {
                                                            scannedValue = raw
                                                            scannerError = null
                                                        }
                                                    }
                                                    .addOnFailureListener {
                                                        scannerError = "Scanner engine preparing... Keep internet ON briefly and try again."
                                                    }
                                                    .addOnCompleteListener { imageProxy.close() }
                                            } else {
                                                imageProxy.close()
                                            }
                                        }
                                    }
                                runCatching {
                                    provider.unbindAll()
                                    cameraRef = provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        analysis
                                    )
                                }.onFailure { e ->
                                    scannerError = "Could not open camera: ${e.message}"
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        },
                        modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(16.dp))
                    )
                    // Torch toggle overlay
                    IconButton(
                        onClick = {
                            torchOn = !torchOn
                            cameraRef?.cameraControl?.enableTorch(torchOn)
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    ) {
                        Icon(
                            imageVector = if (torchOn) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                            contentDescription = "Flashlight",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        scannerError?.let { ErrorBanner(it) }

        scannedValue?.let { value ->
            val isUrl = value.startsWith("http://", ignoreCase = true) || value.startsWith("https://", ignoreCase = true)
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Scanned Result", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Spacer(Modifier.height(6.dp))
                Text(value, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Scanned Code", value))
                            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy")
                    }
                    if (isUrl) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(value)))
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Link")
                        }
                    }
                }
            }
        }
    }
}

// Tool 25: Quick PDF Receipt / Invoice Maker with Live Totals & Safe Currency Formatting
@Composable
fun InvoiceMakerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date()) }
    var businessName by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var invoiceNo by remember { mutableStateOf("INV-101") }
    var gstText by remember { mutableStateOf("18") }
    var notes by remember { mutableStateOf("Thank you for your business!") }
    var itemDesc by remember { mutableStateOf("") }
    var itemQty by remember { mutableStateOf("1") }
    var itemPrice by remember { mutableStateOf("") }
    val items = remember { mutableStateListOf<InvoiceItem>() }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val subtotal = items.sumOf { it.quantity * it.unitPrice }
    val gstPct = gstText.toDoubleOrNull() ?: 0.0
    val taxAmount = subtotal * (gstPct / 100.0)
    val grandTotal = subtotal + taxAmount

    ToolScaffold("Invoice / Receipt PDF", "Build clean A4 bills & GST receipts", onBack, processing) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(businessName, { businessName = it }, label = { Text("Business / Shop Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(customerName, { customerName = it }, label = { Text("Customer Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(invoiceNo, { invoiceNo = it }, label = { Text("Invoice No") }, modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(
                    gstText,
                    { gstText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("GST %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(0.7f),
                    singleLine = true
                )
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("Add Line Item", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(itemDesc, { itemDesc = it }, label = { Text("Item / Service Description") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    itemQty,
                    { itemQty = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Qty") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.7f),
                    singleLine = true
                )
                OutlinedTextField(
                    itemPrice,
                    { itemPrice = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Rate (Rs.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Button(
                    onClick = {
                        val qty = itemQty.toIntOrNull() ?: 1
                        val price = itemPrice.toDoubleOrNull() ?: return@Button
                        if (itemDesc.isBlank()) return@Button
                        items.add(InvoiceItem(itemDesc.trim(), qty, price))
                        itemDesc = ""; itemQty = "1"; itemPrice = ""
                    },
                    shape = RoundedCornerShape(12.dp)
                ) { Icon(Icons.Outlined.Add, contentDescription = "Add") }
            }
            if (items.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                items.forEachIndexed { idx, line ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(line.description, style = MaterialTheme.typography.bodyMedium)
                            Text("${line.quantity} × Rs. ${line.unitPrice} = Rs. ${line.quantity * line.unitPrice}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { items.removeAt(idx) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = String.format(Locale.US, "Subtotal: Rs. %.2f • GST: Rs. %.2f • Total: Rs. %.2f", subtotal, taxAmount, grandTotal),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(notes, { notes = it }, label = { Text("Footer Note") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (items.isEmpty()) {
                        error = "Add at least one item to generate an invoice."
                        return@Button
                    }
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        val out = PdfProcessor.createInvoicePdf(
                            context = context,
                            businessName = businessName,
                            customerName = customerName,
                            invoiceNo = invoiceNo.ifBlank { "INV-101" },
                            dateStr = today,
                            items = items.toList(),
                            gstPercent = gstPct,
                            notes = notes
                        )
                        withContext(Dispatchers.Main) { resultFile = out; processing = false }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Generate A4 Invoice PDF") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Invoice PDF Ready") }
    }
}
