package com.rohan.canvara

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

private val CardShape = RoundedCornerShape(topStart = 38.dp, topEnd = 14.dp, bottomStart = 22.dp, bottomEnd = 30.dp)

@Composable
fun Inspector(
    vm: EditorViewModel,
    onClose: () -> Unit,
    onImportFont: () -> Unit,
    maxContent: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val p = vm.primary ?: return
    val single = vm.selection.size == 1
    val isText = single && p.kind == Kind.TEXT

    // key, label, icon
    val tabs = buildList {
        if (isText) add(Triple("Text", "Text", UiPaths.TEXT))
        add(Triple("Fill", "Fill", UiPaths.FILL_DROP))
        add(Triple("Outline", "Outline", UiPaths.OUTLINE_SQ))
        add(Triple("Shadow", "Shadow", UiPaths.SHADOW))
        if (p.kind != Kind.TEXT && p.kind != Kind.ICON) add(Triple("Shape", "Shape", UiPaths.HEX))
        if (single) add(Triple("Layout", "Layout", UiPaths.SCALE))
        add(Triple("Arrange", "Arrange", UiPaths.LAYERS))
    }
    var tab by remember { mutableStateOf("Fill") }
    val activeTab = if (tabs.any { it.first == tab }) tab else tabs.first().first
    var dragAcc by remember { mutableStateOf(0f) }

    Surface(
        shape = CardShape,
        color = Pal.surface.copy(alpha = 0.97f),
        shadowElevation = 18.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, Pal.line),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(top = 6.dp)) {
            // grab handle: drag down to tuck the card away
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { dragAcc = 0f },
                            onDragEnd = { if (dragAcc > 24f) onClose() },
                            onVerticalDrag = { _, dy -> dragAcc += dy },
                        )
                    }
                    .clickable { onClose() },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.width(38.dp).height(4.dp).clip(RoundedCornerShape(50)).background(Pal.line))
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { (key, label, icon) ->
                    TabPill(icon, label, key == activeTab) { tab = key }
                }
            }
            Column(
                Modifier
                    .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                    .heightIn(max = maxContent)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Crossfade(targetState = activeTab, animationSpec = tween(160), label = "tab") { t ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        when (t) {
                            "Text" -> TextTab(vm, p, onImportFont)
                            "Fill" -> FillTab(vm, p)
                            "Outline" -> OutlineTab(vm, p)
                            "Shadow" -> ShadowTab(vm, p)
                            "Shape" -> ShapeTab(vm, p)
                            "Layout" -> LayoutTab(vm, p)
                            else -> ArrangeTab(vm, p)
                        }
                    }
                }
                Box(Modifier.padding(bottom = 6.dp))
            }
        }
    }
}

@Composable
private fun TabPill(icon: String, label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Pal.accent else Pal.surface2, tween(220), label = "tabBg")
    val fg by animateColorAsState(if (selected) Pal.bg else Pal.text, tween(220), label = "tabFg")
    Row(
        Modifier
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .clip(RoundedCornerShape(if (selected) 18.dp else 50.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UiIcon(icon, fg, 20.dp)
        if (selected) {
            Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 7.dp))
        }
    }
}

@Composable
fun SwatchRow(current: Int, onPick: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SWATCHES.forEach { c ->
            val on = c == current
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .background(Color(c))
                    .border(if (on) 2.5.dp else 1.dp, if (on) Pal.accent2 else Pal.line, CircleShape)
                    .clickable { onPick(c) },
            )
        }
    }
}

@Composable
private fun FillTab(vm: EditorViewModel, p: Node) {
    if (p.kind != Kind.TEXT) {
        SwitchRow("Fill", p.fill.enabled) { on -> vm.edit("fill.on") { it.copy(fill = it.fill.copy(enabled = on)) } }
    }
    SwatchRow(p.fill.color) { c -> vm.edit("fill.c") { it.copy(fill = it.fill.copy(color = c)) } }
    ColorRow(if (p.fill.gradient) "Color 1" else "Color", p.fill.color) { c ->
        vm.edit("fill.c") { it.copy(fill = it.fill.copy(color = c)) }
    }
    SwitchRow("Gradient", p.fill.gradient) { on -> vm.edit("fill.g") { it.copy(fill = it.fill.copy(gradient = on)) } }
    if (p.fill.gradient) {
        ColorRow("Color 2", p.fill.color2) { c -> vm.edit("fill.c2") { it.copy(fill = it.fill.copy(color2 = c)) } }
        AppSlider("Angle", p.fill.angle, 0f..360f, { v -> vm.edit("fill.a") { it.copy(fill = it.fill.copy(angle = v)) } }) { "${it.toInt()}°" }
    }
}

