package com.docusnap.studio.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Exposure
import androidx.compose.material.icons.outlined.Filter
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Gradient
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.docusnap.studio.utils.ImageProcessor
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class EditorTab(val label: String, val icon: ImageVector) {
    CROP("Crop", Icons.Outlined.Crop),
    ADJUST("Adjust", Icons.Outlined.Tune),
    FILTER("Filter", Icons.Outlined.Filter)
}

private enum class CropTool(val label: String, val icon: ImageVector) {
    RATIO("Ratio", Icons.Outlined.Crop),
    STRAIGHTEN("Straighten", Icons.Outlined.Straighten),
    ZOOM("Zoom", Icons.Outlined.ZoomIn)
}

private enum class AdjustTool(val label: String, val icon: ImageVector) {
    AUTO("Auto", Icons.Outlined.AutoAwesome),
    EXPOSURE("Exposure", Icons.Outlined.Exposure),
    BRIGHTNESS("Brightness", Icons.Outlined.Brightness6),
    CONTRAST("Contrast", Icons.Outlined.Contrast),
    SATURATION("Saturation", Icons.Outlined.Palette),
    WARMTH("Warmth", Icons.Outlined.Thermostat),
    HIGHLIGHTS("Highlights", Icons.Outlined.WbSunny),
    SHADOWS("Shadows", Icons.Outlined.Gradient)
}

/**
 * Universal Minimal Gallery-Style Studio Editor.
 * - Thicker white L-corner & mid-edge bars with large touch hitboxes (easy first-touch grab)
 * - Two-finger Pinch-to-Zoom (0.5x to 4.0x) and Pan on underlying image inside the crop frame
 * - Ratio lock (Passport 1.3x1.5, ID Card 85.6:54, etc.) while still allowing corner resize
 * - Adjust (with live Compare button) & Filter tabs
 */
