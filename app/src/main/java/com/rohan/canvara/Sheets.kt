package com.rohan.canvara

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SheetFrame(title: String, onClose: () -> Unit, tall: Boolean, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onClose() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 40.dp, topEnd = 14.dp),
            color = Pal.surface,
            modifier = (if (tall) Modifier.fillMaxWidth().fillMaxHeight(0.78f) else Modifier.fillMaxWidth())
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { },
        ) {
            Column(Modifier.padding(horizontal = 18.dp).padding(top = 10.dp, bottom = 22.dp)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(Modifier.width(38.dp).height(4.dp).clip(RoundedCornerShape(50)).background(Pal.line))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = Pal.text, fontSize = 18.sp, fontFamily = Display, modifier = Modifier.weight(1f))
                    IconBtn(UiPaths.CLOSE, onClose)
                }
                content()
            }
        }
    }
}

@Composable
fun ShapesSheet(vm: EditorViewModel, onClose: () -> Unit) {
    data class Item(val label: String, val kind: Kind, val w: Float, val h: Float, val corner: Float)
    val shapes = listOf(
        Item("Rectangle", Kind.RECT, 200f, 140f, 0f),
        Item("Rounded", Kind.RECT, 200f, 140f, 32f),
        Item("Circle", Kind.ELLIPSE, 160f, 160f, 0f),
        Item("Ellipse", Kind.ELLIPSE, 220f, 130f, 0f),
        Item("Triangle", Kind.TRIANGLE, 170f, 150f, 0f),
        Item("Polygon", Kind.POLYGON, 160f, 160f, 0f),
        Item("Star", Kind.STAR, 170f, 170f, 0f),
        Item("Square", Kind.RECT, 150f, 150f, 0f),
    )
    SheetFrame("Add shape", onClose, tall = false) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.height(210.dp).padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(shapes) { s ->
                Column(
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Pal.surface2)
                        .clickable {
                            vm.addShape(s.kind, s.w, s.h, s.corner, s.label)
                            onClose()
                        }
                        .padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val node = Node(0, s.kind, "", 0f, 0f, 44f, if (s.h < s.w && s.kind == Kind.RECT) 32f else 44f,
                        corner = if (s.corner > 0f) 10f else 0f)
                    val d = Geometry.nodeD(node)
                    val path = remember(d) { PathCache.get(d).asComposePath() }
                    Canvas(Modifier.size(46.dp)) {
                        val s = size.minDimension / 46f
                        drawContext.canvas.save()
                        drawContext.canvas.scale(s, s)
                        drawContext.canvas.translate(1f, (46f - node.h) / 2f)
                        drawPath(path, Pal.accent)
                        drawContext.canvas.restore()
                    }
                    Text(s.label, color = Pal.text, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}

@Composable
fun IconPickerSheet(onPick: (IconEntry) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var pack by remember { mutableStateOf("phosphor") }
    var query by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<IconEntry>?>(null) }

    LaunchedEffect(pack) {
        entries = null
        style = ""
        entries = withContext(Dispatchers.IO) { IconPacks.load(ctx, pack) }
    }

    val list = entries
    val styles = remember(list) { list.orEmpty().map { it.style }.distinct() }
    val active = if (style in styles) style else (styles.firstOrNull { it == "regular" || it == "solid" } ?: styles.firstOrNull() ?: "")
    val shown = remember(list, active, query) {
        val q = query.trim().lowercase()
        list.orEmpty().filter { it.style == active && (q.isEmpty() || it.name.contains(q)) }
    }

    SheetFrame("Icons", onClose, tall = true) {
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Phosphor", pack == "phosphor") { pack = "phosphor" }
            Chip("Font Awesome", pack == "fa") { pack = "fa" }
            Chip("Basic", pack == "basic") { pack = "basic" }
        }
        Row(
            Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Pal.surface2)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UiIcon(UiPaths.SEARCH, Pal.dim, 18.dp)
            Box(Modifier.padding(start = 10.dp)) {
                if (query.isEmpty()) Text("Search icons", color = Pal.dim, fontSize = 14.sp)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Pal.text, fontSize = 14.sp),
                    cursorBrush = SolidColor(Pal.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (styles.size > 1) {
            Row(
                Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                styles.forEach { s -> Chip(s.replaceFirstChar { it.uppercase() }, s == active) { style = s } }
            }
        }
        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading…", color = Pal.dim)
            }
            list.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "This icon pack is not bundled in this build. The GitHub workflow downloads it while building " +
                        "(see README). Use the Basic tab for now.",
                    color = Pal.dim,
                    fontSize = 13.sp,
                )
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(66.dp),
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(shown, key = { it.name + "|" + it.style }) { e ->
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Pal.surface2)
                            .clickable { onPick(e) }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        IconThumb(e, Pal.text, Modifier.size(34.dp))
                        Text(
                            e.name,
                            color = Pal.dim,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LayersPanel(vm: EditorViewModel, visible: Boolean, onClose: () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally { it },
        exit = slideOutHorizontally { it },
    ) {
        Box(Modifier.fillMaxSize().padding(top = 76.dp, bottom = 120.dp, end = 10.dp, start = 40.dp), contentAlignment = Alignment.CenterEnd) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Pal.surface.copy(alpha = 0.98f),
                shadowElevation = 16.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, Pal.line),
                modifier = Modifier.fillMaxWidth().widthIn(max = 340.dp).fillMaxHeight(),
            ) {
                Column {
                    Row(Modifier.padding(start = 18.dp, end = 6.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Layers", color = Pal.text, fontSize = 20.sp, fontFamily = Display)
                        Text("  ${vm.nodes.size}", color = Pal.dim, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        IconBtn(UiPaths.CLOSE, onClose)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Pal.line))
                    if (vm.nodes.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text("No layers yet", color = Pal.dim, fontSize = 13.sp)
                        }
                    } else {
                        val rows = remember(vm.nodes) { buildRows(vm.nodes) }
                        LazyColumn(Modifier.padding(horizontal = 8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp)) {
                            items(rows.size, key = { i -> rows[i].node?.id ?: -(rows[i].groupId ?: 0L) - 1 }) { i -> LayerRow(vm, rows, i) }
                        }
                    }
                }
            }
        }
    }
}

