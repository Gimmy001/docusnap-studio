package com.docusnap.studio.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Exposure
import androidx.compose.material.icons.outlined.Filter
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Gradient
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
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
 * Minimal Gallery-Style Full-Screen Studio Editor (100% On-Device).
 * Features:
 * - Direct touch-draggable thick white L-corner & mid-edge bar crop handles
 * - Aspect ratio lock + free drag of whole locked box
 * - Image zoom inside crop frame
 * - Minimal bottom mode tabs: Crop | Adjust | Filter (with Cancel / Reset / Done)
 * - Live Compare (press & hold) in Adjust mode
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

    // Geometry state
    var baseRotation by remember { mutableIntStateOf(0) }
    var mirrored by remember { mutableStateOf(false) }
    var fineAngle by remember { mutableFloatStateOf(0f) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var selectedPreset by remember { mutableStateOf(initialRatioLabel) }
    var lockedRatio by remember { mutableFloatStateOf(0f) } // 0 = Free
    var customW by remember { mutableStateOf("") }
    var customH by remember { mutableStateOf("") }
    var showCustomRatioRow by remember { mutableStateOf(false) }

    // Crop normalized bounds (0..1 relative to display frame)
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
        "Passport" to 3.5f / 4.5f
    )
    val filterNames = listOf("Original", "Vivid", "Warm", "Cool", "Clear Doc", "B&W")

    // Apply rotation + mirror + zoom crop
    val transformed = remember(source, baseRotation, mirrored, fineAngle, zoom) {
        var bmp = source
        val totalRot = baseRotation.toFloat() + fineAngle
        if (totalRot != 0f) bmp = ImageProcessor.rotateBitmap(bmp, totalRot)
        if (mirrored) bmp = ImageProcessor.flipHorizontal(bmp)
        if (zoom > 1.01f) {
            val cw = (bmp.width / zoom).roundToInt().coerceAtLeast(20)
            val ch = (bmp.height / zoom).roundToInt().coerceAtLeast(20)
            val cx = ((bmp.width - cw) / 2).coerceAtLeast(0)
            val cy = ((bmp.height - ch) / 2).coerceAtLeast(0)
            bmp = Bitmap.createBitmap(bmp, cx, cy, cw, ch)
        }
        bmp
    }

    val previewBitmap = remember(
        transformed, exposure, brightness, contrast, saturation, warmth, highlights, shadows, selectedFilter
    ) {
        val untouched = exposure == 0f && brightness == 0f && contrast == 0f &&
            saturation == 1f && warmth == 0f && highlights == 0f && shadows == 0f &&
            selectedFilter == "Original"
        if (untouched) transformed
        else ImageProcessor.applyToneAndFilter(
            transformed, exposure, brightness, contrast, saturation, warmth, highlights, shadows, selectedFilter
        )
    }

    fun applyAspectRatio(ratio: Float) {
        lockedRatio = ratio
        if (ratio <= 0f) return
        val imgRatio = transformed.width.toFloat() / transformed.height.toFloat()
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

    fun resetAll() {
        baseRotation = 0; mirrored = false; fineAngle = 0f; zoom = 1f
        left = 0f; top = 0f; right = 1f; bottom = 1f
        selectedPreset = "Free"; lockedRatio = 0f
        exposure = 0f; brightness = 0f; contrast = 0f; saturation = 1f
        warmth = 0f; highlights = 0f; shadows = 0f; selectedFilter = "Original"
    }

    // Active drag handle tracker
    var activeHandle by remember { mutableStateOf("NONE") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0B0D12)
        ) {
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
                        text = "${((right - left) * transformed.width).roundToInt()} × ${((bottom - top) * transformed.height).roundToInt()} px",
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

                // Large Clean Preview Canvas with Direct Touch-Draggable Handles
                val imgAspect = (transformed.width.toFloat() / transformed.height.toFloat()).coerceIn(0.45f, 2.2f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(imgAspect)
                            .fillMaxSize()
                    ) {
                        Image(
                            bitmap = (if (isComparing) transformed else previewBitmap).asImageBitmap(),
                            contentDescription = "Studio preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.FillBounds
                        )

                        // Direct touch crop overlay (only active on Crop tab)
                        if (activeTab == EditorTab.CROP) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(lockedRatio, transformed.width, transformed.height) {
                                        val touchTol = 0.09f
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                val nx = (start.x / size.width).coerceIn(0f, 1f)
                                                val ny = (start.y / size.height).coerceIn(0f, 1f)
                                                activeHandle = when {
                                                    abs(nx - left) < touchTol && abs(ny - top) < touchTol -> "TL"
                                                    abs(nx - right) < touchTol && abs(ny - top) < touchTol -> "TR"
                                                    abs(nx - left) < touchTol && abs(ny - bottom) < touchTol -> "BL"
                                                    abs(nx - right) < touchTol && abs(ny - bottom) < touchTol -> "BR"
                                                    lockedRatio == 0f && abs(nx - left) < touchTol && ny in top..bottom -> "L"
                                                    lockedRatio == 0f && abs(nx - right) < touchTol && ny in top..bottom -> "R"
                                                    lockedRatio == 0f && abs(ny - top) < touchTol && nx in left..right -> "T"
                                                    lockedRatio == 0f && abs(ny - bottom) < touchTol && nx in left..right -> "B"
                                                    nx in left..right && ny in top..bottom -> "MOVE"
                                                    else -> "NONE"
                                                }
                                            },
                                            onDragEnd = { activeHandle = "NONE" },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                val dx = dragAmount.x / size.width
                                                val dy = dragAmount.y / size.height
                                                val minSize = 0.14f
                                                val imgR = transformed.width.toFloat() / transformed.height.toFloat()
                                                val normAspect = if (lockedRatio > 0f) lockedRatio / imgR else 0f

                                                when (activeHandle) {
                                                    "MOVE" -> {
                                                        val w = right - left
                                                        val h = bottom - top
                                                        left = (left + dx).coerceIn(0f, 1f - w)
                                                        right = left + w
                                                        top = (top + dy).coerceIn(0f, 1f - h)
                                                        bottom = top + h
                                                    }
                                                    "L" -> left = (left + dx).coerceIn(0f, right - minSize)
                                                    "R" -> right = (right + dx).coerceIn(left + minSize, 1f)
                                                    "T" -> top = (top + dy).coerceIn(0f, bottom - minSize)
                                                    "B" -> bottom = (bottom + dy).coerceIn(top + minSize, 1f)
                                                    "TL" -> {
                                                        val nl = (left + dx).coerceIn(0f, right - minSize)
                                                        if (normAspect > 0f) {
                                                            val nw = right - nl
                                                            val nh = nw / normAspect
                                                            val nt = bottom - nh
                                                            if (nt >= 0f && nh >= minSize) { left = nl; top = nt }
                                                        } else {
                                                            left = nl
                                                            top = (top + dy).coerceIn(0f, bottom - minSize)
                                                        }
                                                    }
                                                    "TR" -> {
                                                        val nr = (right + dx).coerceIn(left + minSize, 1f)
                                                        if (normAspect > 0f) {
                                                            val nw = nr - left
                                                            val nh = nw / normAspect
                                                            val nt = bottom - nh
                                                            if (nt >= 0f && nh >= minSize) { right = nr; top = nt }
                                                        } else {
                                                            right = nr
                                                            top = (top + dy).coerceIn(0f, bottom - minSize)
                                                        }
                                                    }
                                                    "BL" -> {
                                                        val nl = (left + dx).coerceIn(0f, right - minSize)
                                                        if (normAspect > 0f) {
                                                            val nw = right - nl
                                                            val nh = nw / normAspect
                                                            val nb = top + nh
                                                            if (nb <= 1f && nh >= minSize) { left = nl; bottom = nb }
                                                        } else {
                                                            left = nl
                                                            bottom = (bottom + dy).coerceIn(top + minSize, 1f)
                                                        }
                                                    }
                                                    "BR" -> {
                                                        val nr = (right + dx).coerceIn(left + minSize, 1f)
                                                        if (normAspect > 0f) {
                                                            val nw = nr - left
                                                            val nh = nw / normAspect
                                                            val nb = top + nh
                                                            if (nb <= 1f && nh >= minSize) { right = nr; bottom = nb }
                                                        } else {
                                                            right = nr
                                                            bottom = (bottom + dy).coerceIn(top + minSize, 1f)
                                                        }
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
                                val shade = Color.Black.copy(alpha = 0.58f)

                                drawRect(shade, Offset(0f, 0f), Size(size.width, t))
                                drawRect(shade, Offset(0f, b), Size(size.width, size.height - b))
                                drawRect(shade, Offset(0f, t), Size(l, b - t))
                                drawRect(shade, Offset(r, t), Size(size.width - r, b - t))

                                // Thin white border & subtle rule-of-thirds grid
                                drawRect(Color.White.copy(alpha = 0.85f), Offset(l, t), Size(r - l, b - t), style = Stroke(2f))
                                val gw = (r - l) / 3f
                                val gh = (b - t) / 3f
                                for (i in 1..2) {
                                    drawLine(Color.White.copy(alpha = 0.30f), Offset(l + gw * i, t), Offset(l + gw * i, b), 1.2f)
                                    drawLine(Color.White.copy(alpha = 0.30f), Offset(l, t + gh * i), Offset(r, t + gh * i), 1.2f)
                                }

                                // Thick white L-shaped corner handles
                                val cornerLen = 34f
                                val strokeW = 7f
                                val cColor = Color.White
                                // TL
                                drawLine(cColor, Offset(l, t), Offset(l + cornerLen, t), strokeW)
                                drawLine(cColor, Offset(l, t), Offset(l, t + cornerLen), strokeW)
                                // TR
                                drawLine(cColor, Offset(r - cornerLen, t), Offset(r, t), strokeW)
                                drawLine(cColor, Offset(r, t), Offset(r, t + cornerLen), strokeW)
                                // BL
                                drawLine(cColor, Offset(l, b), Offset(l + cornerLen, b), strokeW)
                                drawLine(cColor, Offset(l, b - cornerLen), Offset(l, b), strokeW)
                                // BR
                                drawLine(cColor, Offset(r - cornerLen, b), Offset(r, b), strokeW)
                                drawLine(cColor, Offset(r, b - cornerLen), Offset(r, b), strokeW)

                                // Thick mid-edge bars (Gallery-style!)
                                val barLen = 38f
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
                            // Quick row: Rotate, Mirror, Ratio, Straighten, Zoom
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                StudioMiniIconBtn("Rotate", Icons.Outlined.RotateRight, false) {
                                    baseRotation = (baseRotation + 90) % 360
                                }
                                StudioMiniIconBtn("Mirror", Icons.Outlined.Flip, mirrored) {
                                    mirrored = !mirrored
                                }
                                StudioMiniIconBtn("Ratio", Icons.Outlined.Crop, activeCropTool == CropTool.RATIO) {
                                    activeCropTool = CropTool.RATIO
                                }
                                StudioMiniIconBtn("Angle", Icons.Outlined.Straighten, activeCropTool == CropTool.STRAIGHTEN) {
                                    activeCropTool = CropTool.STRAIGHTEN
                                }
                                StudioMiniIconBtn("Zoom", Icons.Outlined.ZoomIn, activeCropTool == CropTool.ZOOM) {
                                    activeCropTool = CropTool.ZOOM
                                }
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
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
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
                                            ) { Text("Lock") }
                                        }
                                    }
                                }
                                CropTool.STRAIGHTEN -> {
                                    Text(
                                        "Straighten: ${fineAngle.roundToInt()}°",
                                        color = Color(0xFFFFCA28),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    )
                                    Slider(
                                        value = fineAngle,
                                        onValueChange = { fineAngle = it },
                                        valueRange = -45f..45f,
                                        colors = SliderDefaults.colors(thumbColor = Color(0xFFFFCA28), activeTrackColor = Color(0xFFFFCA28))
                                    )
                                }
                                CropTool.ZOOM -> {
                                    Text(
                                        "Zoom: ${String.format("%.2f", zoom)}×",
                                        color = Color(0xFFFFCA28),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    )
                                    Slider(
                                        value = zoom,
                                        onValueChange = { zoom = it },
                                        valueRange = 1f..3f,
                                        colors = SliderDefaults.colors(thumbColor = Color(0xFFFFCA28), activeTrackColor = Color(0xFFFFCA28))
                                    )
                                }
                            }
                        }

                        EditorTab.ADJUST -> {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(AdjustTool.entries) { tool ->
                                    StudioMiniIconBtn(
                                        label = tool.label,
                                        icon = tool.icon,
                                        selected = activeAdjustTool == tool
                                    ) {
                                        if (tool == AdjustTool.AUTO) {
                                            exposure = 0.12f
                                            brightness = 0.08f
                                            contrast = 0.16f
                                            saturation = 1.12f
                                        } else {
                                            activeAdjustTool = tool
                                        }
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

                    // Minimal Mode Switcher: Crop | Adjust | Filter
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        EditorTab.entries.forEach { tab ->
                            val sel = activeTab == tab
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { activeTab = tab }
                                    .padding(horizontal = 18.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (sel) Color(0xFFFFCA28) else Color(0xFF9AA4BF),
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (sel) Color(0xFFFFCA28) else Color(0xFF9AA4BF)
                                )
                            }
                        }
                    }

                    // Bottom Cancel • Reset • Done Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel", color = Color(0xFFFFCA28), fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(onClick = { resetAll() }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Reset", tint = Color.White)
                        }
                        Button(
                            onClick = {
                                val x = (previewBitmap.width * left).toInt().coerceIn(0, previewBitmap.width - 10)
                                val y = (previewBitmap.height * top).toInt().coerceIn(0, previewBitmap.height - 10)
                                val cw = (previewBitmap.width * (right - left)).toInt().coerceIn(10, previewBitmap.width - x)
                                val ch = (previewBitmap.height * (bottom - top)).toInt().coerceIn(10, previewBitmap.height - y)
                                onApply(Bitmap.createBitmap(previewBitmap, x, y, cw, ch))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFCA28), contentColor = Color.Black),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Done", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioMiniIconBtn(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(if (selected) Color(0xFFFFCA28) else Color(0xFF1F2533), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color.Black else Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) Color(0xFFFFCA28) else Color(0xFFB5BDD2),
            maxLines = 1
        )
    }
}

/**
 * Full HSV Color Picker Dialog so users can choose any background color beyond presets.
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
    val selectedColorInt = remember(hue, sat, value) {
        AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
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
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pick Background Color", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(selectedColorInt))
                            .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.White, Color(AndroidColor.HSVToColor(floatArrayOf(hue, 1f, 1f))))
                            )
                        )
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        .pointerInput(hue) {
                            detectTapGestures { offset ->
                                sat = (offset.x / size.width).coerceIn(0f, 1f)
                                value = 1f - (offset.y / size.height).coerceIn(0f, 1f)
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = Color.White,
                            radius = 12f,
                            center = Offset(size.width * sat, size.height * (1f - value)),
                            style = Stroke(width = 4f)
                        )
                    }
                }

                Text("Color Hue: ${hue.toInt()}°", style = MaterialTheme.typography.bodySmall)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                            )
                        )
                )
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickSwatches.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onColorSelected(selectedColorInt) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Use Color") }
                }
            }
        }
    }
}
