package com.docusnap.studio.ui.screens.tools

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.Shield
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
import androidx.compose.ui.graphics.FilterQuality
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
    var subjectMask by remember { mutableStateOf<FloatArray?>(null) }
    var subjectProtectionLayer by remember { mutableStateOf<Bitmap?>(null) }
    var aiMaskLoading by remember { mutableStateOf(false) }
    var renderVersion by remember { mutableIntStateOf(0) }

    val undoStack = remember { mutableStateListOf<ByteArray>() }
    val redoStack = remember { mutableStateListOf<ByteArray>() }

    var mode by remember { mutableStateOf(EraserMode.MAGIC) }
    var backdrop by remember { mutableStateOf(PreviewBackdrop.TRANSPARENT) }
    var isComparing by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var processingLabel by remember { mutableStateOf("") }
    var lastSavedSuccess by remember { mutableStateOf(false) }

    // Dynamic sliders (Brush Size down to 1px!)
    var brushSizePx by remember { mutableFloatStateOf(44f) }
    var threshold by remember { mutableFloatStateOf(28f) }
    var softnessPercent by remember { mutableFloatStateOf(22f) }
    var cursorOffsetDp by remember { mutableFloatStateOf(42f) }

    // Smooth 0.5x – 25.0x Ultra-Zoom viewport
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var touchAnchor by remember { mutableStateOf<Offset?>(null) }
    var targetRingPos by remember { mutableStateOf<Offset?>(null) }

    // Async non-blocking Undo snapshot (NEVER stalls UI thread!)
    fun pushUndoSnapshotAsync(snapshotCopy: Bitmap) {
        scope.launch(Dispatchers.Default) {
            val bytes = ProBgEraserEngine.compressSnapshot(snapshotCopy)
            snapshotCopy.recycle()
            withContext(Dispatchers.Main) {
                undoStack.add(bytes)
                if (undoStack.size > 10) undoStack.removeAt(0)
                redoStack.clear()
            }
        }
    }

    // Pre-compute ML Kit Subject Foreground Mask silently right after image load
    fun precomputeSubjectMask(orig: Bitmap) {
        aiMaskLoading = true
        subjectMask = null
        subjectProtectionLayer?.recycle()
        subjectProtectionLayer = null

        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundConfidenceMask()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        val input = InputImage.fromBitmap(orig, 0)
        segmenter.process(input)
            .addOnSuccessListener { result ->
                scope.launch(Dispatchers.Default) {
                    val buf = result.foregroundConfidenceMask
                    if (buf != null) {
                        val maskArr = ProBgEraserEngine.extractConfidenceArray(buf, orig.width, orig.height)
                        val layer = ProBgEraserEngine.buildSubjectProtectionLayer(orig, maskArr)
                        withContext(Dispatchers.Main) {
                            subjectMask = maskArr
                            subjectProtectionLayer = layer
                            aiMaskLoading = false
                        }
                    } else {
                        withContext(Dispatchers.Main) { aiMaskLoading = false }
                    }
                    segmenter.close()
                }
            }
            .addOnFailureListener {
                aiMaskLoading = false
                segmenter.close()
            }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            isProcessing = true
            processingLabel = "Loading photo..."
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
                        precomputeSubjectMask(orig)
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
        val cachedMask = subjectMask
        if (cachedMask != null) {
            isProcessing = true
            processingLabel = "Applying AI cutout..."
            val snap = work.copy(Bitmap.Config.ARGB_8888, false)
            scope.launch(Dispatchers.Default) {
                pushUndoSnapshotAsync(snap)
                ProBgEraserEngine.applySubjectCutout(orig, work, cachedMask)
                withContext(Dispatchers.Main) {
                    renderVersion++
                    lastSavedSuccess = false
                    isProcessing = false
                }
            }
            return
        }

        // Otherwise compute on demand
        isProcessing = true
        processingLabel = "Running AI Subject Cutout..."
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundConfidenceMask()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        val input = InputImage.fromBitmap(orig, 0)
        segmenter.process(input)
            .addOnSuccessListener { result ->
                scope.launch(Dispatchers.Default) {
                    val buf = result.foregroundConfidenceMask
                    if (buf != null) {
                        val snap = work.copy(Bitmap.Config.ARGB_8888, false)
                        pushUndoSnapshotAsync(snap)
                        val maskArr = ProBgEraserEngine.extractConfidenceArray(buf, orig.width, orig.height)
                        val layer = ProBgEraserEngine.buildSubjectProtectionLayer(orig, maskArr)
                        ProBgEraserEngine.applySubjectCutout(orig, work, maskArr)
                        withContext(Dispatchers.Main) {
                            subjectMask = maskArr
                            subjectProtectionLayer = layer
                            renderVersion++
                            lastSavedSuccess = false
                            isProcessing = false
                        }
                    } else {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "Could not detect subject. Try Auto or Manual brush.", Toast.LENGTH_SHORT).show()
                            isProcessing = false
                        }
                    }
                    segmenter.close()
                }
            }
            .addOnFailureListener {
                Toast.makeText(
                    context,
                    "AI engine preparing — keep internet ON briefly once, or use Manual/Auto brush.",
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
    val checkerCellPx = with(density) { 14.dp.toPx() }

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
                    Text(
                        "Pro Background Eraser",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (workingBitmap != null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(
                                Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = if (subjectProtectionLayer != null) Color(0xFF34D399) else Color(0xFFFBBF24),
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = when {
                                    subjectProtectionLayer != null -> "AI Guard ON • ${String.format("%.1f", scale)}x"
                                    aiMaskLoading -> "Preparing AI Guard..."
                                    else -> "${String.format("%.1f", scale)}x Zoom"
                                },
                                fontSize = 10.sp,
                                color = if (subjectProtectionLayer != null) Color(0xFF34D399) else Color(0xFFCBD5E1)
                            )
                        }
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
                                val prevBytes = undoStack.removeAt(undoStack.lastIndex)
                                val snap = cur.copy(Bitmap.Config.ARGB_8888, false)
                                scope.launch(Dispatchers.Default) {
                                    val redoBytes = ProBgEraserEngine.compressSnapshot(snap)
                                    snap.recycle()
                                    val restored = ProBgEraserEngine.decodeSnapshot(prevBytes)
                                    withContext(Dispatchers.Main) {
                                        redoStack.add(redoBytes)
                                        if (restored != null) {
                                            workingBitmap = restored
                                            renderVersion++
                                        }
                                    }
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
                                val nextBytes = redoStack.removeAt(redoStack.lastIndex)
                                val snap = cur.copy(Bitmap.Config.ARGB_8888, false)
                                scope.launch(Dispatchers.Default) {
                                    val undoBytes = ProBgEraserEngine.compressSnapshot(snap)
                                    snap.recycle()
                                    val restored = ProBgEraserEngine.decodeSnapshot(nextBytes)
                                    withContext(Dispatchers.Main) {
                                        undoStack.add(undoBytes)
                                        if (restored != null) {
                                            workingBitmap = restored
                                            renderVersion++
                                        }
                                    }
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
                            pushUndoSnapshotAsync(cur.copy(Bitmap.Config.ARGB_8888, false))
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

        // Secondary bar: Backdrop toggles + Compare Hold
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

        // Main 60fps Studio Canvas Area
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
                        "60fps smooth hardware brush, AI-protected Magic & Auto flood-fill (never cuts your shirt/face!), and 25x smooth zoom.",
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
                        .pointerInput(work, orig, subjectProtectionLayer, subjectMask, mode, brushSizePx, threshold, softnessPercent, cursorOffsetPx) {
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

                                // Prepare hardware-accelerated Paint ONCE per stroke (zero per-move allocation!)
                                val effScaleNow = (fitScale * scale).coerceAtLeast(0.05f)
                                val bmpDiameter = (brushSizePx / effScaleNow).coerceIn(1f, 320f)
                                val softFrac = softnessPercent / 100f
                                val activePaint = when (mode) {
                                    EraserMode.MANUAL, EraserMode.MAGIC ->
                                        ProBgEraserEngine.buildErasePaint(bmpDiameter, softFrac)
                                    EraserMode.REPAIR ->
                                        ProBgEraserEngine.buildRepairPaint(orig, bmpDiameter, softFrac)
                                    else -> null
                                }

                                val strokePath = AndroidPath()
                                val dirtyBounds = RectF()
                                var pendingUndoSnap: Bitmap? = null
                                var strokeSeedColor: Int? = null
                                var didMultiTouch = false
                                var didPaint = false

                                val startTouch = firstDown.position
                                val startTarget = Offset(startTouch.x, startTouch.y - cursorOffsetPx)
                                var lastBmp = screenToBitmap(startTarget)

                                touchAnchor = startTouch
                                targetRingPos = startTarget

                                if (mode == EraserMode.MANUAL || mode == EraserMode.REPAIR || mode == EraserMode.MAGIC) {
                                    pendingUndoSnap = work.copy(Bitmap.Config.ARGB_8888, false)
                                    strokePath.moveTo(lastBmp.x, lastBmp.y)
                                    if (mode == EraserMode.MAGIC && subjectProtectionLayer == null) {
                                        val sx = lastBmp.x.roundToInt().coerceIn(0, work.width - 1)
                                        val sy = lastBmp.y.roundToInt().coerceIn(0, work.height - 1)
                                        strokeSeedColor = work.getPixel(sx, sy)
                                    }
                                }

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
                                        val newScale = (scale * zoomDelta).coerceIn(0.5f, 25f)
                                        val centroid = event.calculateCentroid(useCurrent = true)
                                        val maxPanX = (work.width * fitScale * newScale) * 0.65f + viewW * 0.25f
                                        val maxPanY = (work.height * fitScale * newScale) * 0.65f + viewH * 0.25f
                                        scale = newScale
                                        val zoomAdjust = if (oldScale != newScale) {
                                            (centroid - Offset(viewW / 2f, viewH / 2f) - panOffset) * (1f - newScale / oldScale)
                                        } else Offset.Zero
                                        panOffset = Offset(
                                            (panOffset.x + panDelta.x + zoomAdjust.x).coerceIn(-maxPanX, maxPanX),
                                            (panOffset.y + panDelta.y + zoomAdjust.y).coerceIn(-maxPanY, maxPanY)
                                        )
                                        event.changes.forEach { it.consume() }
                                    } else if (pressed.size == 1 && !didMultiTouch) {
                                        val ch = pressed.first()
                                        val curTouch = ch.position
                                        val curTarget = Offset(curTouch.x, curTouch.y - cursorOffsetPx)
                                        val curBmp = screenToBitmap(curTarget)

                                        touchAnchor = curTouch
                                        targetRingPos = curTarget

                                        if ((mode == EraserMode.MANUAL || mode == EraserMode.REPAIR || mode == EraserMode.MAGIC) && activePaint != null) {
                                            if (!didPaint) {
                                                pendingUndoSnap?.let { pushUndoSnapshotAsync(it) }
                                                pendingUndoSnap = null
                                                didPaint = true
                                                lastSavedSuccess = false
                                            }
                                            val midX = (lastBmp.x + curBmp.x) * 0.5f
                                            val midY = (lastBmp.y + curBmp.y) * 0.5f
                                            strokePath.quadTo(lastBmp.x, lastBmp.y, midX, midY)
                                            strokePath.computeBounds(dirtyBounds, true)

                                            when {
                                                mode == EraserMode.MAGIC && subjectProtectionLayer != null -> {
                                                    // 60fps AI-Protected Erase: zero lag, zero stripes, NEVER cuts shirt/face!
                                                    ProBgEraserEngine.drawMagicProtectedStroke(
                                                        working = work,
                                                        path = strokePath,
                                                        bounds = dirtyBounds,
                                                        erasePaint = activePaint,
                                                        subjectProtectionLayer = subjectProtectionLayer!!
                                                    )
                                                }
                                                mode == EraserMode.MAGIC && strokeSeedColor != null -> {
                                                    // Smooth color-matched fallback before AI Guard finishes loading
                                                    ProBgEraserEngine.drawColorFallbackErase(
                                                        working = work,
                                                        cx = curBmp.x,
                                                        cy = curBmp.y,
                                                        radiusPx = bmpDiameter * 0.5f,
                                                        targetR = AndroidColor.red(strokeSeedColor),
                                                        targetG = AndroidColor.green(strokeSeedColor),
                                                        targetB = AndroidColor.blue(strokeSeedColor),
                                                        threshold = threshold
                                                    )
                                                }
                                                else -> {
                                                    // 60fps Hardware Manual Erase / Repair Restore
                                                    ProBgEraserEngine.drawSmoothStroke(work, strokePath, activePaint)
                                                }
                                            }
                                            renderVersion++
                                        }
                                        lastBmp = curBmp
                                        ch.consume()
                                    }
                                } while (event.changes.any { it.pressed })

                                // Recycle unused snapshot if user pinched instead of painting
                                pendingUndoSnap?.recycle()

                                // Single-finger release in Auto/Color mode -> AI-guarded BFS flood fill on Dispatchers.Default
                                if (!didMultiTouch && mode == EraserMode.AUTO_COLOR) {
                                    val bx = lastBmp.x.roundToInt()
                                    val by = lastBmp.y.roundToInt()
                                    if (bx in 0 until work.width && by in 0 until work.height) {
                                        isProcessing = true
                                        processingLabel = "Erasing matching color..."
                                        val snapThr = threshold
                                        val maskSnap = subjectMask
                                        val undoSnap = work.copy(Bitmap.Config.ARGB_8888, false)
                                        scope.launch(Dispatchers.Default) {
                                            val erased = ProBgEraserEngine.autoFloodFillErase(work, bx, by, snapThr, maskSnap)
                                            withContext(Dispatchers.Main) {
                                                if (erased > 0) {
                                                    pushUndoSnapshotAsync(undoSnap)
                                                    lastSavedSuccess = false
                                                } else {
                                                    undoSnap.recycle()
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
                    // 1) Draw backdrop (14.dp transparent checkerboard or solid preview color)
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

                    // 2) Draw transformed image with smooth bilinear anti-aliasing (NO jagged square blocks at 25x!)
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
                            dstSize = IntSize(drawnW.roundToInt().coerceAtLeast(1), drawnH.roundToInt().coerceAtLeast(1)),
                            filterQuality = FilterQuality.Low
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
                            drawCircle(color = Color.White, radius = 7f, center = anchor)
                            drawCircle(color = Color(0xFF2563EB), radius = 4.5f, center = anchor)
                        }
                        val visualRadius = if (mode == EraserMode.AUTO_COLOR) 18f else (brushSizePx * 0.5f).coerceAtLeast(4f)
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Trim Edge Halo:",
                                    fontSize = 11.sp,
                                    color = Color(0xFFCBD5E1)
                                )
                                listOf(1, 2, 3).forEach { lvl ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF1E293B),
                                        border = BorderStroke(1.dp, Color(0xFF475569)),
                                        modifier = Modifier.clickable(enabled = !isProcessing) {
                                            val cur = workingBitmap ?: return@clickable
                                            isProcessing = true
                                            processingLabel = "Trimming edge halo (Level $lvl)..."
                                            val snap = cur.copy(Bitmap.Config.ARGB_8888, false)
                                            scope.launch(Dispatchers.Default) {
                                                pushUndoSnapshotAsync(snap)
                                                ProBgEraserEngine.smoothAndTrimEdges(cur, lvl)
                                                withContext(Dispatchers.Main) {
                                                    renderVersion++
                                                    lastSavedSuccess = false
                                                    isProcessing = false
                                                }
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = "Smooth $lvl",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                        EraserMode.AUTO_COLOR -> {
                            CompactSlider("Tolerance", threshold, 5f..90f, "${threshold.toInt()}") { threshold = it }
                            CompactSlider("Cursor Offset", cursorOffsetDp, 0f..90f, "${cursorOffsetDp.toInt()}dp") { cursorOffsetDp = it }
                        }
                        EraserMode.MAGIC -> {
                            CompactSlider("Brush Size", brushSizePx, 1f..120f, "${brushSizePx.toInt()}px") { brushSizePx = it }
                            CompactSlider("Softness", softnessPercent, 0f..50f, "${softnessPercent.toInt()}%") { softnessPercent = it }
                            CompactSlider("Cursor Offset", cursorOffsetDp, 0f..90f, "${cursorOffsetDp.toInt()}dp") { cursorOffsetDp = it }
                        }
                        EraserMode.MANUAL, EraserMode.REPAIR -> {
                            CompactSlider("Brush Size", brushSizePx, 1f..120f, "${brushSizePx.toInt()}px") { brushSizePx = it }
                            CompactSlider("Softness", softnessPercent, 0f..50f, "${softnessPercent.toInt()}%") { softnessPercent = it }
                            CompactSlider("Cursor Offset", cursorOffsetDp, 0f..90f, "${cursorOffsetDp.toInt()}dp") { cursorOffsetDp = it }
                        }
                    }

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