@Composable
fun InteractiveCropDialog(
    source: Bitmap,
    initialRatioLabel: String = "Free",
    onDismiss: () -> Unit,
    onApply: (Bitmap) -> Unit
) {
    var activeTab by remember { mutableStateOf(EditorTab.CROP) }
    var activeCropTool by remember { mutableStateOf(CropTool.RATIO) }
    var activeAdjustTool by remember { mutableStateOf(AdjustTool.BRIGHTNESS) }

    var baseRotation by remember { mutableIntStateOf(0) }
    var mirrored by remember { mutableStateOf(false) }
    var fineAngle by remember { mutableFloatStateOf(0f) }

    // Underlying image zoom (0.5x to 4.0x) and pan offset (normalized fraction)
    var imgZoom by remember { mutableFloatStateOf(1f) }
    var imgPanX by remember { mutableFloatStateOf(0f) }
    var imgPanY by remember { mutableFloatStateOf(0f) }

    var selectedPreset by remember { mutableStateOf(initialRatioLabel) }
    var lockedRatio by remember { mutableFloatStateOf(0f) }
    var customW by remember { mutableStateOf("1.3") }
    var customH by remember { mutableStateOf("1.5") }
    var showCustomRatioRow by remember { mutableStateOf(false) }

    var left by remember { mutableFloatStateOf(0f) }
    var top by remember { mutableFloatStateOf(0f) }
    var right by remember { mutableFloatStateOf(1f) }
    var bottom by remember { mutableFloatStateOf(1f) }

    // Tone & Filter state
    var exposure by remember { mutableFloatStateOf(0f) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(0f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var warmth by remember { mutableFloatStateOf(0f) }
    var highlights by remember { mutableFloatStateOf(0f) }
    var shadows by remember { mutableFloatStateOf(0f) }
    var selectedFilter by remember { mutableStateOf("Original") }

    val compareInteraction = remember { MutableInteractionSource() }
    val isComparing by compareInteraction.collectIsPressedAsState()

    val presets = listOf(
        "Free" to 0f,
        "1:1" to 1f,
        "4:3" to 4f / 3f,
        "3:4" to 3f / 4f,
        "16:9" to 16f / 9f,
        "9:16" to 9f / 16f,
        "ID Card" to ImageProcessor.ID_CARD_RATIO,
        "Passport" to 1.3f / 1.5f
    )
    val filterNames = listOf("Original", "Vivid", "Warm", "Cool", "Clear Doc", "B&W")

    // Compose base rotation, mirror, and fine angle
    val oriented = remember(source, baseRotation, mirrored, fineAngle) {
        var bmp = source
        val totalRot = baseRotation.toFloat() + fineAngle
        if (totalRot != 0f) bmp = ImageProcessor.rotateBitmap(bmp, totalRot)
        if (mirrored) bmp = ImageProcessor.flipHorizontal(bmp)
        bmp
    }

    val previewBitmap = remember(
        oriented, exposure, brightness, contrast, saturation, warmth, highlights, shadows, selectedFilter
    ) {
        val untouched = exposure == 0f && brightness == 0f && contrast == 0f &&
            saturation == 1f && warmth == 0f && highlights == 0f && shadows == 0f &&
            selectedFilter == "Original"
        if (untouched) oriented
        else ImageProcessor.applyToneAndFilter(
            oriented, exposure, brightness, contrast, saturation, warmth, highlights, shadows, selectedFilter
        )
    }

    fun applyAspectRatio(ratio: Float) {
        lockedRatio = ratio
        if (ratio <= 0f) return
        val imgRatio = oriented.width.toFloat() / oriented.height.toFloat()
        if (imgRatio > ratio) {
            val normW = (ratio / imgRatio).coerceIn(0.15f, 1f)
            left = (1f - normW) / 2f
            right = left + normW
            top = 0f
            bottom = 1f
        } else {
            val normH = (imgRatio / ratio).coerceIn(0.15f, 1f)
            top = (1f - normH) / 2f
            bottom = top + normH
            left = 0f
            right = 1f
        }
    }

    // Apply initial preset on first launch
    remember(initialRatioLabel) {
        presets.find { it.first == initialRatioLabel }?.second?.let { r ->
            if (r > 0f) applyAspectRatio(r)
        }
        true
    }

    fun resetAll() {
        baseRotation = 0; mirrored = false; fineAngle = 0f
        imgZoom = 1f; imgPanX = 0f; imgPanY = 0f
        left = 0f; top = 0f; right = 1f; bottom = 1f
        selectedPreset = "Free"; lockedRatio = 0f
        exposure = 0f; brightness = 0f; contrast = 0f; saturation = 1f
        warmth = 0f; highlights = 0f; shadows = 0f; selectedFilter = "Original"
    }

    fun exportCroppedBitmap(): Bitmap {
        // Bake zoom + pan onto a canvas matching oriented dimensions, then crop [left..right, top..bottom]
        val w = oriented.width
        val h = oriented.height
        val staged = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(staged)
        c.drawColor(AndroidColor.WHITE)
        c.save()
        c.translate(w / 2f + imgPanX * w, h / 2f + imgPanY * h)
        c.scale(imgZoom, imgZoom)
        c.drawBitmap(previewBitmap, -w / 2f, -h / 2f, AndroidPaint(AndroidPaint.FILTER_BITMAP_FLAG))
        c.restore()

        val x = (w * left).toInt().coerceIn(0, w - 10)
        val y = (h * top).toInt().coerceIn(0, h - 10)
        val cw = (w * (right - left)).toInt().coerceIn(10, w - x)
        val ch = (h * (bottom - top)).toInt().coerceIn(10, h - y)
        return Bitmap.createBitmap(staged, x, y, cw, ch)
    }

    var activeHandle by remember { mutableStateOf("NONE") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0B0D12)) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Minimal top status strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${((right - left) * oriented.width).roundToInt()} × ${((bottom - top) * oriented.height).roundToInt()} px  •  ${String.format("%.1f", imgZoom)}×",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFB8C0D9)
                    )
                    if (activeTab == EditorTab.ADJUST) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF222838),
                            modifier = Modifier.clickable(interactionSource = compareInteraction, indication = null) {}
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Compare, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Compare", color = Color.White, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // Preview Canvas with Pinch-to-Zoom/Pan + Thick High-Sensitivity Crop Handles
                val imgAspect = (oriented.width.toFloat() / oriented.height.toFloat()).coerceIn(0.45f, 2.2f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                if (gestureZoom != 1f) {
                                    imgZoom = (imgZoom * gestureZoom).coerceIn(0.5f, 4.0f)
                                    imgPanX = (imgPanX + pan.x / size.width).coerceIn(-0.8f, 0.8f)
                                    imgPanY = (imgPanY + pan.y / size.height).coerceIn(-0.8f, 0.8f)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(imgAspect)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(4.dp))
                    ) {
                        Image(
                            bitmap = (if (isComparing) oriented else previewBitmap).asImageBitmap(),
                            contentDescription = "Studio preview",
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = imgZoom
                                    scaleY = imgZoom
                                    translationX = imgPanX * size.width
                                    translationY = imgPanY * size.height
                                },
                            contentScale = ContentScale.FillBounds
                        )

                        if (activeTab == EditorTab.CROP) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(lockedRatio, oriented.width, oriented.height) {
                                        val touchTol = 0.14f // Large forgiving hitbox for effortless first-touch grab!
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                val nx = (start.x / size.width).coerceIn(0f, 1f)
                                                val ny = (start.y / size.height).coerceIn(0f, 1f)
                                                activeHandle = when {
                                                    abs(nx - left) < touchTol && abs(ny - top) < touchTol -> "TL"
                                                    abs(nx - right) < touchTol && abs(ny - top) < touchTol -> "TR"
                                                    abs(nx - left) < touchTol && abs(ny - bottom) < touchTol -> "BL"
                                                    abs(nx - right) < touchTol && abs(ny - bottom) < touchTol -> "BR"
                                                    abs(nx - left) < touchTol && ny in top..bottom -> "L"
                                                    abs(nx - right) < touchTol && ny in top..bottom -> "R"
                                                    abs(ny - top) < touchTol && nx in left..right -> "T"
                                                    abs(ny - bottom) < touchTol && nx in left..right -> "B"
                                                    nx in left..right && ny in top..bottom -> "MOVE"
                                                    else -> "PAN_IMG"
                                                }
                                            },
                                            onDragEnd = { activeHandle = "NONE" },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                val dx = dragAmount.x / size.width
                                                val dy = dragAmount.y / size.height
                                                val minSize = 0.14f
                                                val imgR = oriented.width.toFloat() / oriented.height.toFloat()
                                                val normAspect = if (lockedRatio > 0f) lockedRatio / imgR else 0f

                                                when (activeHandle) {
                                                    "PAN_IMG" -> {
                                                        imgPanX = (imgPanX + dx).coerceIn(-0.8f, 0.8f)
                                                        imgPanY = (imgPanY + dy).coerceIn(-0.8f, 0.8f)
                                                    }
                                                    "MOVE" -> {
                                                        val w = right - left
                                                        val h = bottom - top
                                                        left = (left + dx).coerceIn(0f, 1f - w)
                                                        right = left + w
                                                        top = (top + dy).coerceIn(0f, 1f - h)
                                                        bottom = top + h
                                                    }
                                                    "L" -> if (normAspect == 0f) left = (left + dx).coerceIn(0f, right - minSize) else {
                                                        val nl = (left + dx).coerceIn(0f, right - minSize)
                                                        val nh = (right - nl) / normAspect
                                                        if (top + nh <= 1f && nh >= minSize) { left = nl; bottom = top + nh }
                                                    }
                                                    "R" -> if (normAspect == 0f) right = (right + dx).coerceIn(left + minSize, 1f) else {
                                                        val nr = (right + dx).coerceIn(left + minSize, 1f)
                                                        val nh = (nr - left) / normAspect
                                                        if (top + nh <= 1f && nh >= minSize) { right = nr; bottom = top + nh }
                                                    }
                                                    "T" -> if (normAspect == 0f) top = (top + dy).coerceIn(0f, bottom - minSize) else {
                                                        val nt = (top + dy).coerceIn(0f, bottom - minSize)
                                                        val nw = (bottom - nt) * normAspect
                                                        if (left + nw <= 1f && nw >= minSize) { top = nt; right = left + nw }
                                                    }
                                                    "B" -> if (normAspect == 0f) bottom = (bottom + dy).coerceIn(top + minSize, 1f) else {
                                                        val nb = (bottom + dy).coerceIn(top + minSize, 1f)
                                                        val nw = (nb - top) * normAspect
                                                        if (left + nw <= 1f && nw >= minSize) { bottom = nb; right = left + nw }
                                                    }
                                                    "TL" -> {
                                                        val nl = (left + dx).coerceIn(0f, right - minSize)
                                                        if (normAspect > 0f) {
                                                            val nh = (right - nl) / normAspect
                                                            val nt = bottom - nh
                                                            if (nt >= 0f && nh >= minSize) { left = nl; top = nt }
                                                        } else { left = nl; top = (top + dy).coerceIn(0f, bottom - minSize) }
                                                    }
                                                    "TR" -> {
                                                        val nr = (right + dx).coerceIn(left + minSize, 1f)
                                                        if (normAspect > 0f) {
                                                            val nh = (nr - left) / normAspect
                                                            val nt = bottom - nh
                                                            if (nt >= 0f && nh >= minSize) { right = nr; top = nt }
                                                        } else { right = nr; top = (top + dy).coerceIn(0f, bottom - minSize) }
                                                    }
                                                    "BL" -> {
                                                        val nl = (left + dx).coerceIn(0f, right - minSize)
                                                        if (normAspect > 0f) {
                                                            val nh = (right - nl) / normAspect
                                                            val nb = top + nh
                                                            if (nb <= 1f && nh >= minSize) { left = nl; bottom = nb }
                                                        } else { left = nl; bottom = (bottom + dy).coerceIn(top + minSize, 1f) }
                                                    }
                                                    "BR" -> {
                                                        val nr = (right + dx).coerceIn(left + minSize, 1f)
                                                        if (normAspect > 0f) {
                                                            val nh = (nr - left) / normAspect
                                                            val nb = top + nh
                                                            if (nb <= 1f && nh >= minSize) { right = nr; bottom = nb }
                                                        } else { right = nr; bottom = (bottom + dy).coerceIn(top + minSize, 1f) }
                                                    }
                                                }
                                            }
                                        )
                                    }
                            ) {
                                val l = size.width * left
                                val t = size.height * top
                                val r = size.width * right
                                val b = size.height * bottom
                                val shade = Color.Black.copy(alpha = 0.56f)

                                drawRect(shade, Offset(0f, 0f), Size(size.width, t))
                                drawRect(shade, Offset(0f, b), Size(size.width, size.height - b))
                                drawRect(shade, Offset(0f, t), Size(l, b - t))
                                drawRect(shade, Offset(r, t), Size(size.width - r, b - t))

                                drawRect(Color.White.copy(alpha = 0.90f), Offset(l, t), Size(r - l, b - t), style = Stroke(2.5f))
                                val gw = (r - l) / 3f
                                val gh = (b - t) / 3f
                                for (i in 1..2) {
                                    drawLine(Color.White.copy(alpha = 0.30f), Offset(l + gw * i, t), Offset(l + gw * i, b), 1.3f)
                                    drawLine(Color.White.copy(alpha = 0.30f), Offset(l, t + gh * i), Offset(r, t + gh * i), 1.3f)
                                }

                                // Extra-thick white L-shaped corner handles & mid-edge bars
                                val cornerLen = 40f
                                val strokeW = 10f
                                val cColor = Color.White
                                drawLine(cColor, Offset(l, t), Offset(l + cornerLen, t), strokeW)
                                drawLine(cColor, Offset(l, t), Offset(l, t + cornerLen), strokeW)
                                drawLine(cColor, Offset(r - cornerLen, t), Offset(r, t), strokeW)
                                drawLine(cColor, Offset(r, t), Offset(r, t + cornerLen), strokeW)
                                drawLine(cColor, Offset(l, b), Offset(l + cornerLen, b), strokeW)
                                drawLine(cColor, Offset(l, b - cornerLen), Offset(l, b), strokeW)
                                drawLine(cColor, Offset(r - cornerLen, b), Offset(r, b), strokeW)
                                drawLine(cColor, Offset(r, b - cornerLen), Offset(r, b), strokeW)

                                val barLen = 46f
                                val mx = (l + r) / 2f
                                val my = (t + b) / 2f
                                drawLine(cColor, Offset(mx - barLen / 2, t), Offset(mx + barLen / 2, t), strokeW)
                                drawLine(cColor, Offset(mx - barLen / 2, b), Offset(mx + barLen / 2, b), strokeW)
                                drawLine(cColor, Offset(l, my - barLen / 2), Offset(l, my + barLen / 2), strokeW)
                                drawLine(cColor, Offset(r, my - barLen / 2), Offset(r, my + barLen / 2), strokeW)
                            }
                        }
                    }
                }

                // Minimal Context-Sensitive Control Area
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF11141C))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (activeTab) {
                        EditorTab.CROP -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                StudioMiniIconBtn("Rotate", Icons.Outlined.RotateRight, false) { baseRotation = (baseRotation + 90) % 360 }
                                StudioMiniIconBtn("Mirror", Icons.Outlined.Flip, mirrored) { mirrored = !mirrored }
                                StudioMiniIconBtn("Ratio", Icons.Outlined.Crop, activeCropTool == CropTool.RATIO) { activeCropTool = CropTool.RATIO }
                                StudioMiniIconBtn("Angle", Icons.Outlined.Straighten, activeCropTool == CropTool.STRAIGHTEN) { activeCropTool = CropTool.STRAIGHTEN }
                                StudioMiniIconBtn("Zoom", Icons.Outlined.ZoomIn, activeCropTool == CropTool.ZOOM) { activeCropTool = CropTool.ZOOM }
                            }

                            when (activeCropTool) {
                                CropTool.RATIO -> {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(presets) { (label, ratio) ->
                                            val sel = selectedPreset == label
                                            FilterChip(
                                                selected = sel,
                                                onClick = {
                                                    selectedPreset = label
                                                    showCustomRatioRow = false
                                                    applyAspectRatio(ratio)
                                                },
                                                label = { Text(label, color = if (sel) Color.Black else Color.White) }
                                            )
                                        }
                                        item {
                                            val sel = selectedPreset == "Custom"
                                            FilterChip(
                                                selected = sel,
                                                onClick = { showCustomRatioRow = !showCustomRatioRow },
                                                label = { Text("W×H", color = if (sel) Color.Black else Color.White) }
                                            )
                                        }
                                    }
                                    if (showCustomRatioRow) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            OutlinedTextField(
                                                value = customW,
                                                onValueChange = { customW = it.filter { c -> c.isDigit() || c == '.' } },
                                                placeholder = { Text("Width") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = customH,
                                                onValueChange = { customH = it.filter { c -> c.isDigit() || c == '.' } },
                                                placeholder = { Text("Height") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.weight(1f)
                                            )
                                            Button(
                                                onClick = {
                                                    val w = customW.toFloatOrNull()
                                                    val h = customH.toFloatOrNull()
                                                    if (w != null && h != null && w > 0f && h > 0f) {
                                                        selectedPreset = "Custom"
                                                        applyAspectRatio(w / h)
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp)
                                            ) { Text("Set") }
                                        }
                                    }
                                }
                                CropTool.STRAIGHTEN -> {
                                    Text("Straighten: ${fineAngle.roundToInt()}°", color = Color(0xFFFFCA28), style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.CenterHorizontally))
                                    Slider(
                                        value = fineAngle,
                                        onValueChange = { fineAngle = it },
                                        valueRange = -45f..45f,
                                        colors = SliderDefaults.colors(thumbColor = Color(0xFFFFCA28), activeTrackColor = Color(0xFFFFCA28))
                                    )
                                }
                                CropTool.ZOOM -> {
                                    Text("Image Zoom: ${String.format("%.2f", imgZoom)}×  (or pinch with 2 fingers)", color = Color(0xFFFFCA28), style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.CenterHorizontally))
                                    Slider(
                                        value = imgZoom,
                                        onValueChange = { imgZoom = it },
                                        valueRange = 0.5f..4.0f,
                                        colors = SliderDefaults.colors(thumbColor = Color(0xFFFFCA28), activeTrackColor = Color(0xFFFFCA28))
                                    )
                                }
                            }
                        }

                        EditorTab.ADJUST -> {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(AdjustTool.entries) { tool ->
                                    StudioMiniIconBtn(tool.label, tool.icon, activeAdjustTool == tool) {
                                        if (tool == AdjustTool.AUTO) {
                                            exposure = 0.12f; brightness = 0.08f; contrast = 0.16f; saturation = 1.12f
                                        } else activeAdjustTool = tool
                                    }
                                }
                            }
                            if (activeAdjustTool != AdjustTool.AUTO) {
                                val (valNow, range, setter) = when (activeAdjustTool) {
                                    AdjustTool.EXPOSURE -> Triple(exposure, -1f..1f) { v: Float -> exposure = v }
                                    AdjustTool.BRIGHTNESS -> Triple(brightness, -1f..1f) { v: Float -> brightness = v }
                                    AdjustTool.CONTRAST -> Triple(contrast, -1f..1f) { v: Float -> contrast = v }
                                    AdjustTool.SATURATION -> Triple(saturation, 0f..2f) { v: Float -> saturation = v }
                                    AdjustTool.WARMTH -> Triple(warmth, -1f..1f) { v: Float -> warmth = v }
                                    AdjustTool.HIGHLIGHTS -> Triple(highlights, -1f..1f) { v: Float -> highlights = v }
                                    AdjustTool.SHADOWS -> Triple(shadows, -1f..1f) { v: Float -> shadows = v }
                                    AdjustTool.AUTO -> Triple(0f, -1f..1f) { _: Float -> }
                                }
                                Slider(
                                    value = valNow,
                                    onValueChange = setter,
                                    valueRange = range,
                                    colors = SliderDefaults.colors(thumbColor = Color(0xFFFFCA28), activeTrackColor = Color(0xFFFFCA28))
                                )
                            }
                        }

                        EditorTab.FILTER -> {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(filterNames) { name ->
                                    val sel = selectedFilter == name
                                    FilterChip(
                                        selected = sel,
                                        onClick = { selectedFilter = name },
                                        label = { Text(name, color = if (sel) Color.Black else Color.White) }
                                    )
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        EditorTab.entries.forEach { tab ->
                            val sel = activeTab == tab
                            Column(
                                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { activeTab = tab }.padding(horizontal = 18.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(tab.icon, contentDescription = tab.label, tint = if (sel) Color(0xFFFFCA28) else Color(0xFF9AA4BF), modifier = Modifier.size(22.dp))
                                Text(tab.label, style = MaterialTheme.typography.bodySmall, color = if (sel) Color(0xFFFFCA28) else Color(0xFF9AA4BF))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) { Text("Cancel", color = Color(0xFFFFCA28), fontWeight = FontWeight.SemiBold) }
                        IconButton(onClick = { resetAll() }) { Icon(Icons.Outlined.Refresh, contentDescription = "Reset", tint = Color.White) }
                        Button(
                            onClick = { onApply(exportCroppedBitmap()) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFCA28), contentColor = Color.Black),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("Done", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioMiniIconBtn(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(40.dp).background(if (selected) Color(0xFFFFCA28) else Color(0xFF1F2533), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = if (selected) Color.Black else Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = if (selected) Color(0xFFFFCA28) else Color(0xFFB5BDD2), maxLines = 1)
    }
}

/**
 * Full HSV Color Picker Dialog:
 * - Rainbow Hue bar IS directly draggable/tappable with a crisp white thumb (no redundant second slider!)
 * - Collapsible Hex color code input box (closed by default, opens when tapped)
 */
@Composable
fun FullColorPickerDialog(
    initialColor: Int,
    onDismiss: () -> Unit,
    onColorSelected: (Int) -> Unit
) {
    val initHsv = remember { FloatArray(3).also { AndroidColor.colorToHSV(initialColor, it) } }
    var hue by remember { mutableFloatStateOf(initHsv[0]) }
    var sat by remember { mutableFloatStateOf(initHsv[1]) }
    var value by remember { mutableFloatStateOf(initHsv[2]) }
    var showHexInput by remember { mutableStateOf(false) }

    val selectedColorInt = remember(hue, sat, value) {
        AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
    }
    var hexText by remember(selectedColorInt) {
        mutableStateOf(String.format("#%06X", 0xFFFFFF and selectedColorInt))
    }

    val quickSwatches = listOf(
        AndroidColor.WHITE,
        AndroidColor.rgb(227, 242, 253),
        AndroidColor.rgb(187, 222, 251),
        AndroidColor.rgb(33, 150, 243),
        AndroidColor.rgb(229, 57, 53),
        AndroidColor.rgb(67, 160, 71)
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pick Background Color", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = showHexInput,
                            onClick = { showHexInput = !showHexInput },
                            label = { Text(hexText, style = MaterialTheme.typography.labelSmall) }
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(selectedColorInt))
                                .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                    }
                }

                if (showHexInput) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = hexText,
                            onValueChange = { hexText = it.take(7) },
                            label = { Text("Hex Code (#RRGGBB)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                runCatching {
                                    val c = AndroidColor.parseColor(if (hexText.startsWith("#")) hexText else "#$hexText")
                                    val arr = FloatArray(3)
                                    AndroidColor.colorToHSV(c, arr)
                                    hue = arr[0]; sat = arr[1]; value = arr[2]
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Apply") }
                    }
                }

                // Saturation / Value Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.horizontalGradient(listOf(Color.White, Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f))))))
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        .pointerInput(hue) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                sat = (change.position.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                            }
                        }
                        .pointerInput(hue) {
                            detectTapGestures { offset ->
                                sat = (offset.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (offset.y / size.height).coerceIn(0f, 1f)
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(Color.White, radius = 13f, center = Offset(size.width * sat, size.height * (1f - value)), style = Stroke(4f))
                    }
                }

                // Working Draggable Rainbow Hue Bar (with crisp thumb directly on gradient!)
                Text("Hue: ${hue.toInt()}°", style = MaterialTheme.typography.bodySmall)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                            )
                        )
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                hue = (offset.x / size.width * 360f).coerceIn(0f, 360f)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                hue = (change.position.x / size.width * 360f).coerceIn(0f, 360f)
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val thumbX = (hue / 360f) * size.width
                        drawCircle(Color.White, radius = 14f, center = Offset(thumbX, size.height / 2f))
                        drawCircle(Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f))), radius = 9f, center = Offset(thumbX, size.height / 2f))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickSwatches.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(1.dp, Color.Gray, CircleShape)
                                .clickable {
                                    val arr = FloatArray(3)
                                    AndroidColor.colorToHSV(c, arr)
                                    hue = arr[0]; sat = arr[1]; value = arr[2]
                                }
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text("Cancel") }
                    Button(onClick = { onColorSelected(selectedColorInt) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text("Use Color") }
                }
            }
        }
    }
}

