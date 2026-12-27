package com.docusnap.studio.ui.screens.tools

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CropRotate
import androidx.compose.material.icons.outlined.PersonPin
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Tool 9: Photo + Name & Date of Photo (DOP) Maker for SSC / UPSC / Railway / Sarkari Exams
@Composable
fun PhotoNameDopScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date()) }

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showCropDialog by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var dopText by remember { mutableStateOf(today) }
    var targetKb by remember { mutableIntStateOf(40) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = FileUtils.decodeBitmap(context, uri, 1800)
                withContext(Dispatchers.Main) {
                    if (bmp != null) {
                        sourceBitmap = bmp
                        showCropDialog = true
                        resultFile = null
                        error = null
                    }
                }
            }
        }
    }

    if (showCropDialog && sourceBitmap != null) {
        InteractiveCropDialog(
            source = sourceBitmap!!,
            initialRatioLabel = "Passport",
            onDismiss = { showCropDialog = false },
            onApply = { cropped ->
                sourceBitmap = cropped
                showCropDialog = false
            }
        )
    }

    fun renderPhotoWithDop(photo: Bitmap, name: String, date: String): Bitmap {
        val outW = 1050 // Crisp 300 DPI for 3.5cm width
        val photoH = 1160
        val stripH = 190
        val outH = photoH + stripH
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(out)
        canvas.drawColor(AndroidColor.WHITE)

        val cropped = ImageProcessor.cropToAspectRatio(photo, outW.toFloat() / photoH.toFloat())
        val imgPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG).apply {
            isFilterBitmap = true
            isDither = true
        }
        canvas.drawBitmap(cropped, null, RectF(0f, 0f, outW.toFloat(), photoH.toFloat()), imgPaint)

        val borderPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(30, 41, 59)
            style = AndroidPaint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRect(3f, 3f, outW - 3f, outH - 3f, borderPaint)
        canvas.drawLine(0f, photoH.toFloat(), outW.toFloat(), photoH.toFloat(), borderPaint)

        val namePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.BLACK
            textAlign = AndroidPaint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 54f
        }
        val datePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(20, 20, 28)
            textAlign = AndroidPaint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 44f
        }

        val cleanName = name.trim().uppercase(Locale.US).ifBlank { "YOUR NAME" }
        val cleanDate = date.trim().ifBlank { today }
        canvas.drawText(cleanName, outW / 2f, photoH + 78f, namePaint)
        canvas.drawText("DOP: $cleanDate", outW / 2f, photoH + 146f, datePaint)
        return out
    }

    val previewBitmap = remember(sourceBitmap, fullName, dopText) {
        sourceBitmap?.let { renderPhotoWithDop(it, fullName, dopText) }
    }

    ToolScaffold(
        title = "Photo + Name & DOP",
        subtitle = "Add exam name & date strip at 300 DPI",
        onBack = onBack,
        isProcessing = processing,
        processingLabel = "Generating DOP photo..."
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (sourceBitmap == null) "Pick Portrait Photo" else "Change Photo",
                icon = Icons.Outlined.PersonPin,
                onClick = { picker.launch("image/*") },
                isPrimary = true
            )
            previewBitmap?.let { preview ->
                Spacer(Modifier.height(12.dp))
                Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = "Photo with Name & DOP preview",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showCropDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Outlined.CropRotate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Crop / Adjust Photo")
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full Name (Printed in UPPERCASE)") },
                placeholder = { Text("e.g. RAHUL KUMAR") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = dopText,
                onValueChange = { dopText = it },
                label = { Text("Date of Photo (DOP)") },
                placeholder = { Text("DD-MM-YYYY") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Text("Target File Size", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(20, 30, 40, 50).forEach { kb ->
                    FilterChip(
                        selected = targetKb == kb,
                        onClick = { targetKb = kb },
                        label = { Text("$kb KB") }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val src = sourceBitmap ?: run {
                        error = "Pick a portrait photo first."
                        return@Button
                    }
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        val rendered = renderPhotoWithDop(src, fullName, dopText)
                        val out = ImageProcessor.compressToExactKb(context, rendered, targetKb, "Photo_DOP_${targetKb}KB")
                        withContext(Dispatchers.Main) {
                            resultFile = out
                            processing = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Create & Export ≤ $targetKb KB") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Photo + Name & DOP Ready") }
    }
}

// Tool 29: Combined QR & Barcode Studio (Generate + Live Scan)
@Composable
fun QrStudioScreen(onBack: () -> Unit) {
    var mode by remember { mutableStateOf("Generate") }
    if (mode == "Scan") {
        LiveQrScannerScreen(onBack = { mode = "Generate" })
    } else {
        QrGeneratorWithScanSwitch(
            onBack = onBack,
            onSwitchToScanner = { mode = "Scan" }
        )
    }
}

@Composable
private fun QrGeneratorWithScanSwitch(
    onBack: () -> Unit,
    onSwitchToScanner: () -> Unit
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var formatName by remember { mutableStateOf("QR Code") }
    var generated by remember { mutableStateOf<Bitmap?>(null) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    ToolScaffold("QR & Barcode Studio", "Generate QR/Barcodes or scan live", onBack) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
                selected = true,
                onClick = { },
                label = { Text("Generate") },
                leadingIcon = { Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = false,
                onClick = onSwitchToScanner,
                label = { Text("Scan Live") },
                leadingIcon = { Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.weight(1f)
            )
        }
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
                        "Code 128" -> Triple(com.google.zxing.BarcodeFormat.CODE_128, 1200, 420)
                        "EAN-13" -> Triple(com.google.zxing.BarcodeFormat.EAN_13, 1200, 440)
                        else -> Triple(com.google.zxing.BarcodeFormat.QR_CODE, 960, 960)
                    }
                    val bmp = com.docusnap.studio.utils.QrUtils.generateCode(text, fmt, w, h)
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
                        java.io.FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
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