@Composable
private fun OutlineTab(vm: EditorViewModel, p: Node) {
    SwitchRow("Outline", p.outline.enabled) { on -> vm.edit("ol.on") { it.copy(outline = it.outline.copy(enabled = on)) } }
    ColorRow("Color", p.outline.color) { c -> vm.edit("ol.c") { it.copy(outline = it.outline.copy(color = c)) } }
    AppSlider("Width", p.outline.width, 0.5f..40f, { v -> vm.edit("ol.w") { it.copy(outline = it.outline.copy(width = v)) } }, ::f1)
}

@Composable
private fun ShadowTab(vm: EditorViewModel, p: Node) {
    val s = p.shadow
    SwitchRow("Shadow", s.enabled) { on -> vm.edit("sh.on") { it.copy(shadow = it.shadow.copy(enabled = on)) } }
    ColorRow("Color", s.color) { c -> vm.edit("sh.c") { it.copy(shadow = it.shadow.copy(color = c)) } }
    AppSlider("Opacity", s.opacity, 0f..1f, { v -> vm.edit("sh.op") { it.copy(shadow = it.shadow.copy(opacity = v)) } }) { "${(it * 100).toInt()}%" }
    AppSlider("Blur", s.blur, 0f..100f, { v -> vm.edit("sh.b") { it.copy(shadow = it.shadow.copy(blur = v)) } })
    AppSlider("Distance X", s.dx, -100f..100f, { v -> vm.edit("sh.dx") { it.copy(shadow = it.shadow.copy(dx = v)) } })
    AppSlider("Distance Y", s.dy, -100f..100f, { v -> vm.edit("sh.dy") { it.copy(shadow = it.shadow.copy(dy = v)) } })
}

@Composable
private fun ShapeTab(vm: EditorViewModel, p: Node) {
    if (p.kind != Kind.ELLIPSE) {
        val maxC = if (p.kind == Kind.RECT) max(1f, min(p.w, p.h) / 2f) else max(1f, min(p.w, p.h) / 3f)
        AppSlider("Corner rounding", p.corner, 0f..maxC, { v -> vm.edit("corner") { it.copy(corner = v) } })
    }
    if (p.kind == Kind.POLYGON || p.kind == Kind.STAR) {
        AppSlider(if (p.kind == Kind.STAR) "Points" else "Sides", p.sides.toFloat(), 3f..12f, { v -> vm.edit("sides") { it.copy(sides = v.toInt()) } })
    }
    if (p.kind == Kind.STAR) {
        AppSlider("Inner radius", p.innerRatio, 0.2f..0.9f, { v -> vm.edit("inner") { it.copy(innerRatio = v) } }, ::f2)
    }
}

@Composable
private fun LayoutTab(vm: EditorViewModel, p: Node) {
    val maxSide = max(vm.board.w, vm.board.h) * 1.5f
    when (p.kind) {
        Kind.TEXT -> AppSlider("Width", p.w, 20f..maxSide, { v -> vm.edit("w") { it.copy(w = v) } })
        Kind.ICON -> AppSlider("Size", p.w, 8f..maxSide, { v -> vm.edit("size") { it.copy(w = v, h = v) } })
        else -> {
            AppSlider("Width", p.w, 8f..maxSide, { v -> vm.edit("w") { it.copy(w = v) } })
            AppSlider("Height", p.h, 8f..maxSide, { v -> vm.edit("h") { it.copy(h = v) } })
        }
    }
    AppSlider("Rotation", p.rotation, 0f..360f, { v -> vm.edit("rot") { it.copy(rotation = v) } }) { "${it.toInt()}°" }
    AppSlider("Opacity", p.opacity, 0f..1f, { v -> vm.edit("op") { it.copy(opacity = v) } }) { "${(it * 100).toInt()}%" }
}

