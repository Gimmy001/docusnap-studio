package com.docusnap.studio.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.RoundedCornerShape
import coil.compose.AsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.docusnap.studio.data.FileRepository
import com.docusnap.studio.data.StudioFile
import com.docusnap.studio.ui.components.GlassCard
import com.docusnap.studio.ui.theme.AccentPdfSuite
import com.docusnap.studio.ui.theme.AccentPhotoForm
import com.docusnap.studio.utils.FileUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MyFilesScreen() {
    val context = LocalContext.current
    var allFiles by remember { mutableStateOf<List<StudioFile>>(emptyList()) }
    var filter by remember { mutableStateOf("All") } // All, PDFs, Images

    fun refresh() {
        allFiles = FileRepository.listFiles(context)
    }

    LaunchedEffect(Unit) { refresh() }

    val displayed = remember(allFiles, filter) {
        when (filter) {
            "PDFs" -> allFiles.filter { it.isPdf }
            "Images" -> allFiles.filter { !it.isPdf }
            else -> allFiles
        }
    }
    val df = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "My Files",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val totalSize = allFiles.sumOf { it.sizeBytes }
                    Text(
                        text = "${allFiles.size} recent draft(s) • ${FileUtils.formatSize(totalSize)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (allFiles.isNotEmpty()) {
                    IconButton(onClick = {
                        val removed = FileRepository.clearAllDrafts(context)
                        Toast.makeText(context, "Cleared $removed temp file(s)", Toast.LENGTH_SHORT).show()
                        refresh()
                    }) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Clear temp files",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                IconButton(onClick = { refresh() }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "PDFs", "Images").forEach { tab ->
                    FilterChip(
                        selected = filter == tab,
                        onClick = { filter = tab },
                        label = { Text(tab) }
                    )
                }
            }
        }

        if (displayed.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "No files yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Any PDF, ID card sheet, passport photo or image you create appears here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(displayed, key = { it.file.absolutePath }) { item ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { FileRepository.openFile(context, item.file) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.isPdf) {
                            Icon(
                                imageVector = Icons.Outlined.PictureAsPdf,
                                contentDescription = null,
                                tint = AccentPdfSuite,
                                modifier = Modifier.size(44.dp)
                            )
                        } else {
                            AsyncImage(
                                model = item.file,
                                contentDescription = item.name,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${FileUtils.formatSize(item.sizeBytes)} • ${df.format(Date(item.lastModified))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = {
                            FileRepository.saveToGalleryOrDownloads(context, item.file)
                                .onSuccess { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                                .onFailure { err -> Toast.makeText(context, "Save failed: ${err.message}", Toast.LENGTH_SHORT).show() }
                        }) {
                            Icon(Icons.Outlined.Download, contentDescription = "Save to device")
                        }
                        IconButton(onClick = { FileRepository.openFile(context, item.file) }) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = "Open")
                        }
                        IconButton(onClick = { FileRepository.shareFile(context, item.file) }) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share")
                        }
                        if (item.isPdf) {
                            IconButton(onClick = { FileRepository.printPdf(context, item.file) }) {
                                Icon(Icons.Outlined.Print, contentDescription = "Print")
                            }
                        }
                        IconButton(onClick = {
                            FileRepository.deleteFile(item.file)
                            refresh()
                        }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}
