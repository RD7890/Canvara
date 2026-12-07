package com.rohan.canvara

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = Pal.dim) {
    Text(text, modifier = modifier, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun AppSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    fmt: (Float) -> String = { it.roundToInt().toString() },
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Label(label)
            Text(fmt(value), color = Pal.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Pal.accent,
                activeTrackColor = Pal.accent,
                inactiveTrackColor = Pal.line,
            ),
        )
    }
}

fun f1(v: Float): String = String.format(Locale.US, "%.1f", v)
fun f2(v: Float): String = String.format(Locale.US, "%.2f", v)

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Pal.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Pal.accent,
                uncheckedThumbColor = Pal.dim,
                uncheckedTrackColor = Pal.surface2,
                uncheckedBorderColor = Pal.line,
            ),
        )
    }
}

@Composable
fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Pal.accent else Pal.surface2)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (selected) Color.White else Pal.text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun IconBtn(
    path: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Pal.text,
    enabled: Boolean = true,
    bg: Color = Color.Transparent,
    box: Dp = 40.dp,
) {
    Box(
        modifier
            .size(box)
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        UiIcon(path, if (enabled) tint else tint.copy(alpha = 0.3f))
    }
}

@Composable
fun ActionBtn(label: String, path: String, onClick: () -> Unit, tint: Color = Pal.text) {
    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Pal.surface2)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        UiIcon(path, tint, 20.dp)
        Text(label, color = tint, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
fun GradientSlider(value: Float, brush: Brush, onChange: (Float) -> Unit) {
    val cb by rememberUpdatedState(onChange)
    var w by remember { mutableFloatStateOf(1f) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(30.dp)
            .onSizeChanged { w = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) { detectTapGestures { cb((it.x / w).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(onHorizontalDrag = { change, _ ->
                    change.consume()
                    cb((change.position.x / w).coerceIn(0f, 1f))
                })
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(brush),
        )
        Canvas(Modifier.fillMaxSize()) {
            val x = (value * size.width).coerceIn(12.dp.toPx(), size.width - 12.dp.toPx())
            val c = Offset(x, size.height / 2f)
            drawCircle(Color.White, 11.dp.toPx(), c)
            drawCircle(Color.Black.copy(alpha = 0.3f), 11.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
        }
    }
}

@Composable
fun ColorRow(label: String, color: Int, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { open = true }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Pal.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(color.toHexRgb(), color = Pal.dim, fontSize = 12.sp, modifier = Modifier.padding(end = 10.dp))
        Box(
            Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Color.White)
                .background(Color(color))
                .border(1.dp, Pal.line, RoundedCornerShape(9.dp)),
        )
    }
    if (open) ColorPickerDialog(color, onChange) { open = false }
}

@Composable
fun ColorPickerDialog(initial: Int, onChange: (Int) -> Unit, onClose: () -> Unit) {
    val hsv0 = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var h by remember { mutableFloatStateOf(hsv0[0]) }
    var s by remember { mutableFloatStateOf(hsv0[1]) }
    var v by remember { mutableFloatStateOf(hsv0[2]) }
    var a by remember { mutableFloatStateOf((initial ushr 24) / 255f) }
    var hex by remember { mutableStateOf(initial.toHexRgb().removePrefix("#")) }

    fun current(): Int = android.graphics.Color.HSVToColor((a * 255f).roundToInt(), floatArrayOf(h, s, v))
    fun push() {
        val c = current()
        hex = c.toHexRgb().removePrefix("#")
        onChange(c)
    }
    fun setFrom(c: Int) {
        val t = FloatArray(3)
        android.graphics.Color.colorToHSV(c, t)
        h = t[0]; s = t[1]; v = t[2]; a = (c ushr 24) / 255f
        hex = c.toHexRgb().removePrefix("#")
        onChange(c)
    }

    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(24.dp), color = Pal.surface) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .background(Color(current())),
                    )
                    Box(Modifier.weight(1f).padding(start = 12.dp)) {
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Pal.surface2)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text("#", color = Pal.dim, fontSize = 15.sp)
                            BasicTextField(
                                value = hex,
                                onValueChange = { t ->
                                    val clean = t.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                                    hex = clean
                                    if (clean.length == 6) {
                                        val rgb = clean.toInt(16)
                                        setFrom(((a * 255f).roundToInt() shl 24) or rgb)
                                    }
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = Pal.text, fontSize = 15.sp),
                                cursorBrush = SolidColor(Pal.accent),
                            )
                        }
                    }
                }
                Label("Hue")
                GradientSlider(
                    h / 360f,
                    Brush.horizontalGradient(
                        listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map {
                            Color(android.graphics.Color.HSVToColor(floatArrayOf(it % 360f, 1f, 1f)))
                        },
                    ),
                ) { h = it * 360f; push() }
                Label("Saturation")
                GradientSlider(
                    s,
                    Brush.horizontalGradient(
                        listOf(
                            Color(android.graphics.Color.HSVToColor(floatArrayOf(h, 0f, v))),
                            Color(android.graphics.Color.HSVToColor(floatArrayOf(h, 1f, v))),
                        ),
                    ),
                ) { s = it; push() }
                Label("Brightness")
                GradientSlider(
                    v,
                    Brush.horizontalGradient(
                        listOf(Color.Black, Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, 1f)))),
                    ),
                ) { v = it; push() }
                Label("Opacity")
                GradientSlider(
                    a,
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))),
                    ),
                ) { a = it; push() }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SWATCHES.take(8).forEach { c ->
                        Box(
                            Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .background(Color(c))
                                .border(1.dp, Pal.line, RoundedCornerShape(8.dp))
                                .clickable { setFrom(c) },
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SWATCHES.drop(8).forEach { c ->
                        Box(
                            Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .background(Color(c))
                                .border(1.dp, Pal.line, RoundedCornerShape(8.dp))
                                .clickable { setFrom(c) },
                        )
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Pal.grad)
                        .clickable(onClick = onClose)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Done", color = Color.White, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}
