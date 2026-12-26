package com.docusnap.studio.ui.screens.tools

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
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

// Tool 7: PDF Password Remover
@Composable
fun PdfUnlockScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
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

// Tool 9: Merge PDFs
@Composable
fun PdfMergeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { picked ->
        if (picked.isNotEmpty()) { uris = picked; resultFile = null; error = null }
    }

    ToolScaffold("Merge PDFs", "Combine multiple PDF files in order", onBack, processing, "Merging PDFs...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (uris.isEmpty()) "Select 2+ PDF Files" else "${uris.size} PDFs Selected",
                icon = Icons.Outlined.CallMerge,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
            if (uris.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                uris.forEachIndexed { idx, u ->
                    Text(
                        "${idx + 1}. ${FileUtils.getDisplayName(context, u)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

// Tool 10: Split / Extract Pages
@Composable
fun PdfSplitScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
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
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = pageSpec,
                onValueChange = { pageSpec = it },
                label = { Text("Pages to extract (e.g. 1, 3-5)") },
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

// Tool 11: Compress PDF
@Composable
fun PdfCompressScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("Balanced") }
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

    ToolScaffold("Compress PDF", "Reduce PDF file size offline", onBack, processing, "Compressing PDF...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (fileName.isBlank()) "Pick PDF" else fileName,
                icon = Icons.Outlined.Compress,
                onClick = { picker.launch(arrayOf("application/pdf")) },
                isPrimary = true
            )
            Spacer(Modifier.height(12.dp))
            Text("Compression Preset", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Strong", "Balanced", "High Quality").forEach { opt ->
                    FilterChip(selected = level == opt, onClick = { level = opt }, label = { Text(opt) })
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val target = uri ?: run { error = "Pick a PDF first."; return@Button }
                    val (q, scale) = when (level) {
                        "Strong" -> 0.35f to 1.0f
                        "High Quality" -> 0.78f to 1.6f
                        else -> 0.55f to 1.25f
                    }
                    processing = true
                    error = null
                    scope.launch(Dispatchers.IO) {
                        try {
                            val out = PdfProcessor.compressPdf(context, target, q, scale)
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

// Tool 12: Image to PDF
@Composable
fun ImageToPdfScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var processing by remember { mutableStateOf(false) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { picked ->
        if (picked.isNotEmpty()) { uris = picked; resultFile = null; error = null }
    }

    ToolScaffold("Image to PDF", "Convert one or more photos into A4 PDF", onBack, processing, "Building A4 PDF...") {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            PickerActionButton(
                label = if (uris.isEmpty()) "Select Images" else "${uris.size} Images Selected",
                icon = Icons.Outlined.PictureAsPdf,
                onClick = { picker.launch("image/*") },
                isPrimary = true
            )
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
            ) { Text("Convert ${uris.size} Images to PDF") }
        }
        error?.let { ErrorBanner(it) }
        resultFile?.let { ResultFileCard(it, label = "A4 PDF Created") }
    }
}
