package com.rohan.canvara

import android.app.Application
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.AndroidViewModel
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

sealed class Hit {
    object None : Hit()
    data class OnNode(val id: Long) : Hit()
    data class Corner(val idx: Int) : Hit()
    object Rotate : Hit()
}

private data class Snap(val nodes: List<Node>, val board: Artboard)

/** A smart-guide line in world coordinates. vertical = line at x = pos, spanning y from..to. */
class Guide(val vertical: Boolean, val pos: Float, val from: Float, val to: Float)

private class Bounds(val l: Float, val t: Float, val r: Float, val b: Float) {
    val cx get() = (l + r) / 2f
    val cy get() = (t + b) / 2f
}

private class SnapTarget(val pos: Float, val box: Bounds)

class EditorViewModel(app: Application) : AndroidViewModel(app) {
    var nodes by mutableStateOf<List<Node>>(emptyList())
        private set
    var board by mutableStateOf(Artboard())
        private set
    var selection by mutableStateOf<Set<Long>>(emptySet())
        private set
    var groupPick by mutableStateOf(false)
        private set
    var pickSet by mutableStateOf<Set<Long>>(emptySet())
        private set
    var zoom by mutableFloatStateOf(1f)
    var pan by mutableStateOf(Offset.Zero)
    var viewSize by mutableStateOf(IntSize.Zero)
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set
    var editTextId by mutableStateOf<Long?>(null)
    var fonts by mutableStateOf<List<String>>(emptyList())
        private set

    /** True while an item is being dragged / resized / rotated (UI fades out of the way). */
    var interacting by mutableStateOf(false)
        private set
    var guides by mutableStateOf<List<Guide>>(emptyList())
        private set
    var snapEnabled by mutableStateOf(true)

    /** Pixels of the screen covered by always-on UI at the top / bottom (used by fit). */
    var topPad by mutableFloatStateOf(0f)
        private set
    var bottomPad by mutableFloatStateOf(0f)
        private set
    /** Pixels covered at the bottom by the style card while it is open (0 when closed). */
    var panelPad by mutableFloatStateOf(0f)
    private var userMoved = false
    private var dragStart: Map<Long, Node> = emptyMap()
    private var dragRaw = Offset.Zero

    var density = 1f
    var lastTapTime = 0L
    var lastTapPos = Offset.Zero

    private var nextId = 1L
    private var nextGroup = 1L
    private val undoStack = ArrayList<Snap>()
    private val redoStack = ArrayList<Snap>()
    private var lastKey: String? = null
    private var lastTime = 0L
    private var fitted = false
    private val handler = Handler(Looper.getMainLooper())
    private val saveFile = File(app.filesDir, "project.json")
    private val saveRunnable = Runnable { saveNow() }

    init {
        Fonts.init(app)
        fonts = Fonts.listImported()
        Persist.load(saveFile)?.let {
            nodes = it.nodes
            board = it.board
            nextId = max(it.nextId, (it.nodes.maxOfOrNull { n -> n.id } ?: 0L) + 1L)
            nextGroup = it.nextGroup
        }
    }

    // ---------------------------------------------------------------- helpers
    fun toast(msg: String) {
        Toast.makeText(getApplication<Application>(), msg, Toast.LENGTH_SHORT).show()
    }

    fun nodeById(id: Long): Node? = nodes.firstOrNull { it.id == id }

    val primary: Node?
        get() = nodes.lastOrNull { it.id in selection }

    val selectedNodes: List<Node>
        get() = nodes.filter { it.id in selection }

    fun scheduleSave() {
        handler.removeCallbacks(saveRunnable)
        handler.postDelayed(saveRunnable, 600)
    }

    fun saveNow() {
        handler.removeCallbacks(saveRunnable)
        val n = nodes
        val b = board
        val id = nextId
        val g = nextGroup
        Thread { try { Persist.save(saveFile, n, b, id, g) } catch (e: Exception) { } }.start()
    }

    private fun pushUndo() {
        undoStack.add(Snap(nodes, board))
        if (undoStack.size > 100) undoStack.removeAt(0)
        redoStack.clear()
        refreshFlags()
    }

    private fun discrete() {
        pushUndo()
        lastKey = null
    }