private enum class TouchUpMode(val label: String, val icon: ImageVector) {
    ERASER("Brush", Icons.Outlined.Brush),
    RESTORE("Restore", Icons.Outlined.AutoFixHigh),
    MAGIC("Magic Erase", Icons.Outlined.Colorize)
}

/**
 * Connected BFS Magic-Wand flood-fill eraser starting at (startX, startY).
 * Only erases pixels CONNECTED to the tapped spot within color tolerance — protects face & clothes!
 */
private fun floodFillErase(src: Bitmap, startX: Int, startY: Int, tolerance: Int): Bitmap {
    val w = src.width
    val h = src.height
    if (startX !in 0 until w || startY !in 0 until h) return src
    val out = src.copy(Bitmap.Config.ARGB_8888, true)
    val pixels = IntArray(w * h)
    out.getPixels(pixels, 0, w, 0, 0, w, h)

    val seed = pixels[startY * w + startX]
    if (AndroidColor.alpha(seed) < 10) return out
    val sr = AndroidColor.red(seed)
    val sg = AndroidColor.green(seed)
    val sb = AndroidColor.blue(seed)
    val maxDistSq = tolerance * tolerance * 3

    val visited = BooleanArray(w * h)
    val queue = IntArray(w * h)
    var head = 0
    var tail = 0
    val startIdx = startY * w + startX
    visited[startIdx] = true
    queue[tail++] = startIdx

    while (head < tail) {
        val idx = queue[head++]
        val c = pixels[idx]
        if (AndroidColor.alpha(c) < 10) continue
        val dr = AndroidColor.red(c) - sr
        val dg = AndroidColor.green(c) - sg
        val db = AndroidColor.blue(c) - sb
        if (dr * dr + dg * dg + db * db <= maxDistSq) {
            pixels[idx] = AndroidColor.TRANSPARENT
            val x = idx % w
            val y = idx / w
            if (x > 0 && !visited[idx - 1]) { visited[idx - 1] = true; queue[tail++] = idx - 1 }
            if (x + 1 < w && !visited[idx + 1]) { visited[idx + 1] = true; queue[tail++] = idx + 1 }
            if (y > 0 && !visited[idx - w]) { visited[idx - w] = true; queue[tail++] = idx - w }
            if (y + 1 < h && !visited[idx + w]) { visited[idx + w] = true; queue[tail++] = idx + w }
        }
    }
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    return out
}

