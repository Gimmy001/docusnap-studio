package com.docusnap.studio.ui.screens.tools

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.docusnap.studio.ui.components.ErrorBanner
import com.docusnap.studio.ui.components.GlassCard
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

// Tool 7: PDF Password Remover
@Composable
fun PdfUnlockScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var sizeBytes by remember { mutableLongStateOf(0L) }
    var password by remember { mutableStateOf("") }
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
                withContext(Dispatchers.Main) { sizeBytes = sz }
            }
        }
    }

    ToolScaffold("PDF Unlock", "Permanently remove e-Aadhaar & bank passwords", onBack, processing, "Unlocking PDF...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "Pick Locked PDF" else fileName,
                icon = Icons.Outlined.LockOpen,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
            PdfMetaPreviewCard(fileName = fileName, previewBitmap = null, pageCount = 0, sizeBytes = sizeBytes)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Current PDF Password") },
                visualTransformation = PasswordVisualTransformation(),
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
                            val out = PdfProcessor.unlockPdf(context, target, password)
                            withContext(Dispatchers.Main) { resultFile = out }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) { error = "Incorrect password or unreadable PDF: ${e.message}" }
                        } finally {
                            withContext(Dispatchers.Main) { processing = false }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Unlock & Save Permanently") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Unlocked PDF Saved") }
    }
}

// Tool 8: Lock / Protect PDF with Password
@Composable
fun PdfLockScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var sizeBytes by remember { mutableLongStateOf(0L) }
    var pageCount by remember { mutableIntStateOf(0) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var password by remember { mutableStateOf("") }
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

    ToolScaffold("Protect PDF", "Encrypt PDF with 128-bit password lock", onBack, processing, "Encrypting PDF...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "Pick PDF to Lock" else fileName,
                icon = Icons.Outlined.Lock,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
            PdfMetaPreviewCard(fileName, previewBitmap, pageCount, sizeBytes)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Set New Password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val target = uri ?: run { error = "Pick a PDF first."; return@Button }
                    if (password.isBlank()) { error = "Enter a password to lock this PDF."; return@Button }
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        try {
                            val out = PdfProcessor.lockPdf(context, target, password)
                            withContext(Dispatchers.Main) { resultFile = out }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) { error = e.message ?: "Failed to encrypt PDF" }
                        } finally {
                            withContext(Dispatchers.Main) { processing = false }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Encrypt & Save PDF") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Password-Protected PDF Ready") }
    }
}

// Tool 9: Merge PDFs (with Move Up / Move Down reorder & Remove buttons)
@Composable
fun PdfMergeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { picked ->
        if (picked.isNotEmpty()) { uris = uris + picked; resultFile = null; error = null }
    }

    ToolScaffold("Merge PDFs", "Combine multiple PDFs in custom order", onBack, processing, "Merging PDFs...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (uris.isEmpty()) "Select 2+ PDF Files" else "Add More PDFs (${uris.size} Selected)",
                icon = Icons.Outlined.CallMerge,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
            if (uris.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                uris.forEachIndexed { idx, u ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${idx + 1}. ${FileUtils.getDisplayName(context, u)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (idx > 0) {
                                    uris = uris.toMutableList().apply {
                                        val tmp = this[idx - 1]; this[idx - 1] = this[idx]; this[idx] = tmp
                                    }
                                }
                            },
                            enabled = idx > 0
                        ) { Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(18.dp)) }
                        IconButton(
                            onClick = {
                                if (idx < uris.lastIndex) {
                                    uris = uris.toMutableList().apply {
                                        val tmp = this[idx + 1]; this[idx + 1] = this[idx]; this[idx] = tmp
                                    }
                                }
                            },
                            enabled = idx < uris.lastIndex
                        ) { Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(18.dp)) }
                        IconButton(onClick = { uris = uris.toMutableList().apply { removeAt(idx) } }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (uris.size < 2) { error = "Select at least 2 PDF files to merge."; return@Button }
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        try {
                            val out = PdfProcessor.mergePdfs(context, uris)
                            withContext(Dispatchers.Main) { resultFile = out }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) { error = e.message ?: "Failed to merge PDFs" }
                        } finally {
                            withContext(Dispatchers.Main) { processing = false }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Merge ${uris.size} PDFs") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Merged PDF Saved") }
    }
}

// Tool 10: Split / Extract Pages (with PDF preview & page count)
@Composable
fun PdfSplitScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var sizeBytes by remember { mutableLongStateOf(0L) }
    var pageCount by remember { mutableIntStateOf(0) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pageSpec by remember { mutableStateOf("1") }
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

    ToolScaffold("Split / Extract Pages", "Extract selected pages e.g. 1,3-5", onBack, processing, "Extracting pages...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "Pick PDF" else fileName,
                icon = Icons.Outlined.CallSplit,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
            PdfMetaPreviewCard(fileName, previewBitmap, pageCount, sizeBytes)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = pageSpec,
                onValueChange = { pageSpec = it },
                label = { Text(if (pageCount > 0) "Pages to extract (1–$pageCount, e.g. 1,3-5)" else "Pages to extract (e.g. 1, 3-5)") },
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
                            val out = PdfProcessor.splitPdf(context, target, pageSpec)
                            withContext(Dispatchers.Main) { resultFile = out }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) { error = e.message ?: "Failed to split PDF" }
                        } finally {
                            withContext(Dispatchers.Main) { processing = false }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Extract Selected Pages") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Extracted PDF Ready") }
    }
}

