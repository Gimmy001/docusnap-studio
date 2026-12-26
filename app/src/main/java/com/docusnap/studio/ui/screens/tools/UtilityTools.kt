package com.docusnap.studio.ui.screens.tools

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CropRotate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.LayersClear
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
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.docusnap.studio.ui.components.ErrorBanner
import com.docusnap.studio.ui.components.GlassCard
import com.docusnap.studio.ui.components.InteractiveCropDialog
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

// Tool 19: Image Format Converter (JPG/PNG/WebP)
@Composable
fun FormatConverterScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var srcBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var format by remember { mutableStateOf("PNG") }
    var quality by remember { mutableFloatStateOf(92f) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val bmp = FileUtils.decodeBitmap(context, uri, 2048)
            withContext(Dispatchers.Main) { srcBitmap = bmp; resultFile = null }
        }
    }

    ToolScaffold("Format Converter", "Convert JPG, PNG & WebP offline", onBack, processing) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton("Pick Image", Icons.Outlined.Transform, { picker.launch("image/*") }, isPrimary = true)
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
            Spacer(Modifier.height(12.dp))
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
            ) { Text("Convert to $format") }
        }
        resultFile?.let { ResultFileCard(it, label = "Converted to $format") }
    }
}

// Tool 20: EXIF Metadata Stripper
@Composable
fun ExifStripperScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var srcBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var exifTags by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch(Dispatchers.IO) {
            val tags = ImageProcessor.readExifSummary(context, uri)
            val bmp = FileUtils.decodeBitmap(context, uri, 2048)
            withContext(Dispatchers.Main) { exifTags = tags; srcBitmap = bmp; resultFile = null }
        }
    }

    ToolScaffold("EXIF Stripper", "Remove GPS, camera & device metadata", onBack, processing) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton("Pick Photo to Inspect", Icons.Outlined.LayersClear, { picker.launch("image/*") }, isPrimary = true)
            if (srcBitmap != null) {
                Spacer(Modifier.height(12.dp))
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
                        val bmp = srcBitmap ?: return@Button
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

// Tool 21: Batch Image Compressor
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

    ToolScaffold("Batch Compressor", "Compress multiple images at once offline", onBack, processing) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (uris.isEmpty()) "Select Multiple Images" else "${uris.size} Images Selected",
                icon = Icons.Outlined.HideImage,
                onClick = { picker.launch("image/*") },
                isPrimary = true
            )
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
                            val bmp = FileUtils.decodeBitmap(context, uri, 1600) ?: return@forEachIndexed
                            val out = FileUtils.newOutputFile(context, "Batch_${idx + 1}", "jpg", "Images")
                            FileOutputStream(out).use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality.toInt(), it) }
                            outputs.add(out)
                        }
                        withContext(Dispatchers.Main) { savedFiles = outputs; processing = false }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Compress All (${uris.size})") }
        }
        savedFiles.firstOrNull()?.let {
            ResultFileCard(it, label = "Compressed ${savedFiles.size} images (view all in My Files)")
        }
    }
}

// Tool 22: Crop & Rotate Image (Free Crop, Aspect Ratios, Custom W×H & Angle Straighten)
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

    ToolScaffold("Crop & Rotate", "Free crop, aspect ratios & angle straighten", onBack, processing) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton("Pick Image", Icons.Outlined.CropRotate, { picker.launch("image/*") }, isPrimary = true)
            working?.let { bmp ->
                Spacer(Modifier.height(12.dp))
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Preview",
                    modifier = Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(12.dp)),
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
                        Text("Edit Crop / Angle")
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
                            val out = FileUtils.newOutputFile(context, "Cropped", "jpg", "Images")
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

    ToolScaffold("QR & Barcode Maker", "Generate QR, Code128 & EAN-13 offline", onBack) {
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
                ) { Text("Save PNG to My Files") }
            }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Code Image Saved") }
    }
}

// Tool 24: Live QR/Barcode Scanner (CameraX + Play Services ML Kit)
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
                                                    if (!raw.isNullOrBlank()) scannedValue = raw
                                                }
                                                .addOnCompleteListener { imageProxy.close() }
                                        } else {
                                            imageProxy.close()
                                        }
                                    }
                                }
                            runCatching {
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis
                                )
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(16.dp))
                )
            }
        }

        scannedValue?.let { value ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Scanned Result", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Spacer(Modifier.height(6.dp))
                Text(value, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Scanned Code", value))
                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Copy Result")
                }
            }
        }
    }
}

// Tool 25: Quick PDF Receipt / Invoice Maker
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

    ToolScaffold("Invoice / Receipt PDF", "Create clean offline A4 bills & GST receipts", onBack, processing) {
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
                    label = { Text("Rate (₹)") },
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
                            Text("${line.quantity} × ₹${line.unitPrice} = ₹${line.quantity * line.unitPrice}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { items.removeAt(idx) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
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
                            gstPercent = gstText.toDoubleOrNull() ?: 0.0,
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