private class LayerItem(val node: Node?, val groupId: Long?, val members: List<Node>)

private fun buildRows(nodes: List<Node>): List<LayerItem> {
    val out = ArrayList<LayerItem>()
    val seen = HashSet<Long>()
    for (n in nodes.asReversed()) {
        val g = n.groupId
        if (g == null) {
            out.add(LayerItem(n, null, emptyList()))
        } else if (seen.add(g)) {
            val members = nodes.filter { it.groupId == g }.asReversed()
            out.add(LayerItem(null, g, members))
            members.forEach { out.add(LayerItem(it, g, emptyList())) }
        }
    }
    return out
}

private val ROW_H = 48.dp

@Composable
private fun LayerRow(vm: EditorViewModel, all: List<LayerItem>, index: Int) {
    val r = all[index]
    val n = r.node
    val ids = if (n != null) listOf(n.id) else r.members.map { it.id }
    val selected = ids.all { it in vm.selection } && ids.isNotEmpty()
    val picked = vm.groupPick && ids.all { it in vm.pickSet }
    val indent = if (n != null && r.groupId != null) 18.dp else 0.dp
    val visible = (if (n != null) listOf(n) else r.members).all { it.visible }
    val locked = (if (n != null) listOf(n) else r.members).all { it.locked }
    var dragY by remember { mutableStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val rowPx = with(androidx.compose.ui.platform.LocalDensity.current) { ROW_H.toPx() }
    Row(
        Modifier
            .fillMaxWidth()
            .height(ROW_H)
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer { translationY = dragY; alpha = if (dragging) 0.92f else 1f }
            .padding(start = indent, top = 2.dp, bottom = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (dragging) Pal.surface2 else if (picked) Pal.accent2.copy(alpha = 0.25f) else if (selected) Pal.accent.copy(alpha = 0.25f) else Color.Transparent)
            .clickable {
                if (vm.groupPick) {
                    ids.forEach { vm.togglePick(it) }
                } else if (n != null) {
                    vm.selectOnly(n.id)
                } else {
                    vm.selectFromCanvas(ids.first())
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // drag handle (layers only)
        if (n != null) {
            Box(
                Modifier
                    .width(34.dp)
                    .fillMaxHeight()
                    .pointerInput(n.id) {
                        detectDragGestures(
                            onDragStart = { dragging = true },
                            onDrag = { change, amt -> change.consume(); dragY += amt.y },
                            onDragEnd = {
                                val steps = Math.round(dragY / rowPx)
                                val t = (index + steps).coerceIn(0, all.size - 1)
                                val tr = all[t]
                                val targetId = tr.node?.id ?: tr.members.firstOrNull()?.id
                                dragging = false; dragY = 0f
                                if (targetId != null && t != index) vm.moveLayerTo(n.id, targetId)
                            },
                            onDragCancel = { dragging = false; dragY = 0f },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) { UiIcon(UiPaths.GRIP, Pal.dim, 20.dp) }
        } else {
            Spacer(Modifier.width(34.dp))
        }
        val glyph = when {
            n == null -> UiPaths.GROUP
            n.kind == Kind.TEXT -> UiPaths.TEXT
            n.kind == Kind.ICON -> UiPaths.STAR
            else -> UiPaths.PLUS
        }
        Box(
            Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(Pal.surface2),
            contentAlignment = Alignment.Center,
        ) {
            if (n != null && n.kind != Kind.TEXT && n.kind != Kind.ICON) {
                val node = Node(0, n.kind, "", 0f, 0f, 18f, 18f, sides = n.sides, innerRatio = n.innerRatio)
                val d = Geometry.nodeD(node)
                val path = remember(d) { PathCache.get(d).asComposePath() }
                Canvas(Modifier.size(16.dp)) {
                    drawContext.canvas.save()
                    drawContext.canvas.scale(size.minDimension / 18f, size.minDimension / 18f)
                    drawPath(path, Pal.text.copy(alpha = 0.9f))
                    drawContext.canvas.restore()
                }
            } else {
                UiIcon(glyph, Pal.text, 16.dp)
            }
        }
        Text(
            if (n != null) n.name else "Group (${r.members.size})",
            color = if (visible) Pal.text else Pal.dim,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
        )
        IconBtn(if (visible) UiPaths.EYE else UiPaths.EYE_OFF, { vm.toggleVisible(ids) }, tint = Pal.dim, box = 36.dp)
        IconBtn(if (locked) UiPaths.LOCK else UiPaths.UNLOCK, { vm.toggleLocked(ids) }, tint = if (locked) Pal.accent else Pal.dim, box = 36.dp)
    }
}

@Composable
fun ExportDialog(onClose: () -> Unit, onExport: (zip: Boolean, scale: Float) -> Unit) {
    var scale by remember { mutableStateOf(2f) }
    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(24.dp), color = Pal.surface) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Export", color = Pal.text, fontSize = 18.sp, fontFamily = Display, fontWeight = FontWeight.Normal)
                Label("Image scale")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1f, 2f, 3f).forEach { s -> Chip("${s.toInt()}x", scale == s) { scale = s } }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Pal.grad)
                        .clickable { onExport(true, scale) }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Save ZIP  (PNG + HTML + fonts)", color = Pal.bg, fontWeight = FontWeight.SemiBold) }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Pal.surface2)
                        .clickable { onExport(false, scale) }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Save PNG only", color = Pal.text, fontWeight = FontWeight.Medium) }
                Text(
                    "The HTML has a fixed width and height equal to your canvas size (no scaling). Imported fonts are copied to a fonts folder in the ZIP.",
                    color = Pal.dim,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
fun BoardDialog(vm: EditorViewModel, onAbout: () -> Unit, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(24.dp), color = Pal.surface) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Canvas", color = Pal.text, fontSize = 18.sp, fontFamily = Display, fontWeight = FontWeight.Normal)
                Label("Size")
                BOARD_PRESETS.forEach { (name, w, h) ->
                    val on = vm.board.w == w && vm.board.h == h
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) Pal.accent.copy(alpha = 0.25f) else Color.Transparent)
                            .clickable { vm.setBoardSize(w, h) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                    ) {
                        Text(name, color = Pal.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        if (on) UiIcon(UiPaths.CHECK, Pal.accent, 18.dp)
                    }
                }
                ColorRow("Background", vm.board.color) { vm.setBoardColor(it) }
                SwitchRow("Smart guides & snapping", vm.snapEnabled) { vm.snapEnabled = it }
                Text(
                    "About & licenses",
                    color = Pal.dim,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable { onAbout() }.padding(vertical = 6.dp),
                )
                Box(
                    Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Pal.grad)
                        .clickable(onClick = onClose)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Done", color = Pal.bg, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
fun AboutDialog(onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Surface(shape = RoundedCornerShape(24.dp), color = Pal.surface) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Canvara", color = Pal.text, fontSize = 22.sp, fontFamily = Display)
                Text("Design app screens on your phone.", color = Pal.dim, fontSize = 13.sp)
                Text("Icons", color = Pal.text, fontSize = 14.sp, fontFamily = Display, fontWeight = FontWeight.Normal, modifier = Modifier.padding(top = 8.dp))
                Text(
                    "Phosphor Icons, MIT License, Copyright (c) Phosphor Icons.\n" +
                        "Font Awesome Free icons by Fonticons, Inc., licensed CC BY 4.0 (fontawesome.com/license/free).",
                    color = Pal.dim,
                    fontSize = 12.sp,
                )
                Box(
                    Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Pal.surface2)
                        .clickable(onClick = onClose)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Close", color = Pal.text, fontWeight = FontWeight.Medium) }
            }
        }
    }
}