// Tool 11: Compress PDF (Presets + Target KB Slider & Custom Input + Preview)
@Composable
fun PdfCompressScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var originalSizeBytes by remember { mutableLongStateOf(0L) }
    var pageCount by remember { mutableIntStateOf(0) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var mode by remember { mutableStateOf("Target KB") }
    var level by remember { mutableStateOf("Balanced") }
    var targetKbSlider by remember { mutableFloatStateOf(200f) }
    var targetKbText by remember { mutableStateOf("200") }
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
                val bytes = FileUtils.getUriSizeBytes(context, picked)
                val rendered = PdfProcessor.renderPagePreview(context, picked, 0, scale = 0.9f)
                withContext(Dispatchers.Main) {
                    originalSizeBytes = bytes
                    previewBitmap = rendered?.first
                    pageCount = rendered?.second ?: 0
                    val suggested = ((bytes / 1024L) / 2L).coerceIn(50L, 1500L).toInt()
                    if (bytes > 0) {
                        targetKbSlider = suggested.toFloat()
                        targetKbText = suggested.toString()
                    }
                }
            }
        }
    }

    ToolScaffold("Compress PDF", "Shrink size while keeping text razor-sharp", onBack, processing, "Optimizing PDF...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "Pick PDF" else fileName,
                icon = Icons.Outlined.Compress,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
            PdfMetaPreviewCard(fileName, previewBitmap, pageCount, originalSizeBytes)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Target KB", "Preset").forEach { m ->
                    FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                }
            }
            Spacer(Modifier.height(8.dp))
            if (mode == "Preset") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Strong", "Balanced", "High Quality").forEach { opt ->
                        FilterChip(selected = level == opt, onClick = { level = opt }, label = { Text(opt) })
                    }
                }
            } else {
                Text("Target Size: ${targetKbText.ifBlank { "200" }} KB", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = targetKbSlider.coerceIn(30f, 2000f),
                    onValueChange = {
                        targetKbSlider = it
                        targetKbText = it.toInt().toString()
                    },
                    valueRange = 30f..2000f
                )
                OutlinedTextField(
                    value = targetKbText,
                    onValueChange = {
                        val digits = it.filter { c -> c.isDigit() }
                        targetKbText = digits
                        digits.toFloatOrNull()?.let { f -> targetKbSlider = f.coerceIn(30f, 2000f) }
                    },
                    label = { Text("Custom Target Size (KB)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val target = uri ?: run { error = "Pick a PDF first."; return@Button }
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        try {
                            val out = if (mode == "Target KB") {
                                val kb = targetKbText.toIntOrNull() ?: 200
                                PdfProcessor.compressPdfToTargetKb(context, target, kb)
                            } else {
                                val (q, scale) = when (level) {
                                    "Strong" -> 0.35f to 1.0f
                                    "High Quality" -> 0.78f to 1.6f
                                    else -> 0.55f to 1.25f
                                }
                                PdfProcessor.compressPdf(context, target, q, scale)
                            }
                            withContext(Dispatchers.Main) { resultFile = out }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) { error = e.message ?: "Failed to compress PDF" }
                        } finally {
                            withContext(Dispatchers.Main) { processing = false }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Compress PDF") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "Compressed PDF Saved") }
    }
}

// Tool 12: Image to PDF (with horizontal thumbnail preview strip)
@Composable
fun ImageToPdfScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { picked ->
        if (picked.isNotEmpty()) { uris = uris + picked; resultFile = null; error = null }
    }

    ToolScaffold("Image to PDF", "Convert one or more photos into A4 PDF", onBack, processing, "Building A4 PDF...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (uris.isEmpty()) "Select Images" else "Add More Images (${uris.size} Selected)",
                icon = Icons.Outlined.PictureAsPdf,
                onClick = { picker.launch("image/*") },
                isPrimary = true
            )
            if (uris.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(uris) { idx, imgUri ->
                        Box(modifier = Modifier.size(width = 92.dp, height = 114.dp)) {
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
            Button(
                onClick = {
                    if (uris.isEmpty()) { error = "Select at least one image."; return@Button }
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        try {
                            val out = PdfProcessor.imagesToPdf(context, uris)
                            withContext(Dispatchers.Main) { resultFile = out }
                        } catch (e: Exception) {
                            withContext(Dispatchers.Main) { error = e.message ?: "Failed to create PDF" }
                        } finally {
                            withContext(Dispatchers.Main) { processing = false }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Convert ${uris.size} Image(s) to PDF") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "A4 PDF Created") }
    }
}