/**
 * Pinch-Zoomable Manual Background Touch-Up Dialog for Passport Photos.
 * - True 2-finger pinch-to-zoom & pan
 * - Smooth continuous Brush Erase (no dotted gaps!)
 * - Restore Brush (paint original photo back!)
 * - Connected Magic-Wand Flood-Fill Erase (protects face & shirt!)
 * - Crisp checkerboard transparency backdrop & high-contrast buttons
 */
@Composable
fun ManualTouchUpDialog(
    source: Bitmap,
    onDismiss: () -> Unit,
    onApply: (Bitmap) -> Unit
) {
    val originalCopy = remember(source) { source.copy(Bitmap.Config.ARGB_8888, false) }
    val restorePaint = remember(originalCopy) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.BitmapShader(
                originalCopy,
                android.graphics.Shader.TileMode.CLAMP,
                android.graphics.Shader.TileMode.CLAMP
            )
            style = AndroidPaint.Style.STROKE
            strokeCap = AndroidPaint.Cap.ROUND
            strokeJoin = AndroidPaint.Join.ROUND
        }
    }

    var working by remember { mutableStateOf(source.copy(Bitmap.Config.ARGB_8888, true)) }
    var drawVersion by remember { mutableIntStateOf(0) }
    val undoStack = remember { mutableStateListOf<Bitmap>() }
    var mode by remember { mutableStateOf(TouchUpMode.MAGIC) }
    var brushRadius by remember { mutableFloatStateOf(28f) }
    var colorTolerance by remember { mutableFloatStateOf(28f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var lastPt by remember { mutableStateOf<Offset?>(null) }

    fun pushUndo() {
        undoStack.add(working.copy(Bitmap.Config.ARGB_8888, true))
        if (undoStack.size > 6) undoStack.removeAt(0)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0E121A)) {
            Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Manual BG Touch-Up", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Row {
                        TextButton(onClick = { zoom = 1f; panX = 0f; panY = 0f }) {
                            Text("Reset Zoom", color = Color(0xFFFFCA28))
                        }
                        IconButton(
                            onClick = {
                                if (undoStack.isNotEmpty()) {
                                    working = undoStack.removeAt(undoStack.lastIndex)
                                    drawVersion++
                                }
                            },
                            enabled = undoStack.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo", tint = if (undoStack.isNotEmpty()) Color.White else Color.Gray)
                        }
                    }
                }

                val aspect = (working.width.toFloat() / working.height.toFloat()).coerceIn(0.55f, 1.8f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF1F2430)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(aspect)
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = panX
                                translationY = panY
                            }
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, gestureZoom, _ ->
                                    if (gestureZoom != 1f || pan != Offset.Zero) {
                                        val nextZoom = (zoom * gestureZoom).coerceIn(1f, 4.5f)
                                        if (gestureZoom != 1f || nextZoom > 1.05f) {
                                            zoom = nextZoom
                                            if (nextZoom > 1.05f) {
                                                panX = (panX + pan.x).coerceIn(-size.width * nextZoom, size.width * nextZoom)
                                                panY = (panY + pan.y).coerceIn(-size.height * nextZoom, size.height * nextZoom)
                                            } else {
                                                panX = 0f; panY = 0f
                                            }
                                        }
                                    }
                                }
                            }
                            .pointerInput(mode, brushRadius, colorTolerance, working) {
                                when (mode) {
                                    TouchUpMode.ERASER, TouchUpMode.RESTORE -> {
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                pushUndo()
                                                lastPt = start
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                val prev = lastPt ?: change.position
                                                val sx = prev.x / size.width * working.width
                                                val sy = prev.y / size.height * working.height
                                                val ex = change.position.x / size.width * working.width
                                                val ey = change.position.y / size.height * working.height
                                                val c = AndroidCanvas(working)
                                                if (mode == TouchUpMode.ERASER) {
                                                    val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                                        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                                                        style = AndroidPaint.Style.STROKE
                                                        strokeCap = AndroidPaint.Cap.ROUND
                                                        strokeJoin = AndroidPaint.Join.ROUND
                                                        strokeWidth = brushRadius * 2f
                                                    }
                                                    c.drawLine(sx, sy, ex, ey, p)
                                                } else {
                                                    restorePaint.strokeWidth = brushRadius * 2f
                                                    c.drawLine(sx, sy, ex, ey, restorePaint)
                                                }
                                                lastPt = change.position
                                                drawVersion++
                                            },
                                            onDragEnd = { lastPt = null },
                                            onDragCancel = { lastPt = null }
                                        )
                                    }
                                    TouchUpMode.MAGIC -> {
                                        detectTapGestures { offset ->
                                            pushUndo()
                                            val px = (offset.x / size.width * working.width).toInt().coerceIn(0, working.width - 1)
                                            val py = (offset.y / size.height * working.height).toInt().coerceIn(0, working.height - 1)
                                            working = floodFillErase(working, px, py, colorTolerance.toInt())
                                            drawVersion++
                                        }
                                    }
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            // Light gray checkerboard so transparent cutouts are unmistakably clear
                            val cell = 24f
                            val cols = (size.width / cell).toInt() + 1
                            val rows = (size.height / cell).toInt() + 1
                            for (r in 0..rows) {
                                for (c in 0..cols) {
                                    drawRect(
                                        color = if ((r + c) % 2 == 0) Color(0xFFFFFFFF) else Color(0xFFDDE3EE),
                                        topLeft = Offset(c * cell, r * cell),
                                        size = Size(cell, cell)
                                    )
                                }
                            }
                            if (drawVersion >= 0) {
                                drawImage(
                                    image = working.asImageBitmap(),
                                    dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt())
                                )
                            }
                        }
                    }
                }

                Text(
                    when (mode) {
                        TouchUpMode.MAGIC -> "Tap any leftover background spot (connected area only, face safe!)"
                        TouchUpMode.RESTORE -> "Drag smoothly to paint accidentally erased areas back"
                        TouchUpMode.ERASER -> "Drag smoothly to erase edges • Pinch 2 fingers to zoom (${String.format("%.1f", zoom)}×)"
                    },
                    color = Color(0xFFCBD5E1),
                    style = MaterialTheme.typography.bodySmall
                )

                // High-contrast mode selector
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TouchUpMode.entries.forEach { m ->
                        val sel = mode == m
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { mode = m },
                            shape = RoundedCornerShape(12.dp),
                            color = if (sel) Color(0xFFE0E7FF) else Color(0xFF1E293B),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (sel) Color(0xFF818CF8) else Color(0xFF475569)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    m.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (sel) Color(0xFF1E1B4B) else Color.White
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    m.label,
                                    color = if (sel) Color(0xFF1E1B4B) else Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Column {
                    Text(
                        if (mode == TouchUpMode.MAGIC) "Magic Tolerance: ${colorTolerance.toInt()}" else "Brush Size: ${brushRadius.toInt()}",
                        color = Color(0xFFE2E8F0),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (mode == TouchUpMode.MAGIC) {
                        Slider(value = colorTolerance, onValueChange = { colorTolerance = it }, valueRange = 8f..75f)
                    } else {
                        Slider(value = brushRadius, onValueChange = { brushRadius = it }, valueRange = 8f..80f)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF64748B)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) { Text("Cancel", color = Color.White, fontWeight = FontWeight.SemiBold) }
                    Button(
                        onClick = { onApply(working) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFCA28), contentColor = Color.Black),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Done", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
