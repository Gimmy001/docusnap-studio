package com.docusnap.studio.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.docusnap.studio.utils.ImageProcessor
import kotlin.math.abs

private enum class PenStyle(val label: String, val widthMultiplier: Float, val alpha: Int) {
    BALLPOINT("Ballpoint", 1.0f, 255),
    FOUNTAIN("Fountain", 1.45f, 235),
    MARKER("Marker", 2.35f, 215)
}

/**
 * Tightly trim transparent padding around drawn/cleaned signature ink so the transform box hugs the ink.
 */
private fun trimTransparentBounds(src: Bitmap, padding: Int = 18): Bitmap {
    val w = src.width
    val h = src.height
    val pixels = IntArray(w * h)
    src.getPixels(pixels, 0, w, 0, 0, w, h)
    var minX = w
    var minY = h
    var maxX = 0
    var maxY = 0
    var found = false
    for (y in 0 until h) {
        val rowOffset = y * w
        for (x in 0 until w) {
            if (AndroidColor.alpha(pixels[rowOffset + x]) > 15) {
                found = true
                if (x < minX) minX = x
                if (y < minY) minY = y
                if (x > maxX) maxX = x
                if (y > maxY) maxY = y
            }
        }
    }
    if (!found) return src
    val l = (minX - padding).coerceAtLeast(0)
    val t = (minY - padding).coerceAtLeast(0)
    val r = (maxX + padding).coerceAtMost(w)
    val b = (maxY + padding).coerceAtMost(h)
    val cw = (r - l).coerceAtLeast(16)
    val ch = (b - t).coerceAtLeast(16)
    return Bitmap.createBitmap(src, l, t, cw, ch)
}

/**
 * Full-Screen 9:16 Signature Pad with:
 * - 3 Ink Colors: Black, Blue, Red
 * - 3 Pen Styles: Ballpoint, Fountain, Marker
 * - Precision Rubber Eraser (pixel-accurate CLEAR without clearing the whole signature)
 * - Undo, Clear All, Done (exports tightly trimmed transparent bitmap)
 */
