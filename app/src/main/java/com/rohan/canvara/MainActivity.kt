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
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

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
    val density = LocalDensity.current
    var showSplash by remember { mutableStateOf(true) }
    var orbitOpen by remember { mutableStateOf(false) }
    var showShapes by remember { mutableStateOf(false) }
    var showIcons by remember { mutableStateOf(false) }
    var showLayers by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showBoard by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var inspectorOpen by remember { mutableStateOf(true) }
    var pending by remember { mutableStateOf<PendingExport?>(null) }
    var islandH by remember { mutableIntStateOf(0) }
    var inspectorH by remember { mutableIntStateOf(0) }

    val statusPx = WindowInsets.statusBars.getTop(density)
    val navPx = WindowInsets.navigationBars.getBottom(density)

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

    val anyOverlay = orbitOpen || showShapes || showIcons || showLayers || showExport || showBoard || showAbout || vm.groupPick
    BackHandler(enabled = anyOverlay) {
        when {
            orbitOpen -> orbitOpen = false
            showShapes -> showShapes = false
            showIcons -> showIcons = false
            showLayers -> showLayers = false
            showExport -> showExport = false
            showBoard -> showBoard = false
            showAbout -> showAbout = false
            vm.groupPick -> vm.cancelPick()
        }
    }

    val showInspector = vm.selection.isNotEmpty() && !vm.groupPick
    val inspectorShown = showInspector && inspectorOpen
    val uiAlpha by animateFloatAsState(if (vm.interacting) 0.15f else 1f, tween(180), label = "uiAlpha")

    // Tell the canvas how much screen the UI covers, so nothing is ever hidden behind it.
    LaunchedEffect(statusPx, islandH, navPx) {
        if (islandH > 0) {
            vm.setPads(
                statusPx + islandH + with(density) { 8.dp.toPx() },
                navPx + with(density) { 96.dp.toPx() },
            )
        }
    }
    LaunchedEffect(inspectorShown, inspectorH, navPx) {
        vm.panelPad = if (inspectorShown && inspectorH > 0) {
            inspectorH + navPx + with(density) { 22.dp.toPx() }
        } else 0f
    }
    // When the style card opens (or the selection changes), glide the canvas so the selection stays visible.
    LaunchedEffect(vm.selection, vm.panelPad) {
        if (vm.panelPad <= 0f || vm.interacting) return@LaunchedEffect
        delay(140)
        val target = vm.revealTarget() ?: return@LaunchedEffect
        val start = vm.pan
        animate(0f, 1f, animationSpec = tween(340, easing = FastOutSlowInEasing)) { v, _ ->
            vm.pan = start + (target - start) * v
        }
    }

    val maxContent = (LocalConfiguration.current.screenHeightDp * 0.30f).coerceIn(150f, 260f).dp

    Box(Modifier.fillMaxSize().background(Pal.bg)) {
        CanvasView(vm, Modifier.fillMaxSize())

        if (vm.nodes.isEmpty()) EmptyHint(Modifier.align(Alignment.Center))

        // ---- top island (+ group banner)
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .graphicsLayer { alpha = uiAlpha },
        ) {
            Box(
                Modifier.fillMaxWidth().padding(top = 8.dp).onSizeChanged { islandH = it.height },
                contentAlignment = Alignment.Center,
            ) {
                TopIsland(vm, onBoard = { showBoard = true }, onExport = { showExport = true })
            }
            AnimatedVisibility(visible = vm.groupPick, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Surface(
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 26.dp),
                    color = Pal.surface,
                    modifier = Modifier.padding(horizontal = 12.dp).padding(top = 8.dp),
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

        // ---- floating style card (never docked edge to edge, canvas auto-glides above it)
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 10.dp)
                .padding(bottom = 10.dp)
                .graphicsLayer { alpha = uiAlpha },
        ) {
            AnimatedVisibility(
                visible = inspectorShown,
                enter = fadeIn(tween(200)) + slideInVertically(spring(dampingRatio = 0.8f, stiffness = 300f)) { it / 2 },
                exit = fadeOut(tween(140)) + slideOutVertically { it / 2 },
            ) {
                Box(Modifier.onSizeChanged { inspectorH = it.height }) {
                    Inspector(
                        vm,
                        onClose = { inspectorOpen = false },
                        onImportFont = { fontLauncher.launch(arrayOf("*/*")) },
                        maxContent = maxContent,
                    )
                }
            }
        }

        // collapsed style tab
        AnimatedVisibility(
            visible = showInspector && !inspectorOpen,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 14.dp, bottom = 22.dp),
        ) {
            StylePill(vm.primary?.fill?.color ?: Pal.accent.toArgbInt(), { inspectorOpen = true })
        }

        LayersPanel(vm, showLayers) { showLayers = false }

        // ---- orbit dial
        val scrimA by animateFloatAsState(if (orbitOpen) 0.55f else 0f, tween(220), label = "scrim")
        if (scrimA > 0.01f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimA))
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { orbitOpen = false },
            )
        }
        val lift by animateDpAsState(
            if (inspectorShown) with(density) { inspectorH.toDp() } + 26.dp else 18.dp,
            spring(dampingRatio = 0.8f, stiffness = 300f),
            label = "dialLift",
        )
        val sel = vm.selectedNodes
        val inGroup = sel.any { it.groupId != null }
        val groupLabel = if (inGroup && !vm.groupPick) "Ungroup" else "Group"
        val specs = listOf(
            OrbitSpec("Shapes", { FilledIcon(UiPaths.PH_SHAPES, 256f, it, 24.dp) }, false, { showShapes = true }),
            OrbitSpec("Text", { UiIcon(UiPaths.TEXT, it, 24.dp) }, false, { vm.addText(); inspectorOpen = true }),
            OrbitSpec("Icons", { UiIcon(UiPaths.STAR, it, 24.dp) }, false, { showIcons = true }),
            OrbitSpec(
                groupLabel,
                { UiIcon(if (inGroup && !vm.groupPick) UiPaths.UNGROUP else UiPaths.GROUP, it, 24.dp) },
                vm.groupPick,
                {
                    when {
                        vm.groupPick -> vm.commitGroup()
                        inGroup -> vm.ungroup()
                        else -> vm.toast("Long-press Group, then tap the items to group")
                    }
                },
                onLongPress = { if (!vm.groupPick) vm.startGroupPick() },
            ),
            OrbitSpec("Layers", { UiIcon(UiPaths.LAYERS, it, 24.dp) }, showLayers, { showLayers = !showLayers }),
        )
        OrbitDial(
            expanded = orbitOpen,
            pulse = vm.nodes.isEmpty(),
            items = specs,
            onToggle = { orbitOpen = !orbitOpen },
            onCollapse = { orbitOpen = false },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(end = 14.dp, bottom = lift)
                .graphicsLayer { alpha = uiAlpha },
        )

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

        if (showSplash) SplashOverlay { showSplash = false }
    }
}

private fun Color.toArgbInt(): Int = AColor.argb(
    (alpha * 255f).toInt(), (red * 255f).toInt(), (green * 255f).toInt(), (blue * 255f).toInt(),
)
