package com.docusnap.studio.ui.screens.tools

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.FaceRetouchingNatural
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.docusnap.studio.data.FileRepository
import com.docusnap.studio.utils.FileUtils
import com.docusnap.studio.utils.ProBgEraserEngine
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private enum class EraserMode(val label: String, val icon: ImageVector) {
    AI_AUTO("AI Auto", Icons.Outlined.AutoAwesome),
    AUTO_COLOR("Auto", Icons.Outlined.Colorize),
    MAGIC("Magic", Icons.Outlined.AutoFixHigh),
    MANUAL("Manual", Icons.Outlined.Brush),
    REPAIR("Repair", Icons.Outlined.Healing)
}

private enum class PreviewBackdrop(val label: String, val color: Color?) {
    TRANSPARENT("Grid", null),
    WHITE("White", Color.White),
    BLUE("Blue", Color(0xFF1D4ED8)),
    BLACK("Black", Color(0xFF0A0A0A))
}

@Composable
fun ProBackgroundEraserScreen(
    onBack: () -> Unit,
    onOpenPassportPhoto: () -> Unit = {}
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var workingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var renderVersion by remember { mutableIntStateOf(0) }

    val undoStack = remember { mutableStateListOf<ByteArray>() }
    val redoStack = remember { mutableStateListOf<ByteArray>() }

    var mode by remember { mutableStateOf(EraserMode.AI_AUTO) }
    var backdrop by remember { mutableStateOf(PreviewBackdrop.TRANSPARENT) }
    var isComparing by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var processingLabel by remember { mutableStateOf("") }
    var lastSavedSuccess by remember { mutableStateOf(false) }

    // Dynamic sliders
    var brushSizePx by remember { mutableFloatStateOf(44f) }
    var threshold by remember { mutableFloatStateOf(28f) }
    var softnessPercent by remember { mutableFloatStateOf(20f) }
    var cursorOffsetDp by remember { mutableFloatStateOf(42f) }
    var edgeSensitivity by remember { mutableFloatStateOf(52f) }

    // Viewport transform state
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var touchAnchor by remember { mutableStateOf<Offset?>(null) }
    var targetRingPos by remember { mutableStateOf<Offset?>(null) }

    fun pushUndoSnapshot(bmp: Bitmap) {
        val snap = ProBgEraserEngine.compressSnapshot(bmp)
        undoStack.add(snap)
        if (undoStack.size > 12) undoStack.removeAt(0)
        redoStack.clear()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            isProcessing = true
            processingLabel = "Preparing image..."
            scope.launch(Dispatchers.IO) {
                val decoded = FileUtils.decodeBitmap(context, uri, 1600)
                if (decoded != null) {
                    val orig = ProBgEraserEngine.prepareOriginalBitmap(decoded, 1600)
                    val work = ProBgEraserEngine.createWorkingCopy(orig)
                    withContext(Dispatchers.Main) {
                        originalBitmap = orig
                        workingBitmap = work
                        undoStack.clear()
                        redoStack.clear()
                        scale = 1f
                        panOffset = Offset.Zero
                        lastSavedSuccess = false
                        renderVersion++
                        isProcessing = false
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Could not open image.", Toast.LENGTH_SHORT).show()
                        isProcessing = false
                    }
                }
            }
        }
    }

    fun runAiAutoCutout() {
        val orig = originalBitmap ?: return
        val work = workingBitmap ?: return
        isProcessing = true
        processingLabel = "Running AI Subject Cutout..."
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundConfidenceMask()
            .enableForegroundBitmap()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        val input = InputImage.fromBitmap(orig, 0)
        segmenter.process(input)
            .addOnSuccessListener { result ->
                scope.launch(Dispatchers.IO) {
                    pushUndoSnapshot(work)
                    val mask = result.foregroundConfidenceMask
                    val fg = result.foregroundBitmap
                    if (mask != null) {
                        ProBgEraserEngine.applyConfidenceMask(orig, work, mask)
                    } else if (fg != null) {
                        val pixels = IntArray(work.width * work.height)
                        val scaledFg = if (fg.width != work.width || fg.height != work.height) {
                            Bitmap.createScaledBitmap(fg, work.width, work.height, true)
                        } else fg
                        scaledFg.getPixels(pixels, 0, work.width, 0, 0, work.width, work.height)
                        work.setPixels(pixels, 0, work.width, 0, 0, work.width, work.height)
                        if (scaledFg !== fg) scaledFg.recycle()
                    } else {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "Subject not detected clearly. Try Auto or Magic brush!", Toast.LENGTH_SHORT).show()
                        }
                    }
                    withContext(Dispatchers.Main) {
                        renderVersion++
                        isProcessing = false
                        lastSavedSuccess = false
                        segmenter.close()
                    }
                }
            }
            .addOnFailureListener {
                Toast.makeText(
                    context,
                    "AI cutout engine preparing — keep internet ON briefly once, or use Auto/Magic brush.",
                    Toast.LENGTH_LONG
                ).show()
                isProcessing = false
                segmenter.close()
            }
    }

    fun saveTransparentPng() {
        val work = workingBitmap ?: return
        isProcessing = true
        processingLabel = "Saving lossless PNG..."
        scope.launch(Dispatchers.IO) {
            try {
                val temp = FileUtils.newOutputFile(context, "ProCutout", "png", "Cutouts")
                FileOutputStream(temp).use { fos ->
                    work.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                val res = FileRepository.saveToGalleryOrDownloads(context, temp)
                withContext(Dispatchers.Main) {
                    isProcessing = false
                    res.onSuccess { msg ->
                        lastSavedSuccess = true
                        Toast.makeText(context, "Saved transparent PNG • $msg", Toast.LENGTH_LONG).show()
                    }.onFailure { err ->
                        Toast.makeText(context, "Save failed: ${err.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    isProcessing = false
                    Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val cursorOffsetPx = with(density) { cursorOffsetDp.dp.toPx() }
    val checkerCellPx = with(density) { 16.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B101B))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Pro Background Eraser",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (workingBitmap != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        enabled = undoStack.isNotEmpty() && !isProcessing,
                        onClick = {
                            val cur = workingBitmap ?: return@IconButton
                            if (undoStack.isNotEmpty()) {
                                redoStack.add(ProBgEraserEngine.compressSnapshot(cur))
                                val prev = undoStack.removeAt(undoStack.lastIndex)
                                ProBgEraserEngine.decodeSnapshot(prev)?.let { restored ->
                                    workingBitmap = restored
                                    renderVersion++
                                }
                            }
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Undo,
                            contentDescription = "Undo",
                            tint = if (undoStack.isNotEmpty()) Color.White else Color.Gray
                        )
                    }
                    IconButton(
                        enabled = redoStack.isNotEmpty() && !isProcessing,
                        onClick = {
                            val cur = workingBitmap ?: return@IconButton
                            if (redoStack.isNotEmpty()) {
                                undoStack.add(ProBgEraserEngine.compressSnapshot(cur))
                                val next = redoStack.removeAt(redoStack.lastIndex)
                                ProBgEraserEngine.decodeSnapshot(next)?.let { restored ->
                                    workingBitmap = restored
                                    renderVersion++
                                }
                            }
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Redo,
                            contentDescription = "Redo",
                            tint = if (redoStack.isNotEmpty()) Color.White else Color.Gray
                        )
                    }
                    IconButton(
                        enabled = !isProcessing,
                        onClick = {
                            val orig = originalBitmap ?: return@IconButton
                            val cur = workingBitmap ?: return@IconButton
                            pushUndoSnapshot(cur)
                            workingBitmap = ProBgEraserEngine.createWorkingCopy(orig)
                            scale = 1f
                            panOffset = Offset.Zero
                            lastSavedSuccess = false
                            renderVersion++
                        }
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = "Reset", tint = Color(0xFFFCA5A5))
                    }
                }
            }
        }

        // Secondary toolbar: Backdrop preview toggle + Compare Hold + Zoom Reset
        if (workingBitmap != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Layers, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(15.dp))
                    PreviewBackdrop.entries.forEach { b ->
                        val selected = backdrop == b
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) Color(0xFF3B82F6) else Color(0xFF1E293B),
                            border = BorderStroke(1.dp, if (selected) Color(0xFF93C5FD) else Color(0xFF334155)),
                            modifier = Modifier.clickable { backdrop = b }
                        ) {
                            Text(
                                text = b.label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isComparing) Color(0xFFF59E0B) else Color(0xFF1E293B),
                    border = BorderStroke(1.dp, Color(0xFF475569)),
                    modifier = Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            isComparing = true
                            do {
                                val event = awaitPointerEvent()
                            } while (event.changes.any { it.pressed })
                            isComparing = false
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Compare,
                            contentDescription = "Compare original",
                            tint = if (isComparing) Color.Black else Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            "Compare",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isComparing) Color.Black else Color.White
                        )
                    }
                }
            }
        }

        // Main Studio Canvas Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(8.dp)
                .clip(RoundedCornerShape(16.dp))
                .clipToBounds()
                .background(Color(0xFF111827)),
            contentAlignment = Alignment.Center
        ) {
            val work = workingBitmap
            val orig = originalBitmap

            if (work == null || orig == null) {
                // Clean empty state picker
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(78.dp)
                            .background(
                                Brush.linearGradient(listOf(Color(0xFFFF6B35), Color(0xFFF59E0B))),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
                    }
                    Text(
                        "Pro Background Eraser",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White
                    )
                    Text(
                        "1-tap AI cutout, 8-way Auto color flood-fill, edge-aware Magic brush, Manual feather & Repair tools — 100% offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8)
                    )
                    Button(
                        onClick = { picker.launch("image/*") },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B35), contentColor = Color.White)
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Load Photo", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(work, orig, mode, brushSizePx, threshold, softnessPercent, cursorOffsetPx, edgeSensitivity) {
                            awaitEachGesture {
                                val firstDown = awaitFirstDown(requireUnconsumed = false)
                                val viewW = size.width.toFloat()
                                val viewH = size.height.toFloat()
                                val fitScale = min(viewW / work.width.toFloat(), viewH / work.height.toFloat())

                                fun screenToBitmap(pt: Offset): Offset {
                                    val effScale = fitScale * scale
                                    val drawnW = work.width * effScale
                                    val drawnH = work.height * effScale
                                    val left = (viewW - drawnW) / 2f + panOffset.x
                                    val top = (viewH - drawnH) / 2f + panOffset.y
                                    return Offset((pt.x - left) / effScale, (pt.y - top) / effScale)
                                }

                                fun applyBrushAt(bmpPt: Offset) {
                                    val bx = bmpPt.x
                                    val by = bmpPt.y
                                    if (bx < -brushSizePx || by < -brushSizePx || bx > work.width + brushSizePx || by > work.height + brushSizePx) return
                                    val radius = brushSizePx / (scale.coerceAtLeast(1f) * fitScale).coerceAtLeast(0.25f) * 0.5f
                                    when (mode) {
                                        EraserMode.MANUAL -> ProBgEraserEngine.manualBrushErase(
                                            work, bx, by, radius.coerceIn(4f, 180f), softnessPercent / 100f
                                        )
                                        EraserMode.REPAIR -> ProBgEraserEngine.repairBrushRestore(
                                            orig, work, bx, by, radius.coerceIn(4f, 180f), softnessPercent / 100f
                                        )
                                        EraserMode.MAGIC -> ProBgEraserEngine.magicBrushErase(
                                            work, bx.roundToInt(), by.roundToInt(),
                                            radius.coerceIn(8f, 160f), threshold, edgeSensitivity
                                        )
                                        else -> {}
                                    }
                                    renderVersion++
                                }

                                var didMultiTouch = false
                                var pushedStrokeUndo = false
                                var lastTouch = firstDown.position
                                var lastTarget = Offset(lastTouch.x, lastTouch.y - cursorOffsetPx)
                                var lastBmp = screenToBitmap(lastTarget)

                                touchAnchor = lastTouch
                                targetRingPos = lastTarget

                                do {
                                    val event = awaitPointerEvent()
                                    val pressed: List<PointerInputChange> = event.changes.filter { it.pressed }

                                    if (pressed.size >= 2) {
                                        didMultiTouch = true
                                        touchAnchor = null
                                        targetRingPos = null
                                        val zoomDelta = event.calculateZoom()
                                        val panDelta = event.calculatePan()
                                        val oldScale = scale
                                        val newScale = (scale * zoomDelta).coerceIn(1f, 6f)
                                        val centroid = event.calculateCentroid(useCurrent = true)
                                        val maxPanX = (work.width * fitScale * newScale) * 0.55f
                                        val maxPanY = (work.height * fitScale * newScale) * 0.55f
                                        scale = newScale
                                        panOffset = if (newScale <= 1.01f) {
                                            Offset.Zero
                                        } else {
                                            val zoomAdjust = if (oldScale != newScale) {
                                                (centroid - Offset(viewW / 2f, viewH / 2f) - panOffset) * (1f - newScale / oldScale)
                                            } else Offset.Zero
                                            Offset(
                                                (panOffset.x + panDelta.x + zoomAdjust.x).coerceIn(-maxPanX, maxPanX),
                                                (panOffset.y + panDelta.y + zoomAdjust.y).coerceIn(-maxPanY, maxPanY)
                                            )
                                        }
                                        event.changes.forEach { it.consume() }
                                    } else if (pressed.size == 1 && !didMultiTouch) {
                                        val ch = pressed.first()
                                        val curTouch = ch.position
                                        val curTarget = Offset(curTouch.x, curTouch.y - cursorOffsetPx)
                                        val curBmp = screenToBitmap(curTarget)

                                        touchAnchor = curTouch
                                        targetRingPos = curTarget

                                        if (mode == EraserMode.MANUAL || mode == EraserMode.REPAIR || mode == EraserMode.MAGIC) {
                                            if (!pushedStrokeUndo) {
                                                pushUndoSnapshot(work)
                                                pushedStrokeUndo = true
                                                lastSavedSuccess = false
                                            }
                                            val dist = hypot(curBmp.x - lastBmp.x, curBmp.y - lastBmp.y)
                                            val stepPx = (brushSizePx * 0.25f).coerceAtLeast(4f)
                                            val steps = ceil(dist / stepPx).toInt().coerceIn(1, 20)
                                            for (s in 1..steps) {
                                                val t = s.toFloat() / steps.toFloat()
                                                applyBrushAt(
                                                    Offset(
                                                        lastBmp.x + (curBmp.x - lastBmp.x) * t,
                                                        lastBmp.y + (curBmp.y - lastBmp.y) * t
                                                    )
                                                )
                                            }
                                        }
                                        lastTouch = curTouch
                                        lastTarget = curTarget
                                        lastBmp = curBmp
                                        ch.consume()
                                    }
                                } while (event.changes.any { it.pressed })

                                // On finger lift in Auto/Color mode (single-finger tap/aim), run 8-way BFS flood fill
                                if (!didMultiTouch && mode == EraserMode.AUTO_COLOR) {
                                    val bx = lastBmp.x.roundToInt()
                                    val by = lastBmp.y.roundToInt()
                                    if (bx in 0 until work.width && by in 0 until work.height) {
                                        isProcessing = true
                                        processingLabel = "Flood-filling color..."
                                        val snapThr = threshold
                                        scope.launch(Dispatchers.IO) {
                                            pushUndoSnapshot(work)
                                            val erased = ProBgEraserEngine.autoFloodFillErase(work, bx, by, snapThr)
                                            withContext(Dispatchers.Main) {
                                                if (erased == 0) {
                                                    if (undoStack.isNotEmpty()) undoStack.removeAt(undoStack.lastIndex)
                                                } else {
                                                    lastSavedSuccess = false
                                                }
                                                renderVersion++
                                                isProcessing = false
                                            }
                                        }
                                    }
                                }
                                touchAnchor = null
                                targetRingPos = null
                            }
                        }
                ) {
                    // 1) Draw backdrop (16.dp transparent checkerboard or solid preview color)
                    val bgColor = backdrop.color
                    if (bgColor != null) {
                        drawRect(color = bgColor, size = size)
                    } else {
                        val cols = (size.width / checkerCellPx).toInt() + 1
                        val rows = (size.height / checkerCellPx).toInt() + 1
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                val light = (r + c) % 2 == 0
                                drawRect(
                                    color = if (light) Color(0xFFE5E7EB) else Color(0xFF9CA3AF),
                                    topLeft = Offset(c * checkerCellPx, r * checkerCellPx),
                                    size = Size(checkerCellPx, checkerCellPx)
                                )
                            }
                        }
                    }

                    // 2) Draw transformed image (either Compare Original or live workingBitmap)
                    val fitScale = min(size.width / work.width.toFloat(), size.height / work.height.toFloat())
                    val effScale = fitScale * scale
                    val drawnW = work.width * effScale
                    val drawnH = work.height * effScale
                    val left = (size.width - drawnW) / 2f + panOffset.x
                    val top = (size.height - drawnH) / 2f + panOffset.y

                    if (renderVersion >= 0) {
                        val activeBmp = if (isComparing) orig else work
                        drawImage(
                            image = activeBmp.asImageBitmap(),
                            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                            dstSize = IntSize(drawnW.roundToInt().coerceAtLeast(1), drawnH.roundToInt().coerceAtLeast(1))
                        )
                    }

                    // 3) Draw Dual-Ring Cursor Offset Target Indicator
                    val anchor = touchAnchor
                    val ring = targetRingPos
                    if (anchor != null && ring != null) {
                        if (cursorOffsetPx > 2f) {
                            drawLine(
                                color = Color(0xFFFF3B30).copy(alpha = 0.85f),
                                start = anchor,
                                end = ring,
                                strokeWidth = 2.5f
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 7f,
                                center = anchor
                            )
                            drawCircle(
                                color = Color(0xFF2563EB),
                                radius = 4.5f,
                                center = anchor
                            )
                        }
                        val visualRadius = if (mode == EraserMode.AUTO_COLOR) 18f else (brushSizePx * 0.5f).coerceAtLeast(10f)
                        drawCircle(
                            color = Color.White.copy(alpha = 0.9f),
                            radius = visualRadius + 2f,
                            center = ring,
                            style = Stroke(width = 2.5f)
                        )
                        drawCircle(
                            color = if (mode == EraserMode.REPAIR) Color(0xFF10B981) else Color(0xFFFF3B30),
                            radius = visualRadius,
                            center = ring,
                            style = Stroke(width = 3f)
                        )
                        if (mode == EraserMode.AUTO_COLOR) {
                            drawCircle(color = Color(0xFFFF3B30), radius = 3.5f, center = ring)
                        }
                    }
                }
            }

            if (isProcessing) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xE60F172A),
                    border = BorderStroke(1.dp, Color(0xFF334155))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp, color = Color(0xFFFF6B35))
                        Text(processingLabel, color = Color.White, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Dynamic Sliders + Mode Bar + Save PNG
        if (workingBitmap != null) {
            Surface(
                color = Color(0xFF111827),
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                border = BorderStroke(1.dp, Color(0xFF1F2937))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Contextual sliders based on active tool mode
                    when (mode) {
                        EraserMode.AI_AUTO -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "1-tap AI subject cutout with smooth edges",
                                    color = Color(0xFFCBD5E1),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = { runAiAutoCutout() },
                                    enabled = !isProcessing,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6B35))
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Cutout Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        EraserMode.AUTO_COLOR -> {
                            CompactSlider("Tolerance", threshold, 5f..90f, "${threshold.toInt()}") { threshold = it }
                            CompactSlider("Cursor Offset", cursorOffsetDp, 0f..90f, "${cursorOffsetDp.toInt()}dp") { cursorOffsetDp = it }
                        }
                        EraserMode.MAGIC -> {
                            CompactSlider("Brush Size", brushSizePx, 16f..120f, "${brushSizePx.toInt()}px") { brushSizePx = it }
                            CompactSlider("Tolerance", threshold, 5f..90f, "${threshold.toInt()}") { threshold = it }
                            CompactSlider("Cursor Offset", cursorOffsetDp, 0f..90f, "${cursorOffsetDp.toInt()}dp") { cursorOffsetDp = it }
                        }
                        EraserMode.MANUAL, EraserMode.REPAIR -> {
                            CompactSlider("Brush Size", brushSizePx, 8f..120f, "${brushSizePx.toInt()}px") { brushSizePx = it }
                            CompactSlider("Softness", softnessPercent, 0f..50f, "${softnessPercent.toInt()}%") { softnessPercent = it }
                            CompactSlider("Cursor Offset", cursorOffsetDp, 0f..90f, "${cursorOffsetDp.toInt()}dp") { cursorOffsetDp = it }
                        }
                    }

                    // 5 Studio Mode Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        EraserMode.entries.forEach { m ->
                            val selected = mode == m
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) Color(0xFF1E3A8A) else Color.Transparent)
                                    .clickable { mode = m }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = m.icon,
                                    contentDescription = m.label,
                                    tint = if (selected) Color(0xFFFFCA28) else Color(0xFF94A3B8),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = m.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Color.White else Color(0xFF94A3B8),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Bottom Action Bar: Change Photo / Passport Shortcut / Save PNG
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { picker.launch("image/*") },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFF475569)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Text("Photo", fontSize = 12.sp, maxLines = 1)
                        }
                        if (lastSavedSuccess) {
                            OutlinedButton(
                                onClick = onOpenPassportPhoto,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color(0xFF10B981)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF34D399)),
                                modifier = Modifier.weight(1.25f)
                            ) {
                                Icon(Icons.Outlined.FaceRetouchingNatural, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Passport", fontSize = 12.sp, maxLines = 1)
                            }
                        }
                        Button(
                            onClick = { saveTransparentPng() },
                            enabled = !isProcessing,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = Color.White),
                            modifier = Modifier.weight(1.2f)
                        ) {
                            Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Save PNG", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = Color(0xFFCBD5E1),
            modifier = Modifier.width(78.dp),
            maxLines = 1
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.weight(1f).height(28.dp),
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFFFF6B35),
                activeTrackColor = Color(0xFFFF6B35),
                inactiveTrackColor = Color(0xFF334155)
            )
        )
        Text(
            text = valueLabel,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier.width(42.dp),
            maxLines = 1
        )
    }
}