@Composable
private fun TextTab(vm: EditorViewModel, p: Node, onImportFont: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Pal.surface2)
            .clickable { vm.editTextId = p.id }
            .padding(12.dp),
    ) {
        Text(if (p.text.isBlank()) "Tap to edit text" else p.text, color = Pal.text, fontSize = 14.sp, maxLines = 2)
    }
    Label("Font", Modifier.padding(top = 8.dp))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("sans" to "Sans", "serif" to "Serif", "mono" to "Mono", "cursive" to "Cursive").forEach { (k, name) ->
            Chip(name, p.fontKey == k) { vm.edit("font") { it.copy(fontKey = k) } }
        }
        vm.fonts.forEach { file ->
            Chip(file.substringBeforeLast('.'), p.fontKey == "file:$file") { vm.edit("font") { it.copy(fontKey = "file:$file") } }
        }
        Chip("+ Import font", false, onClick = onImportFont)
    }
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("Bold", p.bold) { vm.edit("bold") { it.copy(bold = !it.bold) } }
        Chip("Italic", p.italic) { vm.edit("italic") { it.copy(italic = !it.italic) } }
        Chip("Left", p.align == 0) { vm.edit("align") { it.copy(align = 0) } }
        Chip("Center", p.align == 1) { vm.edit("align") { it.copy(align = 1) } }
        Chip("Right", p.align == 2) { vm.edit("align") { it.copy(align = 2) } }
    }
    AppSlider("Font size", p.fontSize, 8f..300f, { v -> vm.edit("fs") { it.copy(fontSize = v) } })
    AppSlider("Line height", p.lineHeight, 0.6f..3f, { v -> vm.edit("lh") { it.copy(lineHeight = v) } }, ::f2)
    AppSlider("Letter spacing", p.letterSpacing, -0.1f..0.6f, { v -> vm.edit("ls") { it.copy(letterSpacing = v) } }, ::f2)
}

@Composable
private fun ArrangeTab(vm: EditorViewModel, p: Node) {
    var renaming by remember { mutableStateOf(false) }
    val sel = vm.selectedNodes
    val inGroup = sel.any { it.groupId != null }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionBtn("Front", UiPaths.FRONT, { vm.bringToFront() })
        ActionBtn("Forward", UiPaths.UP, { vm.moveForward() })
        ActionBtn("Backward", UiPaths.DOWN, { vm.moveBackward() })
        ActionBtn("Back", UiPaths.BACK, { vm.sendToBack() })
        ActionBtn("Center H", UiPaths.ALIGN_H, { vm.centerSelection(true) })
        ActionBtn("Center V", UiPaths.ALIGN_V, { vm.centerSelection(false) })
    }
    Row(
        Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ActionBtn("Duplicate", UiPaths.COPY, { vm.duplicateSelection() })
        ActionBtn(if (p.locked) "Unlock" else "Lock", if (p.locked) UiPaths.UNLOCK else UiPaths.LOCK, { vm.toggleLocked(vm.selection.toList()) })
        if (vm.selection.size == 1) ActionBtn("Rename", UiPaths.RENAME, { renaming = true })
        if (inGroup) ActionBtn("Ungroup", UiPaths.UNGROUP, { vm.ungroup() })
        ActionBtn("Delete", UiPaths.TRASH, { vm.deleteSelection() }, tint = Pal.danger)
    }
    if (renaming) {
        var name by remember { mutableStateOf(p.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            containerColor = Pal.surface,
            title = { Text("Rename layer", color = Pal.text) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { vm.rename(p.id, name); renaming = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun TextEditDialog(vm: EditorViewModel, id: Long) {
    val n = vm.nodeById(id)
    if (n == null) {
        vm.editTextId = null
        return
    }
    var text by remember(id) { mutableStateOf(n.text) }
    AlertDialog(
        onDismissRequest = { vm.editTextId = null },
        containerColor = Pal.surface,
        title = { Text("Edit text", color = Pal.text, fontWeight = FontWeight.SemiBold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
            )
        },
        confirmButton = { TextButton(onClick = { vm.setText(id, text); vm.editTextId = null }) { Text("Done") } },
        dismissButton = { TextButton(onClick = { vm.editTextId = null }) { Text("Cancel") } },
    )
}
