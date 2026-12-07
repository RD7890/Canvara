package com.rohan.canvara

import androidx.compose.foundation.background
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

@Composable
fun Inspector(vm: EditorViewModel, onClose: () -> Unit, onImportFont: () -> Unit) {
    val p = vm.primary ?: return
    val single = vm.selection.size == 1
    val isText = single && p.kind == Kind.TEXT

    val tabs = buildList {
        if (isText) add("Text")
        add("Fill")
        add("Outline")
        add("Shadow")
        if (p.kind != Kind.TEXT && p.kind != Kind.ICON) add("Shape")
        if (single) add("Layout")
        add("Arrange")
    }
    var tab by remember { mutableStateOf("Fill") }
    val activeTab = if (tab in tabs) tab else tabs.first()

    Surface(
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        color = Pal.surface,
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(top = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tabs.forEach { t -> Chip(t, t == activeTab) { tab = t } }
                }
                IconBtn(UiPaths.CHEVRON_DOWN, onClose)
            }
            Column(
                Modifier
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                when (activeTab) {
                    "Text" -> TextTab(vm, p, onImportFont)
                    "Fill" -> FillTab(vm, p)
                    "Outline" -> OutlineTab(vm, p)
                    "Shadow" -> ShadowTab(vm, p)
                    "Shape" -> ShapeTab(vm, p)
                    "Layout" -> LayoutTab(vm, p)
                    else -> ArrangeTab(vm, p)
                }
                Box(Modifier.padding(bottom = 6.dp))
            }
        }
    }
}

@Composable
private fun FillTab(vm: EditorViewModel, p: Node) {
    if (p.kind != Kind.TEXT) {
        SwitchRow("Fill", p.fill.enabled) { on -> vm.edit("fill.on") { it.copy(fill = it.fill.copy(enabled = on)) } }
    }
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
