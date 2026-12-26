package com.docusnap.studio.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.docusnap.studio.utils.FileUtils
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class StudioFile(
    val file: File,
    val name: String,
    val extension: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isPdf: Boolean
)

object FileRepository {

    fun listFiles(context: Context): List<StudioFile> {
        val root = FileUtils.getStudioDir(context)
        return root.walkTopDown()
            .filter { it.isFile && it.length() > 0 }
            .map { f ->
                val ext = f.extension.lowercase()
                StudioFile(
                    file = f,
                    name = f.name,
                    extension = ext,
                    sizeBytes = f.length(),
                    lastModified = f.lastModified(),
                    isPdf = ext == "pdf"
                )
            }
            .sortedByDescending { it.lastModified }
            .toList()
    }

    fun getUriForFile(context: Context, file: File) =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun mimeTypeFor(file: File): String = when (file.extension.lowercase()) {
        "pdf" -> "application/pdf"
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "image/jpeg"
    }

    /**
     * Save generated file permanently to public device Gallery (images)
     * or Downloads folder (PDFs) using MediaStore so it appears immediately.
     */
    fun saveToGalleryOrDownloads(context: Context, file: File): Result<String> = runCatching {
        val mime = mimeTypeFor(file)
        val isPdf = file.extension.equals("pdf", ignoreCase = true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val (collection, relativePath, label) = if (isPdf) {
                Triple(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    "${Environment.DIRECTORY_DOWNLOADS}/DocuSnap",
                    "Downloads/DocuSnap"
                )
            } else {
                Triple(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    "${Environment.DIRECTORY_PICTURES}/DocuSnap",
                    "Gallery (Pictures/DocuSnap)"
                )
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(collection, values)
                ?: error("Could not create destination file")
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(file).use { input -> input.copyTo(out) }
            } ?: error("Could not write file")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Saved to $label"
        } else {
            val baseDir = if (isPdf) {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            } else {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            }
            val targetDir = File(baseDir, "DocuSnap")
            if (!targetDir.exists()) targetDir.mkdirs()
            val dest = File(targetDir, file.name)
            file.copyTo(dest, overwrite = true)
            if (!isPdf) {
                val mediaScan = Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE).apply {
                    data = android.net.Uri.fromFile(dest)
                }
                context.sendBroadcast(mediaScan)
            }
            if (isPdf) "Saved to Downloads/DocuSnap" else "Saved to Gallery"
        }
    }

    fun clearAllDrafts(context: Context): Int = FileUtils.clearDraftCache(context)

    fun openFile(context: Context, file: File) {
        val uri = getUriForFile(context, file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeTypeFor(file))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Open with"))
        }
    }

    fun shareFile(context: Context, file: File) {
        val uri = getUriForFile(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeTypeFor(file)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
        }
    }

    fun printPdf(context: Context, file: File) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = file.nameWithoutExtension
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        runCatching {
            printManager.print(jobName, adapter, null)
        }
    }

    fun deleteFile(file: File): Boolean = runCatching { file.delete() }.getOrDefault(false)
}
