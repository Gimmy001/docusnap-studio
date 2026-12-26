package com.docusnap.studio.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RotateLeft
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.docusnap.studio.utils.ImageProcessor
import kotlin.math.roundToInt

/**
 * Reusable Photoshop/Gallery-style Interactive Crop & Straighten Editor.
 * Supports Free Crop (L/R/T/B edge sliders), Aspect Ratios (1:1, 4:3, 3:4, 16:9, 9:16, ID, Passport),
 * Custom Width/Height ratio inputs, 90° rotation, and fine degree straightening (-45°..+45°).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveCropDialog(
    source: Bitmap,
    initialRatioLabel: String = "Free",
    onDismiss: () -> Unit,
    onApply: (Bitmap) -> Unit
) {
    var baseRotation by remember { mutableIntStateOf(0) }
    var fineAngle by remember { mutableFloatStateOf(0f) }
    var selectedPreset by remember { mutableStateOf(initialRatioLabel) }
    var customW by remember { mutableStateOf("") }
    var customH by remember { mutableStateOf("") }

    var left by remember { mutableFloatStateOf(0f) }
    var top by remember { mutableFloatStateOf(0f) }
    var right by remember { mutableFloatStateOf(1f) }
    var bottom by remember { mutableFloatStateOf(1f) }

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

    val rotated = remember(source, baseRotation, fineAngle) {
        val total = baseRotation.toFloat() + fineAngle
        if (total == 0f) source else ImageProcessor.rotateBitmap(source, total)
    }

    fun applyAspectRatio(ratio: Float) {
        if (ratio <= 0f) return
        val imgRatio = rotated.width.toFloat() / rotated.height.toFloat()
        if (imgRatio > ratio) {
            val normW = (ratio / imgRatio).coerceIn(0.1f, 1f)
            left = (1f - normW) / 2f
            right = left + normW
            top = 0f
            bottom = 1f
        } else {
            val normH = (imgRatio / ratio).coerceIn(0.1f, 1f)
            top = (1f - normH) / 2f
            bottom = top + normH
            left = 0f
            right = 1f
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Crop & Straighten",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${((right - left) * rotated.width).roundToInt()} × ${((bottom - top) * rotated.height).roundToInt()} px",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Live Preview with darkened outside overlay & rule-of-thirds grid
                val imgAspect = (rotated.width.toFloat() / rotated.height.toFloat()).coerceIn(0.5f, 2.2f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141824)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(imgAspect)
                            .fillMaxSize()
                    ) {
                        Image(
                            bitmap = rotated.asImageBitmap(),
                            contentDescription = "Crop preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.FillBounds
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val l = size.width * left
                            val t = size.height * top
                            val r = size.width * right
                            val b = size.height * bottom
                            val shade = Color.Black.copy(alpha = 0.55f)
                            drawRect(shade, Offset(0f, 0f), Size(size.width, t))
                            drawRect(shade, Offset(0f, b), Size(size.width, size.height - b))
                            drawRect(shade, Offset(0f, t), Size(l, b - t))
                            drawRect(shade, Offset(r, t), Size(size.width - r, b - t))

                            // Crop frame border
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(l, t),
                                size = Size((r - l).coerceAtLeast(1f), (b - t).coerceAtLeast(1f)),
                                style = Stroke(width = 3.5f)
                            )
                            // Rule of thirds lines
                            val gw = (r - l) / 3f
                            val gh = (b - t) / 3f
                            val gridColor = Color.White.copy(alpha = 0.45f)
                            for (i in 1..2) {
                                drawLine(gridColor, Offset(l + gw * i, t), Offset(l + gw * i, b), 1.2f)
                                drawLine(gridColor, Offset(l, t + gh * i), Offset(r, t + gh * i), 1.2f)
                            }
                        }
                    }
                }

                // Aspect Ratio Presets
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presets.forEach { (label, ratio) ->
                        FilterChip(
                            selected = selectedPreset == label,
                            onClick = {
                                selectedPreset = label
                                if (ratio > 0f) applyAspectRatio(ratio)
                            },
                            label = { Text(label) }
                        )
                    }
                }

                // Custom Width / Height Ratio Input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customW,
                        onValueChange = { customW = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Width") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customH,
                        onValueChange = { customH = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Height") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val w = customW.toFloatOrNull()
                            val h = customH.toFloatOrNull()
                            if (w != null && h != null && w > 0f && h > 0f) {
                                selectedPreset = "Custom"
                                applyAspectRatio(w / h)
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Set") }
                }

                // Edge Crop Sliders (Free Trim)
                Text("Crop Area (Drag sliders to remove extra background)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Left: ${(left * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(value = left, onValueChange = { left = it.coerceAtMost(right - 0.1f) }, valueRange = 0f..0.9f)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Right: ${(right * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(value = right, onValueChange = { right = it.coerceAtLeast(left + 0.1f) }, valueRange = 0.1f..1f)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Top: ${(top * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(value = top, onValueChange = { top = it.coerceAtMost(bottom - 0.1f) }, valueRange = 0f..0.9f)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Bottom: ${(bottom * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                        Slider(value = bottom, onValueChange = { bottom = it.coerceAtLeast(top + 0.1f) }, valueRange = 0.1f..1f)
                    }
                }

                // Rotation & Fine Straighten Angle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { baseRotation = (baseRotation - 90) % 360 },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.RotateLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("-90°")
                    }
                    OutlinedButton(
                        onClick = { baseRotation = (baseRotation + 90) % 360 },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("+90°")
                    }
                }
                Text("Straighten Angle: ${fineAngle.roundToInt()}°", style = MaterialTheme.typography.bodySmall)
                Slider(value = fineAngle, onValueChange = { fineAngle = it }, valueRange = -45f..45f)

                // Cancel / Apply Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Cancel") }
                    Button(
                        onClick = {
                            val x = (rotated.width * left).toInt().coerceIn(0, rotated.width - 10)
                            val y = (rotated.height * top).toInt().coerceIn(0, rotated.height - 10)
                            val cw = (rotated.width * (right - left)).toInt().coerceIn(10, rotated.width - x)
                            val ch = (rotated.height * (bottom - top)).toInt().coerceIn(10, rotated.height - y)
                            onApply(Bitmap.createBitmap(rotated, x, y, cw, ch))
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Apply Crop") }
                }
            }
        }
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
        AndroidColor.rgb(25, 118, 210),
        AndroidColor.rgb(229, 57, 53),
        AndroidColor.rgb(67, 160, 71),
        AndroidColor.rgb(158, 158, 158),
        AndroidColor.rgb(245, 245, 245),
        AndroidColor.BLACK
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

                // Saturation/Value color box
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
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black))
                        )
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

                // Hue Slider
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

                // Quick swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickSwatches.take(6).forEach { c ->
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
