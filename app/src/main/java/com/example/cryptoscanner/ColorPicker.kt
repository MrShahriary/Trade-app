package com.example.cryptoscanner

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

private fun toHex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

@Composable
fun ColorPickerDialog(initialHex: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val initial = colorOr(initialHex, 0xFF000000.toInt())
    val hsv0 = FloatArray(3)
    android.graphics.Color.colorToHSV(initial, hsv0)
    var hue by remember { mutableStateOf(hsv0[0]) }
    var sat by remember { mutableStateOf(hsv0[1]) }
    var bright by remember { mutableStateOf(hsv0[2]) }
    var hex by remember { mutableStateOf(toHex(initial)) }
    var svSize by remember { mutableStateOf(IntSize.Zero) }
    var hueSize by remember { mutableStateOf(IntSize.Zero) }

    fun currentArgb(): Int = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, bright))

    fun syncHex() {
        hex = toHex(currentArgb())
    }

    fun setSv(x: Float, y: Float) {
        if (svSize.width == 0 || svSize.height == 0) return
        sat = (x / svSize.width).coerceIn(0f, 1f)
        bright = 1f - (y / svSize.height).coerceIn(0f, 1f)
        syncHex()
    }

    fun setHue(x: Float) {
        if (hueSize.width == 0) return
        hue = (x / hueSize.width * 360f).coerceIn(0f, 359.9f)
        syncHex()
    }

    fun setFromHex(text: String) {
        val argb = runCatching { android.graphics.Color.parseColor(text) }.getOrNull() ?: return
        val tmp = FloatArray(3)
        android.graphics.Color.colorToHSV(argb, tmp)
        hue = tmp[0]
        sat = tmp[1]
        bright = tmp[2]
    }

    val hueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    val current = Color(currentArgb())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose color") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Canvas(
                    Modifier.fillMaxWidth().height(170.dp)
                        .onSizeChanged { svSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { p -> setSv(p.x, p.y) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    setSv(change.position.x, change.position.y)
                                }
                            )
                        }
                ) {
                    drawRect(Brush.horizontalGradient(listOf(Color.White, hueColor)))
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    drawCircle(
                        Color.White,
                        radius = 7.dp.toPx(),
                        center = Offset(sat * size.width, (1f - bright) * size.height),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }

                Canvas(
                    Modifier.fillMaxWidth().height(28.dp)
                        .onSizeChanged { hueSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { p -> setHue(p.x) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    setHue(change.position.x)
                                }
                            )
                        }
                ) {
                    val rainbow = (0..6).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it * 60f, 1f, 1f))) }
                    drawRect(Brush.horizontalGradient(rainbow))
                    val x = hue / 360f * size.width
                    drawRect(Color.White, topLeft = Offset(x - 2.dp.toPx(), 0f), size = Size(4.dp.toPx(), size.height))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).background(current))
                    OutlinedTextField(
                        value = hex,
                        onValueChange = { t ->
                            hex = t
                            setFromHex(t)
                        },
                        label = { Text("Hex") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).padding(start = 12.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = isValidColor(hex), onClick = { onConfirm(hex) }) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