@Composable
fun FullScreenSignaturePadDialog(
    onDismiss: () -> Unit,
    onDone: (Bitmap) -> Unit
) {
    val canvasW = 720
    val canvasH = 1280
    var backingBitmap by remember { mutableStateOf(Bitmap.createBitmap(canvasW, canvasH, Bitmap.Config.ARGB_8888)) }
    var drawVersion by remember { mutableIntStateOf(0) }
    val undoStack = remember { mutableStateListOf<Bitmap>() }
    var lastPoint by remember { mutableStateOf<Offset?>(null) }

    val inkColors = listOf(
        "Black" to AndroidColor.rgb(20, 22, 28),
        "Blue" to AndroidColor.rgb(20, 52, 164),
        "Red" to AndroidColor.rgb(198, 40, 40)
    )
    var selectedColor by remember { mutableIntStateOf(inkColors.first().second) }
    var selectedStyle by remember { mutableStateOf(PenStyle.BALLPOINT) }
    var eraserMode by remember { mutableStateOf(false) }
    var strokeSize by remember { mutableFloatStateOf(10f) }

    fun pushUndo() {
        undoStack.add(backingBitmap.copy(Bitmap.Config.ARGB_8888, true))
        if (undoStack.size > 8) undoStack.removeAt(0)
    }

    fun drawSegment(from: Offset, to: Offset, viewW: Float, viewH: Float) {
        val canvas = AndroidCanvas(backingBitmap)
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
            if (eraserMode) {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                strokeWidth = strokeSize * 2.8f
            } else {
                color = selectedColor
                alpha = selectedStyle.alpha
                strokeWidth = strokeSize * selectedStyle.widthMultiplier
            }
        }
        val fx = from.x / viewW.coerceAtLeast(1f) * canvasW
        val fy = from.y / viewH.coerceAtLeast(1f) * canvasH
        val tx = to.x / viewW.coerceAtLeast(1f) * canvasW
        val ty = to.y / viewH.coerceAtLeast(1f) * canvasH
        val p = AndroidPath().apply {
            moveTo(fx, fy)
            lineTo(tx, ty)
        }
        canvas.drawPath(p, paint)
        drawVersion++
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0E121A)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Top action bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Signature Pad",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (undoStack.isNotEmpty()) {
                                    backingBitmap = undoStack.removeAt(undoStack.lastIndex)
                                    drawVersion++
                                }
                            },
                            enabled = undoStack.isNotEmpty()
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.Undo,
                                contentDescription = "Undo",
                                tint = if (undoStack.isNotEmpty()) Color.White else Color.Gray
                            )
                        }
                        IconButton(
                            onClick = {
                                pushUndo()
                                backingBitmap = Bitmap.createBitmap(canvasW, canvasH, Bitmap.Config.ARGB_8888)
                                drawVersion++
                            }
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear All", tint = Color(0xFFFF8A80))
                        }
                    }
                }

                // Spacious 9:16 White Drawing Area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(9f / 16f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .border(2.dp, Color(0xFF3F51B5), RoundedCornerShape(16.dp))
                            .pointerInput(selectedColor, selectedStyle, eraserMode, strokeSize) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        pushUndo()
                                        lastPoint = start
                                        drawSegment(start, start + Offset(0.5f, 0.5f), size.width.toFloat(), size.height.toFloat())
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val prev = lastPoint ?: change.position
                                        drawSegment(prev, change.position, size.width.toFloat(), size.height.toFloat())
                                        lastPoint = change.position
                                    },
                                    onDragEnd = { lastPoint = null },
                                    onDragCancel = { lastPoint = null }
                                )
                            }
                    ) {
                        // Subtle signing guide line in center
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val guideY = size.height * 0.58f
                            drawLine(
                                color = Color(0xFFE0E5F2),
                                start = Offset(size.width * 0.08f, guideY),
                                end = Offset(size.width * 0.92f, guideY),
                                strokeWidth = 3f
                            )
                            // Touch drawVersion so Canvas invalidates immediately on every stroke
                            if (drawVersion >= 0) {
                                drawImage(
                                    image = backingBitmap.asImageBitmap(),
                                    dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt())
                                )
                            }
                        }
                    }
                }

                // Ink Colors + Rubber Eraser toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        inkColors.forEach { (name, colorInt) ->
                            val selected = !eraserMode && selectedColor == colorInt
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(colorInt))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) Color(0xFFFFCA28) else Color.LightGray,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        eraserMode = false
                                        selectedColor = colorInt
                                    }
                            )
                        }
                    }
                    FilterChip(
                        selected = eraserMode,
                        onClick = { eraserMode = !eraserMode },
                        label = { Text("Eraser", maxLines = 1) },
                        leadingIcon = { Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }

                // Pen styles + Size slider
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PenStyle.entries.forEach { st ->
                        val sel = !eraserMode && selectedStyle == st
                        FilterChip(
                            selected = sel,
                            onClick = {
                                eraserMode = false
                                selectedStyle = st
                            },
                            label = { Text(st.label, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (eraserMode) "Eraser Size: ${strokeSize.toInt()}" else "Pen Size: ${strokeSize.toInt()}",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Slider(
                        value = strokeSize,
                        onValueChange = { strokeSize = it },
                        valueRange = 6f..34f,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Bottom actions
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Cancel") }
                    Button(
                        onClick = { onDone(trimTransparentBounds(backingBitmap)) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFCA28), contentColor = Color.Black),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Use Signature", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

/**
 * Gallery Signature Crop + Smart Auto-BG Remover + Eyedropper Erase + Undo Dialog.
 */
@Composable
fun GallerySignatureDialog(
    source: Bitmap,
    onDismiss: () -> Unit,
    onDone: (Bitmap) -> Unit
) {
    var step by remember { mutableIntStateOf(0) } // 0 = Crop frame, 1 = Remove BG & Eyedropper
    var leftEdge by remember { mutableFloatStateOf(0.05f) }
    var rightEdge by remember { mutableFloatStateOf(0.95f) }
    var topEdge by remember { mutableFloatStateOf(0.20f) }
    var bottomEdge by remember { mutableFloatStateOf(0.80f) }
    var activeHandle by remember { mutableStateOf("NONE") }

    var workingBitmap by remember { mutableStateOf(source) }
    val undoStack = remember { mutableStateListOf<Bitmap>() }
    var tolerance by remember { mutableFloatStateOf(65f) }
    var pickedPaperColor by remember { mutableIntStateOf(AndroidColor.WHITE) }
    var inkDarkness by remember { mutableFloatStateOf(45f) }
    var inkColorMode by remember { mutableStateOf("Original") } // Original, Black, Blue

    val previewBitmap = remember(workingBitmap, inkDarkness, inkColorMode) {
        enhanceSignatureInk(workingBitmap, inkDarkness.toInt(), inkColorMode)
    }

    fun pushUndo() {
        undoStack.add(workingBitmap.copy(Bitmap.Config.ARGB_8888, true))
        if (undoStack.size > 12) undoStack.removeAt(0)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0E121A)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (step == 0) "1. Crop Signature" else "2. Clean Background",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    if (step == 1) {
                        IconButton(
                            onClick = {
                                if (undoStack.isNotEmpty()) workingBitmap = undoStack.removeAt(undoStack.lastIndex)
                            },
                            enabled = undoStack.isNotEmpty()
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.Undo,
                                contentDescription = "Undo",
                                tint = if (undoStack.isNotEmpty()) Color.White else Color.Gray
                            )
                        }
                    }
                }

                // Canvas Preview
                val activeImg = if (step == 0) source else workingBitmap
                val aspect = (activeImg.width.toFloat() / activeImg.height.coerceAtLeast(1).toFloat()).coerceIn(0.55f, 2.2f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF1F2430)),
                    contentAlignment = Alignment.Center
                ) {
                    if (step == 0) {
                        Box(modifier = Modifier.aspectRatio(aspect).fillMaxSize()) {
                            Image(
                                bitmap = source.asImageBitmap(),
                                contentDescription = "Crop signature",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.FillBounds
                            )
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(source) {
                                        val tol = 0.14f
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                val nx = (start.x / size.width).coerceIn(0f, 1f)
                                                val ny = (start.y / size.height).coerceIn(0f, 1f)
                                                activeHandle = when {
                                                    abs(nx - leftEdge) < tol && abs(ny - topEdge) < tol -> "TL"
                                                    abs(nx - rightEdge) < tol && abs(ny - topEdge) < tol -> "TR"
                                                    abs(nx - leftEdge) < tol && abs(ny - bottomEdge) < tol -> "BL"
                                                    abs(nx - rightEdge) < tol && abs(ny - bottomEdge) < tol -> "BR"
                                                    abs(ny - topEdge) < tol && nx in leftEdge..rightEdge -> "T"
                                                    abs(ny - bottomEdge) < tol && nx in leftEdge..rightEdge -> "B"
                                                    abs(nx - leftEdge) < tol && ny in topEdge..bottomEdge -> "L"
                                                    abs(nx - rightEdge) < tol && ny in topEdge..bottomEdge -> "R"
                                                    nx in leftEdge..rightEdge && ny in topEdge..bottomEdge -> "MOVE"
                                                    else -> "NONE"
                                                }
                                            },
                                            onDragEnd = { activeHandle = "NONE" },
                                            onDrag = { change, drag ->
                                                change.consume()
                                                val dx = drag.x / size.width
                                                val dy = drag.y / size.height
                                                val minS = 0.10f
                                                when (activeHandle) {
                                                    "MOVE" -> {
                                                        val w = rightEdge - leftEdge
                                                        val h = bottomEdge - topEdge
                                                        leftEdge = (leftEdge + dx).coerceIn(0f, 1f - w)
                                                        rightEdge = leftEdge + w
                                                        topEdge = (topEdge + dy).coerceIn(0f, 1f - h)
                                                        bottomEdge = topEdge + h
                                                    }
                                                    "L" -> leftEdge = (leftEdge + dx).coerceIn(0f, rightEdge - minS)
                                                    "R" -> rightEdge = (rightEdge + dx).coerceIn(leftEdge + minS, 1f)
                                                    "T" -> topEdge = (topEdge + dy).coerceIn(0f, bottomEdge - minS)
                                                    "B" -> bottomEdge = (bottomEdge + dy).coerceIn(topEdge + minS, 1f)
                                                    "TL" -> { leftEdge = (leftEdge + dx).coerceIn(0f, rightEdge - minS); topEdge = (topEdge + dy).coerceIn(0f, bottomEdge - minS) }
                                                    "TR" -> { rightEdge = (rightEdge + dx).coerceIn(leftEdge + minS, 1f); topEdge = (topEdge + dy).coerceIn(0f, bottomEdge - minS) }
                                                    "BL" -> { leftEdge = (leftEdge + dx).coerceIn(0f, rightEdge - minS); bottomEdge = (bottomEdge + dy).coerceIn(topEdge + minS, 1f) }
                                                    "BR" -> { rightEdge = (rightEdge + dx).coerceIn(leftEdge + minS, 1f); bottomEdge = (bottomEdge + dy).coerceIn(topEdge + minS, 1f) }
                                                }
                                            }
                                        )
                                    }
                            ) {
                                val l = size.width * leftEdge
                                val t = size.height * topEdge
                                val r = size.width * rightEdge
                                val b = size.height * bottomEdge
                                drawRect(Color.Black.copy(alpha = 0.55f), Offset(0f, 0f), Size(size.width, t))
                                drawRect(Color.Black.copy(alpha = 0.55f), Offset(0f, b), Size(size.width, size.height - b))
                                drawRect(Color.Black.copy(alpha = 0.55f), Offset(0f, t), Size(l, b - t))
                                drawRect(Color.Black.copy(alpha = 0.55f), Offset(r, t), Size(size.width - r, b - t))

                                drawRect(Color.White, Offset(l, t), Size((r - l).coerceAtLeast(1f), (b - t).coerceAtLeast(1f)), style = Stroke(5f))
                                listOf(Offset(l, t), Offset(r, t), Offset(l, b), Offset(r, b)).forEach { pt ->
                                    drawCircle(Color(0xFFFFCA28), radius = 15f, center = pt)
                                    drawCircle(Color.White, radius = 7f, center = pt)
                                }
                            }
                        }
                    } else {
                        // Step 1: Eyedropper tap/drag directly on signature image to erase paper color
                        Box(
                            modifier = Modifier
                                .aspectRatio(aspect)
                                .fillMaxSize()
                                .background(Color(0xFFE8ECF4))
                                .pointerInput(workingBitmap, tolerance) {
                                    detectTapGestures { offset ->
                                        val px = (offset.x / size.width * workingBitmap.width).toInt().coerceIn(0, workingBitmap.width - 1)
                                        val py = (offset.y / size.height * workingBitmap.height).toInt().coerceIn(0, workingBitmap.height - 1)
                                        val color = workingBitmap.getPixel(px, py)
                                        if (AndroidColor.alpha(color) > 10) {
                                            pushUndo()
                                            pickedPaperColor = color
                                            workingBitmap = ImageProcessor.makePaperTransparent(workingBitmap, color, tolerance.toInt())
                                        }
                                    }
                                }
                                .pointerInput(workingBitmap, tolerance) {
                                    detectDragGestures(
                                        onDragStart = { start ->
                                            val px = (start.x / size.width * workingBitmap.width).toInt().coerceIn(0, workingBitmap.width - 1)
                                            val py = (start.y / size.height * workingBitmap.height).toInt().coerceIn(0, workingBitmap.height - 1)
                                            val color = workingBitmap.getPixel(px, py)
                                            if (AndroidColor.alpha(color) > 10) {
                                                pushUndo()
                                                pickedPaperColor = color
                                                workingBitmap = ImageProcessor.makePaperTransparent(workingBitmap, color, tolerance.toInt())
                                            }
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val px = (change.position.x / size.width * workingBitmap.width).toInt().coerceIn(0, workingBitmap.width - 1)
                                            val py = (change.position.y / size.height * workingBitmap.height).toInt().coerceIn(0, workingBitmap.height - 1)
                                            val color = workingBitmap.getPixel(px, py)
                                            if (AndroidColor.alpha(color) > 10) {
                                                pickedPaperColor = color
                                                workingBitmap = ImageProcessor.makePaperTransparent(workingBitmap, color, tolerance.toInt())
                                            }
                                        }
                                    )
                                }
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cell = 14.dp.toPx()
                                val cols = (size.width / cell).toInt() + 1
                                val rows = (size.height / cell).toInt() + 1
                                for (r in 0 until rows) {
                                    for (c in 0 until cols) {
                                        val isLight = (r + c) % 2 == 0
                                        drawRect(
                                            color = if (isLight) Color(0xFFFFFFFF) else Color(0xFFE2E8F0),
                                            topLeft = Offset(c * cell, r * cell),
                                            size = Size(cell, cell)
                                        )
                                    }
                                }
                            }
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = "Clean signature preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.FillBounds
                            )
                        }
                    }
                }

                if (step == 0) {
                    Text(
                        "Drag the thick white corners/edges tightly around your signature.",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF94A3B8)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) { Text("Cancel", color = Color.White) }
                        Button(
                            onClick = {
                                val x = (source.width * leftEdge).toInt().coerceIn(0, source.width - 16)
                                val y = (source.height * topEdge).toInt().coerceIn(0, source.height - 16)
                                val w = (source.width * (rightEdge - leftEdge)).toInt().coerceIn(16, source.width - x)
                                val h = (source.height * (bottomEdge - topEdge)).toInt().coerceIn(16, source.height - y)
                                workingBitmap = Bitmap.createBitmap(source, x, y, w, h)
                                undoStack.clear()
                                step = 1
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFCA28), contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.Crop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Next: Clean BG", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text(
                        "Tap Auto Remove BG, then adjust Ink Darkness or Ink Color so faint strokes look bold and crisp.",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(pickedPaperColor))
                                .border(2.dp, Color.White, CircleShape)
                        )
                        Icon(Icons.Outlined.Colorize, contentDescription = null, tint = Color(0xFFFFCA28), modifier = Modifier.size(18.dp))
                        Text("BG Strength: ${tolerance.toInt()}", color = Color.White, style = MaterialTheme.typography.bodySmall)
                        Slider(
                            value = tolerance,
                            onValueChange = { tolerance = it },
                            valueRange = 20f..140f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ink Darkness: ${inkDarkness.toInt()}%", color = Color.White, style = MaterialTheme.typography.bodySmall)
                        Slider(
                            value = inkDarkness,
                            onValueChange = { inkDarkness = it },
                            valueRange = 0f..100f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Ink Color:", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                        listOf("Original", "Black", "Blue").forEach { mode ->
                            val selected = inkColorMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { inkColorMode = mode },
                                label = { Text(mode, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFFFFCA28),
                                    selectedLabelColor = Color.Black,
                                    containerColor = Color(0xFF1F2937),
                                    labelColor = Color.White
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = Color(0xFF64748B),
                                    selectedBorderColor = Color(0xFFFFCA28)
                                )
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                pushUndo()
                                // Sample top-left corner color for smart auto-paper detection
                                val sampleColor = workingBitmap.getPixel(4.coerceAtMost(workingBitmap.width - 1), 4.coerceAtMost(workingBitmap.height - 1))
                                pickedPaperColor = sampleColor
                                workingBitmap = ImageProcessor.makePaperTransparent(workingBitmap, sampleColor, tolerance.toInt())
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Auto Remove BG", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { step = 0 },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF94A3B8)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) { Text("Back", color = Color.White) }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF94A3B8)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) { Text("Cancel", color = Color.White) }
                        Button(
                            onClick = { onDone(trimTransparentBounds(previewBitmap)) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFCA28), contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Use Signature", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

private fun enhanceSignatureInk(src: Bitmap, darknessPercent: Int, inkColorMode: String): Bitmap {
    if (darknessPercent <= 0 && inkColorMode == "Original") return src
    val w = src.width
    val h = src.height
    if (w <= 0 || h <= 0) return src

    val pixels = IntArray(w * h)
    src.getPixels(pixels, 0, w, 0, 0, w, h)
    val outPixels = IntArray(w * h)
    val d = (darknessPercent / 100f).coerceIn(0f, 1f)
    val rgbDarkFactor = 1f - d * 0.78f

    for (i in pixels.indices) {
        val px = pixels[i]
        val a = AndroidColor.alpha(px)
        if (a <= 14) {
            outPixels[i] = 0
            continue
        }
        val boostedA = (a + (255 - a) * d * 0.94f).toInt().coerceIn(0, 255)
        val (r, g, b) = when (inkColorMode) {
            "Black" -> Triple(15, 23, 42)
            "Blue" -> Triple(20, 52, 164)
            else -> Triple(
                (AndroidColor.red(px) * rgbDarkFactor).toInt().coerceIn(0, 255),
                (AndroidColor.green(px) * rgbDarkFactor).toInt().coerceIn(0, 255),
                (AndroidColor.blue(px) * rgbDarkFactor).toInt().coerceIn(0, 255)
            )
        }
        outPixels[i] = AndroidColor.argb(boostedA, r, g, b)
    }

    // Subtle stroke thickening for faint/broken thin loops when darkness >= 50%
    if (darknessPercent >= 50 && w > 2 && h > 2) {
        val strength = ((darknessPercent - 45) / 55f).coerceIn(0f, 1f)
        val boldPixels = outPixels.copyOf()
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val curA = AndroidColor.alpha(outPixels[idx])
                if (curA < 180) {
                    val left = outPixels[idx - 1]
                    val right = outPixels[idx + 1]
                    val up = outPixels[idx - w]
                    val down = outPixels[idx + w]
                    var bestPx = 0
                    var bestA = 0
                    if (AndroidColor.alpha(left) > bestA) { bestA = AndroidColor.alpha(left); bestPx = left }
                    if (AndroidColor.alpha(right) > bestA) { bestA = AndroidColor.alpha(right); bestPx = right }
                    if (AndroidColor.alpha(up) > bestA) { bestA = AndroidColor.alpha(up); bestPx = up }
                    if (AndroidColor.alpha(down) > bestA) { bestA = AndroidColor.alpha(down); bestPx = down }
                    if (bestA >= 110) {
                        val dilateA = (bestA * (0.45f + strength * 0.5f)).toInt().coerceIn(curA, 255)
                        boldPixels[idx] = AndroidColor.argb(
                            dilateA,
                            AndroidColor.red(bestPx),
                            AndroidColor.green(bestPx),
                            AndroidColor.blue(bestPx)
                        )
                    }
                }
            }
        }
        return Bitmap.createBitmap(boldPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
}