    private fun refreshFlags() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.add(Snap(nodes, board))
        val s = undoStack.removeAt(undoStack.size - 1)
        nodes = s.nodes
        board = s.board
        selection = selection.filter { id -> nodes.any { it.id == id } }.toSet()
        lastKey = null
        refreshFlags()
        scheduleSave()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.add(Snap(nodes, board))
        val s = redoStack.removeAt(redoStack.size - 1)
        nodes = s.nodes
        board = s.board
        selection = selection.filter { id -> nodes.any { it.id == id } }.toSet()
        lastKey = null
        refreshFlags()
        scheduleSave()
    }

    private fun fixText(n: Node): Node = if (n.kind == Kind.TEXT) n.copy(h = TextEngine.height(n)) else n

    /** Applies f to every selected node. Rapid edits with the same key merge into a single undo step. */
    fun edit(key: String, f: (Node) -> Node) {
        val now = SystemClock.uptimeMillis()
        if (key != lastKey || now - lastTime > 800) pushUndo()
        lastKey = key
        lastTime = now
        nodes = nodes.map { if (it.id in selection) fixText(f(it)) else it }
        scheduleSave()
    }

    // ---------------------------------------------------------------- selection
    fun selectFromCanvas(id: Long) {
        val n = nodeById(id) ?: return
        selection = if (n.groupId != null) nodes.filter { it.groupId == n.groupId }.map { it.id }.toSet() else setOf(id)
    }

    fun selectOnly(id: Long) { selection = setOf(id) }
    fun clearSelection() { selection = emptySet() }

    // ---------------------------------------------------------------- view
    fun onViewSize(s: IntSize) {
        viewSize = s
        if (!fitted && s.width > 0 && s.height > 0) {
            fitted = true
            fit()
        }
    }

    fun setPads(top: Float, bottom: Float) {
        if (kotlin.math.abs(top - topPad) < 1f && kotlin.math.abs(bottom - bottomPad) < 1f) return
        topPad = top
        bottomPad = bottom
        if (!userMoved && viewSize.width > 0 && viewSize.height > 0) fit()
    }

    private fun visTop(): Float = if (topPad > 0f) topPad else 72f * density
    private fun visBottom(): Float =
        viewSize.height - max(if (bottomPad > 0f) bottomPad else 110f * density, panelPad)

    fun fit() {
        val vw = viewSize.width.toFloat()
        val vh = viewSize.height.toFloat()
        if (vw <= 0f || vh <= 0f) return
        userMoved = false
        val top = visTop()
        val bottom = if (bottomPad > 0f) bottomPad else 110f * density
        val availW = vw - 40f * density
        val availH = vh - top - bottom
        val z = min(availW / board.w, availH / board.h).coerceIn(0.1f, 4f)
        zoom = z
        pan = Offset((vw - board.w * z) / 2f, top + (availH - board.h * z) / 2f)
    }

    fun zoomPan(centroid: Offset, zoomChange: Float, panChange: Offset) {
        userMoved = true
        val nz = (zoom * zoomChange).coerceIn(0.1f, 8f)
        val k = nz / zoom
        pan = centroid - (centroid - pan) * k + panChange
        zoom = nz
    }

    fun panBy(d: Offset) {
        userMoved = true
        pan = pan + d
    }

    /** Where the pan must go so the selection is not hidden behind the style card, or null if already visible. */
    fun revealTarget(): Offset? {
        val sel = selectedNodes.filter { it.visible }
        if (sel.isEmpty() || viewSize.height == 0) return null
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        sel.forEach { n ->
            cornersScreen(n).forEach {
                minX = min(minX, it.x); minY = min(minY, it.y)
                maxX = max(maxX, it.x); maxY = max(maxY, it.y)
            }
        }
        val m = 14f * density
        val top = visTop() + m
        val bottom = viewSize.height - max(bottomPad, panelPad) - m
        var dy = 0f
        if (maxY > bottom) dy = bottom - maxY
        if (minY + dy < top) dy = top - minY
        var dx = 0f
        val right = viewSize.width - m
        if (maxX > right) dx = right - maxX
        if (minX + dx < m) dx = m - minX
        return if (abs(dx) < 1f && abs(dy) < 1f) null else pan + Offset(dx, dy)
    }

    fun toWorld(p: Offset): Offset = (p - pan) / zoom
    fun toScreen(p: Offset): Offset = p * zoom + pan

    private fun viewCenterWorld(): Offset {
        val cy = (visTop() + visBottom()) / 2f
        val c = toWorld(Offset(viewSize.width / 2f, cy))
        return Offset(c.x.coerceIn(0f, board.w), c.y.coerceIn(0f, board.h))
    }

    // ---------------------------------------------------------------- adding
    private val palette = listOf(0xFF00BEAC, 0xFFEC4899, 0xFFF97316, 0xFF22C55E, 0xFF06B6D4, 0xFF3B82F6)
        .map { it.toInt() }

    private fun nextName(base: String) = "$base ${nodes.count { it.name.startsWith(base) } + 1}"

    private fun place(n: Node) {
        nodes = nodes + n
        selection = setOf(n.id)
        scheduleSave()
    }

    fun addShape(kind: Kind, w: Float, h: Float, corner: Float, name: String) {
        discrete()
        val c = viewCenterWorld()
        place(
            Node(
                id = nextId++, kind = kind, name = nextName(name),
                x = c.x - w / 2f, y = c.y - h / 2f, w = w, h = h, corner = corner,
                fill = Fill(color = palette[nodes.size % palette.size]),
            ),
        )
    }

    fun addText() {
        discrete()
        val c = viewCenterWorld()
        var n = Node(
            id = nextId++, kind = Kind.TEXT, name = nextName("Text"),
            x = c.x - 120f, y = c.y - 20f, w = 240f, h = 40f,
            text = "Double tap to edit", fontSize = 32f,
            fill = Fill(color = 0xFF111827.toInt()),
        )
        n = n.copy(h = TextEngine.height(n))
        place(n)
    }

    fun addIcon(e: IconEntry) {
        discrete()
        val c = viewCenterWorld()
        place(
            Node(
                id = nextId++, kind = Kind.ICON, name = e.name,
                x = c.x - 48f, y = c.y - 48f, w = 96f, h = 96f,
                iconD = e.d, iconW = e.w, iconH = e.h,
                fill = Fill(color = palette[nodes.size % palette.size]),
            ),
        )
    }

    fun setText(id: Long, text: String) {
        discrete()
        nodes = nodes.map { if (it.id == id) fixText(it.copy(text = text)) else it }
        scheduleSave()
    }

    // ---------------------------------------------------------------- arrange
    fun deleteSelection() {
        if (selection.isEmpty()) return
        discrete()
        nodes = nodes.filter { it.id !in selection }
        selection = emptySet()
        scheduleSave()
    }

    fun duplicateSelection() {
        if (selection.isEmpty()) return
        discrete()
        val groupMap = HashMap<Long, Long>()
        val copies = selectedNodes.map { n ->
            val g = n.groupId?.let { old -> groupMap.getOrPut(old) { nextGroup++ } }
            n.copy(id = nextId++, x = n.x + 24f, y = n.y + 24f, name = n.name + " copy", groupId = g)
        }
        nodes = nodes + copies
        selection = copies.map { it.id }.toSet()
        scheduleSave()
    }

    fun bringToFront() {
        discrete()
        nodes = nodes.filter { it.id !in selection } + nodes.filter { it.id in selection }
        scheduleSave()
    }

    fun sendToBack() {
        discrete()
        nodes = nodes.filter { it.id in selection } + nodes.filter { it.id !in selection }
        scheduleSave()
    }

    fun moveForward() {
        discrete()
        val l = nodes.toMutableList()
        for (i in l.size - 2 downTo 0) {
            if (l[i].id in selection && l[i + 1].id !in selection) { val t = l[i]; l[i] = l[i + 1]; l[i + 1] = t }
        }
        nodes = l
        scheduleSave()
    }

    fun moveBackward() {
        discrete()
        val l = nodes.toMutableList()
        for (i in 1 until l.size) {
            if (l[i].id in selection && l[i - 1].id !in selection) { val t = l[i]; l[i] = l[i - 1]; l[i - 1] = t }
        }
        nodes = l
        scheduleSave()
    }

    /** Moves layer [id] to the z-position currently held by [targetId]. */
    fun moveLayerTo(id: Long, targetId: Long) {
        if (id == targetId) return
        val l = nodes.toMutableList()
        val from = l.indexOfFirst { it.id == id }
        val to = l.indexOfFirst { it.id == targetId }
        if (from < 0 || to < 0) return
        discrete()
        val n = l.removeAt(from)
        l.add(to, n)
        nodes = l
        scheduleSave()
    }

    fun centerSelection(horizontal: Boolean) {
        val sel = selectedNodes
        if (sel.isEmpty()) return
        discrete()
        val minX = sel.minOf { it.x }
        val maxX = sel.maxOf { it.x + it.w }
        val minY = sel.minOf { it.y }
        val maxY = sel.maxOf { it.y + it.h }
        val dx = if (horizontal) board.w / 2f - (minX + maxX) / 2f else 0f
        val dy = if (!horizontal) board.h / 2f - (minY + maxY) / 2f else 0f
        nodes = nodes.map { if (it.id in selection) it.copy(x = it.x + dx, y = it.y + dy) else it }
        scheduleSave()
    }

    fun rename(id: Long, name: String) {
        discrete()
        nodes = nodes.map { if (it.id == id) it.copy(name = name.ifBlank { it.name }) else it }
        scheduleSave()
    }

    fun toggleVisible(ids: List<Long>) {
        discrete()
        val allVisible = nodes.filter { it.id in ids }.all { it.visible }
        nodes = nodes.map { if (it.id in ids) it.copy(visible = !allVisible) else it }
        scheduleSave()
    }

    fun toggleLocked(ids: List<Long>) {
        discrete()
        val allLocked = nodes.filter { it.id in ids }.all { it.locked }
        nodes = nodes.map { if (it.id in ids) it.copy(locked = !allLocked) else it }
        scheduleSave()
    }

    // ---------------------------------------------------------------- grouping
    fun startGroupPick() {
        groupPick = true
        pickSet = selection
        toast("Tap items to add them to the group")
    }

    fun togglePick(id: Long) {
        pickSet = if (id in pickSet) pickSet - id else pickSet + id
    }

    fun cancelPick() {
        groupPick = false
        pickSet = emptySet()
    }

    fun commitGroup() {
        if (pickSet.size < 2) {
            toast("Pick at least 2 items")
            return
        }
        discrete()
        val gid = nextGroup++
        val picked = pickSet
        val members = nodes.filter { it.id in picked }.map { it.copy(groupId = gid) }
        val topIndex = nodes.indexOfLast { it.id in picked }
        val before = nodes.take(topIndex + 1).filter { it.id !in picked }
        val after = nodes.drop(topIndex + 1)
        nodes = before + members + after
        selection = picked
        cancelPick()
        scheduleSave()
    }

    fun ungroup() {
        val gids = selectedNodes.mapNotNull { it.groupId }.toSet()
        if (gids.isEmpty()) return
        discrete()
        nodes = nodes.map { if (it.groupId in gids) it.copy(groupId = null) else it }
        scheduleSave()
    }

    // ---------------------------------------------------------------- board
    fun setBoardSize(w: Float, h: Float) {
        discrete()
        board = board.copy(w = w, h = h)
        fit()
        scheduleSave()
    }

    fun setBoardColor(c: Int) {
        val now = SystemClock.uptimeMillis()
        if (lastKey != "board.color" || now - lastTime > 800) pushUndo()
        lastKey = "board.color"
        lastTime = now
        board = board.copy(color = c)
        scheduleSave()
    }

    // ---------------------------------------------------------------- fonts
    fun importFont(uri: Uri): String? {
        val name = Fonts.importFont(getApplication<Application>(), uri)
        fonts = Fonts.listImported()
        if (name == null) {
            toast("That file is not a usable font")
            return null
        }
        return "file:$name"
    }

    // ---------------------------------------------------------------- gestures
    fun beginTransform() {
        discrete()
        interacting = true
        dragStart = selectedNodes.filter { !it.locked }.associateBy { it.id }
        dragRaw = Offset.Zero
        guides = emptyList()
    }

    fun endTransform() {
        interacting = false
        guides = emptyList()
        dragStart = emptyMap()
        scheduleSave()
    }

    private fun boundsOf(n: Node): Bounds {
        val c = Offset(n.x + n.w / 2f, n.y + n.h / 2f)
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (sx in floatArrayOf(-1f, 1f)) for (sy in floatArrayOf(-1f, 1f)) {
            val p = c + rotPt(sx * n.w / 2f, sy * n.h / 2f, n.rotation)
            minX = min(minX, p.x); minY = min(minY, p.y)
            maxX = max(maxX, p.x); maxY = max(maxY, p.y)
        }
        return Bounds(minX, minY, maxX, maxY)
    }

    /** Moves the selection by a world-space delta, snapping to other items / the artboard and publishing guides. */
    fun moveSelection(dx: Float, dy: Float) {
        val start = dragStart
        if (start.isEmpty()) return
        dragRaw += Offset(dx, dy)
        var snapX = 0f
        var snapY = 0f
        var newGuides: List<Guide> = emptyList()

        if (snapEnabled) {
            val boxes = start.values.map { boundsOf(it) }
            val l0 = boxes.minOf { it.l } + dragRaw.x
            val r0 = boxes.maxOf { it.r } + dragRaw.x
            val t0 = boxes.minOf { it.t } + dragRaw.y
            val b0 = boxes.maxOf { it.b } + dragRaw.y
            val sel = Bounds(l0, t0, r0, b0)

            val xT = ArrayList<SnapTarget>()
            val yT = ArrayList<SnapTarget>()
            val boardBox = Bounds(0f, 0f, board.w, board.h)
            for (v in floatArrayOf(0f, board.w / 2f, board.w)) xT.add(SnapTarget(v, boardBox))
            for (v in floatArrayOf(0f, board.h / 2f, board.h)) yT.add(SnapTarget(v, boardBox))
            for (n in nodes) {
                if (n.id in selection || !n.visible) continue
                val b = boundsOf(n)
                xT.add(SnapTarget(b.l, b)); xT.add(SnapTarget(b.cx, b)); xT.add(SnapTarget(b.r, b))
                yT.add(SnapTarget(b.t, b)); yT.add(SnapTarget(b.cy, b)); yT.add(SnapTarget(b.b, b))
            }

            val thr = 7f * density / zoom
            val ax = floatArrayOf(sel.l, sel.cx, sel.r)
            val ay = floatArrayOf(sel.t, sel.cy, sel.b)
            var bestX = Float.MAX_VALUE
            for (t in xT) for (a in ax) {
                val d = t.pos - a
                if (abs(d) <= thr && abs(d) < abs(bestX)) bestX = d
            }
            var bestY = Float.MAX_VALUE
            for (t in yT) for (a in ay) {
                val d = t.pos - a
                if (abs(d) <= thr && abs(d) < abs(bestY)) bestY = d
            }
            if (bestX != Float.MAX_VALUE) snapX = bestX
            if (bestY != Float.MAX_VALUE) snapY = bestY

            // build guides for everything that now lines up
            val fin = Bounds(sel.l + snapX, sel.t + snapY, sel.r + snapX, sel.b + snapY)
            val eps = 1f * density / zoom
            val out = ArrayList<Guide>()
            fun add(vertical: Boolean, pos: Float, from: Float, to: Float) {
                val i = out.indexOfFirst { it.vertical == vertical && abs(it.pos - pos) < 0.01f }
                if (i >= 0) {
                    val o = out[i]
                    out[i] = Guide(vertical, pos, min(o.from, from), max(o.to, to))
                } else out.add(Guide(vertical, pos, from, to))
            }
            val fx = floatArrayOf(fin.l, fin.cx, fin.r)
            val fy = floatArrayOf(fin.t, fin.cy, fin.b)
            for (t in xT) for (a in fx) if (abs(t.pos - a) <= eps) add(true, t.pos, min(fin.t, t.box.t), max(fin.b, t.box.b))
            for (t in yT) for (a in fy) if (abs(t.pos - a) <= eps) add(false, t.pos, min(fin.l, t.box.l), max(fin.r, t.box.r))
            newGuides = out
        }

        val ox = dragRaw.x + snapX
        val oy = dragRaw.y + snapY
        nodes = nodes.map {
            val st = start[it.id]
            if (st != null) it.copy(x = st.x + ox, y = st.y + oy) else it
        }
        guides = newGuides
    }

    fun replaceNode(n: Node) {
        val fixed = fixText(n)
        nodes = nodes.map { if (it.id == fixed.id) fixed else it }
    }

    fun soleEditable(): Node? {
        if (groupPick) return null
        val sel = selectedNodes
        return if (sel.size == 1 && !sel[0].locked && sel[0].visible) sel[0] else null
    }

    private fun rotPt(x: Float, y: Float, deg: Float): Offset {
        val a = Math.toRadians(deg.toDouble())
        val c = cos(a).toFloat()
        val s = sin(a).toFloat()
        return Offset(x * c - y * s, x * s + y * c)
    }

    fun cornersScreen(n: Node): List<Offset> {
        val c = Offset(n.x + n.w / 2f, n.y + n.h / 2f)
        return listOf(
            Offset(-n.w / 2f, -n.h / 2f), Offset(n.w / 2f, -n.h / 2f),
            Offset(n.w / 2f, n.h / 2f), Offset(-n.w / 2f, n.h / 2f),
        ).map { toScreen(c + rotPt(it.x, it.y, n.rotation)) }
    }

    fun rotateHandleScreen(n: Node): Offset {
        val c = Offset(n.x + n.w / 2f, n.y + n.h / 2f)
        val up = rotPt(0f, -n.h / 2f - 40f * density / zoom, n.rotation)
        return toScreen(c + up)
    }

    private fun containsWorld(n: Node, w: Offset, slop: Float): Boolean {
        val d = w - Offset(n.x + n.w / 2f, n.y + n.h / 2f)
        val l = rotPt(d.x, d.y, -n.rotation)
        return abs(l.x) <= n.w / 2f + slop && abs(l.y) <= n.h / 2f + slop
    }

    fun hitTest(p: Offset, handleR: Float): Hit {
        soleEditable()?.let { n ->
            cornersScreen(n).forEachIndexed { i, c -> if ((c - p).getDistance() <= handleR) return Hit.Corner(i) }
            if ((rotateHandleScreen(n) - p).getDistance() <= handleR) return Hit.Rotate
        }
        val w = toWorld(p)
        for (n in nodes.asReversed()) {
            if (!n.visible || n.locked) continue
            if (containsWorld(n, w, 6f / zoom)) return Hit.OnNode(n.id)
        }
        return Hit.None
    }

    fun resizeCorner(n0: Node, corner: Int, pointerScreen: Offset) {
        val p = toWorld(pointerScreen)
        val sx = if (corner == 0 || corner == 3) -1f else 1f
        val sy = if (corner == 0 || corner == 1) -1f else 1f
        val c0 = Offset(n0.x + n0.w / 2f, n0.y + n0.h / 2f)
        val anchor = c0 + rotPt(-sx * n0.w / 2f, -sy * n0.h / 2f, n0.rotation)
        val d = p - anchor
        val v = rotPt(d.x, d.y, -n0.rotation)
        val minSize = 8f
        var w = max(minSize, sx * v.x)
        var h = max(minSize, sy * v.y)
        var n1 = n0
        when (n0.kind) {
            Kind.TEXT -> {
                val s = w / n0.w
                n1 = n0.copy(w = w, fontSize = (n0.fontSize * s).coerceIn(4f, 600f))
                h = TextEngine.height(n1)
            }
            Kind.ICON -> {
                val s = max(w / n0.w, h / n0.h)
                w = n0.w * s
                h = n0.h * s
            }
            else -> {}
        }
        val c = anchor + rotPt(sx * w / 2f, sy * h / 2f, n0.rotation)
        replaceNode(n1.copy(x = c.x - w / 2f, y = c.y - h / 2f, w = w, h = h))
    }

    fun rotateTo(n0: Node, pointerScreen: Offset) {
        val p = toWorld(pointerScreen)
        val c = Offset(n0.x + n0.w / 2f, n0.y + n0.h / 2f)
        var deg = Math.toDegrees(Math.atan2((p.y - c.y).toDouble(), (p.x - c.x).toDouble())).toFloat() + 90f
        deg = ((deg % 360f) + 360f) % 360f
        val snapped = Math.round(deg / 15f) * 15f
        if (abs(snapped - deg) < 4f) deg = snapped % 360f
        replaceNode(nodeById(n0.id)?.copy(rotation = deg) ?: return)
    }
}
