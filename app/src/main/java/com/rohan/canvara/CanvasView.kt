package com.rohan.canvara

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

@Composable
fun CanvasView(vm: EditorViewModel, modifier: Modifier = Modifier) {
    vm.density = LocalDensity.current.density
    Box(
        modifier
            .onSizeChanged { vm.onViewSize(it) }
            .pointerInput(Unit) { canvasGestures(vm) },
    ) {
        Canvas(Modifier.fillMaxSize()) { drawEditor(vm) }
    }
}

private suspend fun PointerInputScope.canvasGestures(vm: EditorViewModel) {
    val slop = viewConfiguration.touchSlop
    val handleR = 24.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val hit = vm.hitTest(down.position, handleR)
        val base: Node? = vm.soleEditable()
        var moved = false
        var multi = false
        var accum = Offset.Zero
        var selectedOnStart = false
        do {
            val event = awaitPointerEvent()
            val pressedCount = event.changes.count { it.pressed }
            if (pressedCount >= 2) {
                multi = true
                moved = true
                vm.zoomPan(event.calculateCentroid(), event.calculateZoom(), event.calculatePan())
                event.changes.forEach { it.consume() }
            } else if (!multi) {
                val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                if (ch.pressed) {
                    accum += ch.positionChange()
                    var delta = ch.positionChange()
                    if (!moved && accum.getDistance() > slop) {
                        moved = true
                        delta = accum
                        when (hit) {
                            is Hit.OnNode -> if (!vm.groupPick) {
                                if (hit.id !in vm.selection) vm.selectFromCanvas(hit.id)
                                vm.beginTransform()
                                selectedOnStart = true
                            }
                            is Hit.Corner, Hit.Rotate -> if (base != null) vm.beginTransform()
                            else -> {}
                        }
                    }
                    if (moved) {
                        when (hit) {
                            is Hit.OnNode -> {
                                if (!vm.groupPick && selectedOnStart) {
                                    vm.moveSelection(delta.x / vm.zoom, delta.y / vm.zoom)
                                } else {
                                    vm.panBy(delta)
                                }
                            }
                            is Hit.Corner -> {
                                if (base != null) vm.resizeCorner(base, hit.idx, ch.position) else vm.panBy(delta)
                            }
                            Hit.Rotate -> {
                                if (base != null) vm.rotateTo(base, ch.position) else vm.panBy(delta)
                            }
                            Hit.None -> {
                                vm.panBy(delta)
                            }
                        }
                        ch.consume()
                    }
                }
            }
        } while (event.changes.any { it.pressed })

        if (!moved) handleTap(vm, hit, down.position) else if (selectedOnStart || hit is Hit.Corner || hit == Hit.Rotate) vm.endTransform()
    }
}

private fun handleTap(vm: EditorViewModel, hit: Hit, pos: Offset) {
    val now = SystemClock.uptimeMillis()
    val dbl = now - vm.lastTapTime < 320L && (pos - vm.lastTapPos).getDistance() < 48f
    vm.lastTapTime = if (dbl) 0L else now
    vm.lastTapPos = pos
    when (hit) {
        is Hit.OnNode -> when {
            vm.groupPick -> vm.togglePick(hit.id)
            dbl -> {
                vm.selectOnly(hit.id)
                if (vm.nodeById(hit.id)?.kind == Kind.TEXT) vm.editTextId = hit.id
            }
            else -> vm.selectFromCanvas(hit.id)
        }
        Hit.None -> if (!vm.groupPick) vm.clearSelection()
        else -> {}
    }
}

private fun DrawScope.drawEditor(vm: EditorViewModel) {
    drawRect(Pal.bg)
    val z = vm.zoom
    val pan = vm.pan
    val b = vm.board
    val topLeft = pan
    val boardSize = Size(b.w * z, b.h * z)
    drawRect(Color.Black.copy(alpha = 0.35f), topLeft + Offset(0f, 6.dp.toPx()), boardSize)
    drawRect(Color.White, topLeft, boardSize)
    drawIntoCanvas { c ->
        val nc = c.nativeCanvas
        nc.save()
        nc.translate(pan.x, pan.y)
        nc.scale(z, z)
        nc.clipRect(0f, 0f, b.w, b.h)
        nc.drawColor(b.color)
        vm.nodes.forEach { Renderer.draw(nc, it) }
        nc.restore()
    }
    drawRect(Pal.line, topLeft, boardSize, style = Stroke(1.dp.toPx()))
    drawSelection(vm)
    drawGuides(vm)
}

private fun quad(vm: EditorViewModel, n: Node): Path {
    val c = vm.cornersScreen(n)
    return Path().apply {
        moveTo(c[0].x, c[0].y)
        lineTo(c[1].x, c[1].y)
        lineTo(c[2].x, c[2].y)
        lineTo(c[3].x, c[3].y)
        close()
    }
}

private fun DrawScope.drawSelection(vm: EditorViewModel) {
    val accent = Pal.accent
    val thin = Stroke(1.5.dp.toPx())
    if (vm.groupPick) {
        vm.nodes.filter { it.id in vm.pickSet }.forEach {
            drawPath(quad(vm, it), Pal.accent2, style = Stroke(2.5.dp.toPx()))
        }
        return
    }
    val sel = vm.selectedNodes
    if (sel.isEmpty()) return
    val single = vm.soleEditable()
    if (single != null) {
        drawPath(quad(vm, single), accent, style = thin)
        val corners = vm.cornersScreen(single)
        val topMid = (corners[0] + corners[1]) / 2f
        val rot = vm.rotateHandleScreen(single)
        drawLine(accent, topMid, rot, strokeWidth = 1.5.dp.toPx())
        drawCircle(Color.White, 9.dp.toPx(), rot)
        drawCircle(accent, 9.dp.toPx(), rot, style = Stroke(2.dp.toPx()))
        corners.forEach {
            drawCircle(Color.White, 8.dp.toPx(), it)
            drawCircle(accent, 8.dp.toPx(), it, style = Stroke(2.dp.toPx()))
        }
        return
    }
    val dash = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    sel.forEach { n ->
        drawPath(quad(vm, n), accent.copy(alpha = 0.7f), style = thin)
        vm.cornersScreen(n).forEach {
            minX = minOf(minX, it.x); minY = minOf(minY, it.y)
            maxX = maxOf(maxX, it.x); maxY = maxOf(maxY, it.y)
        }
    }
    if (sel.size > 1) {
        val pad = 6.dp.toPx()
        drawRect(
            accent,
            Offset(minX - pad, minY - pad),
            Size(maxX - minX + pad * 2, maxY - minY + pad * 2),
            style = dash,
        )
    }
}

private fun DrawScope.drawGuides(vm: EditorViewModel) {
    val g = vm.guides
    if (g.isEmpty()) return
    val sw = 1.3.dp.toPx()
    val r = 3.5.dp.toPx()
    fun cross(c: Offset) {
        drawLine(Pal.guide, c + Offset(-r, -r), c + Offset(r, r), sw)
        drawLine(Pal.guide, c + Offset(-r, r), c + Offset(r, -r), sw)
    }
    g.forEach { gd ->
        val a = if (gd.vertical) vm.toScreen(Offset(gd.pos, gd.from)) else vm.toScreen(Offset(gd.from, gd.pos))
        val b = if (gd.vertical) vm.toScreen(Offset(gd.pos, gd.to)) else vm.toScreen(Offset(gd.to, gd.pos))
        drawLine(Pal.guide, a, b, sw)
        cross(a)
        cross(b)
    }
}
