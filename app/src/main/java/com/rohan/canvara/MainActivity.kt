package com.rohan.canvara

import android.graphics.Color as AColor
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberUpdatedState

class MainActivity : ComponentActivity() {
    private val vm: EditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
        )
        setContent {
            CanvaraTheme {
                AppRoot(vm)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        vm.saveNow()
    }
}

private data class PendingExport(val zip: Boolean, val scale: Float)

@Composable
fun AppRoot(vm: EditorViewModel) {
    val ctx = LocalContext.current
    var showShapes by remember { mutableStateOf(false) }
    var showIcons by remember { mutableStateOf(false) }
    var showLayers by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showBoard by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var inspectorOpen by remember { mutableStateOf(true) }
    var pending by remember { mutableStateOf<PendingExport?>(null) }

    fun runExport(uri: android.net.Uri?, zip: Boolean, scale: Float) {
        if (uri == null) return
        val nodes = vm.nodes
        val board = vm.board
        val main = Handler(Looper.getMainLooper())
        Thread {
            val msg = try {
                if (zip) Exporter.writeZip(ctx, uri, nodes, board, scale) else Exporter.writePng(ctx, uri, nodes, board, scale)
                "Exported"
            } catch (e: Exception) {
                "Export failed: ${e.message}"
            }
            main.post { Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show() }
        }.start()
    }

    val zipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val p = pending
        if (p != null) runExport(uri, true, p.scale)
    }
    val pngLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val p = pending
        if (p != null) runExport(uri, false, p.scale)
    }
    val fontLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val key = vm.importFont(uri)
            if (key != null) vm.edit("font") { it.copy(fontKey = key) }
        }
    }

    val anyOverlay = showShapes || showIcons || showLayers || showExport || showBoard || showAbout || vm.groupPick
    BackHandler(enabled = anyOverlay) {
        when {
            showShapes -> showShapes = false
            showIcons -> showIcons = false
            showLayers -> showLayers = false
            showExport -> showExport = false
            showBoard -> showBoard = false
            showAbout -> showAbout = false
            vm.groupPick -> vm.cancelPick()
        }
    }

    Box(Modifier.fillMaxSize().background(Pal.bg)) {
        CanvasView(vm, Modifier.fillMaxSize())

        if (vm.nodes.isEmpty()) {
            Column(
                Modifier.align(Alignment.Center).padding(40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Start designing", color = Pal.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Add a shape, text or an icon from the bar below. Pinch to zoom, drag empty space to pan.",
                    color = Pal.dim,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        // ---- top bar
        Column(Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.statusBars)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = RoundedCornerShape(50), color = Pal.surface) {
                    Row {
                        IconBtn(UiPaths.UNDO, { vm.undo() }, enabled = vm.canUndo)
                        IconBtn(UiPaths.REDO, { vm.redo() }, enabled = vm.canRedo)
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Pal.surface)
                            .clickable { showBoard = true }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${vm.board.w.toInt()} × ${vm.board.h.toInt()}",
                            color = Pal.text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        UiIcon(UiPaths.CHEVRON_DOWN, Pal.dim, 16.dp, Modifier.padding(start = 4.dp))
                    }
                }
                Surface(shape = RoundedCornerShape(50), color = Pal.surface) {
                    Row {
                        IconBtn(UiPaths.FIT, { vm.fit() })
                        IconBtn(UiPaths.LAYERS, { showLayers = !showLayers })
                        IconBtn(UiPaths.EXPORT, { showExport = true }, tint = Pal.accent)
                    }
                }
            }
            AnimatedVisibility(visible = vm.groupPick, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Pal.surface,
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Group mode", color = Pal.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("Tap items to add them · ${vm.pickSet.size} picked", color = Pal.dim, fontSize = 11.sp)
                        }
                        Chip("Cancel", false) { vm.cancelPick() }
                        Box(Modifier.padding(start = 6.dp)) { Chip("Group", true) { vm.commitGroup() } }
                    }
                }
            }
        }

        // ---- bottom: inspector + dock
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            val showInspector = vm.selection.isNotEmpty() && !vm.groupPick
            AnimatedVisibility(
                visible = showInspector && inspectorOpen,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Inspector(vm, onClose = { inspectorOpen = false }, onImportFont = { fontLauncher.launch(arrayOf("*/*")) })
            }
            if (showInspector && !inspectorOpen) {
                Box(Modifier.fillMaxWidth().padding(bottom = 6.dp), contentAlignment = Alignment.Center) {
                    Chip("Edit style", true) { inspectorOpen = true }
                }
            }
            Surface(
                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                color = Pal.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    val sel = vm.selectedNodes
                    val inGroup = sel.any { it.groupId != null }
                    DockItem("Shapes", { FilledIcon(UiPaths.PH_SHAPES, 256f, it, 22.dp) }, false, { showShapes = true })
                    DockItem("Text", { UiIcon(UiPaths.TEXT, it) }, false, { vm.addText(); inspectorOpen = true })
                    DockItem("Icons", { UiIcon(UiPaths.STAR, it) }, false, { showIcons = true })
                    DockItem(
                        if (inGroup && !vm.groupPick) "Ungroup" else "Group",
                        { UiIcon(if (inGroup && !vm.groupPick) UiPaths.UNGROUP else UiPaths.GROUP, it) },
                        vm.groupPick,
                        {
                            when {
                                vm.groupPick -> vm.commitGroup()
                                inGroup -> vm.ungroup()
                                else -> vm.toast("Long-press Group, then tap the items to group")
                            }
                        },
                        onLongPress = { if (!vm.groupPick) vm.startGroupPick() },
                    )
                    DockItem("Layers", { UiIcon(UiPaths.LAYERS, it) }, showLayers, { showLayers = !showLayers })
                }
            }
        }

        LayersPanel(vm, showLayers) { showLayers = false }

        if (showShapes) ShapesSheet(vm) { showShapes = false; inspectorOpen = true }
        if (showIcons) IconPickerSheet(
            onPick = { vm.addIcon(it); showIcons = false; inspectorOpen = true },
            onClose = { showIcons = false },
        )
        if (showExport) ExportDialog(onClose = { showExport = false }) { zip, scale ->
            showExport = false
            pending = PendingExport(zip, scale)
            if (zip) zipLauncher.launch("canvara-design.zip") else pngLauncher.launch("canvara-design.png")
        }
        if (showBoard) BoardDialog(vm, onAbout = { showBoard = false; showAbout = true }) { showBoard = false }
        if (showAbout) AboutDialog { showAbout = false }
        vm.editTextId?.let { TextEditDialog(vm, it) }
    }
}

@Composable
private fun DockItem(
    label: String,
    icon: @Composable (Color) -> Unit,
    active: Boolean,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
) {
    val click by rememberUpdatedState(onClick)
    val long by rememberUpdatedState(onLongPress)
    val tint = if (active) Pal.accent2 else Pal.text
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) Pal.accent2.copy(alpha = 0.16f) else Color.Transparent)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { click() }, onLongPress = { long?.invoke() })
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon(tint)
        Text(label, color = tint, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
    }
}
