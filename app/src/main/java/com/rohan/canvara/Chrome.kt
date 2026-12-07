package com.rohan.canvara

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ------------------------------------------------------------------ top island

/** Floating pill at the top: undo / redo, canvas size, fit and the export key. */
@Composable
fun TopIsland(vm: EditorViewModel, onBoard: () -> Unit, onExport: () -> Unit) {
    val shape = RoundedCornerShape(30.dp)
    Row(
        Modifier
            .shadow(12.dp, shape)
            .clip(shape)
            .background(Pal.surface.copy(alpha = 0.95f))
            .border(1.dp, Pal.line, shape)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBtn(UiPaths.UNDO, { vm.undo() }, enabled = vm.canUndo, box = 38.dp)
        IconBtn(UiPaths.REDO, { vm.redo() }, enabled = vm.canRedo, box = 38.dp)
        Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(20.dp).background(Pal.line))
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .clickable { onBoard() }
                .padding(horizontal = 10.dp, vertical = 8.dp),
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
        IconBtn(UiPaths.FIT, { vm.fit() }, box = 38.dp)
        Box(Modifier.width(4.dp))
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Pal.accent)
                .clickable(onClick = onExport),
            contentAlignment = Alignment.Center,
        ) { UiIcon(UiPaths.EXPORT, Pal.bg, 20.dp, stroke = 2.4f) }
    }
}

// ------------------------------------------------------------------ empty hint

@Composable
fun EmptyHint(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "hint")
    val bob by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob",
    )
    Column(modifier.padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Start designing", color = Pal.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Tap the + at the bottom right to add a shape, text or an icon. Pinch to zoom, drag empty space to pan.",
            color = Pal.dim,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        UiIcon(
            UiPaths.CHEVRON_DOWN,
            Pal.accent,
            30.dp,
            Modifier.padding(top = 14.dp).graphicsLayer { translationY = bob * 10.dp.toPx() },
            stroke = 2.6f,
        )
    }
}

// ------------------------------------------------------------------ style pill

@Composable
fun StylePill(color: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier
            .shadow(10.dp, shape)
            .clip(shape)
            .background(Pal.surface)
            .border(1.dp, Pal.line, shape)
            .clickable(onClick = onClick)
            .padding(start = 9.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.White)
                .background(Color(color))
                .border(1.dp, Pal.line, CircleShape),
        )
        Text("Style", color = Pal.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
        UiIcon(UiPaths.CHEVRON_UP, Pal.dim, 16.dp, Modifier.padding(start = 4.dp))
    }
}

// ------------------------------------------------------------------ orbit dial

class OrbitSpec(
    val label: String,
    val icon: @Composable (Color) -> Unit,
    val active: Boolean,
    val onClick: () -> Unit,
    val onLongPress: (() -> Unit)? = null,
)

/**
 * Thumb-corner tool dial. One squircle key that blooms into a quarter-circle arc of round tools.
 * Place it in a Box with Alignment.BottomEnd; it reserves a 250dp square and passes touches through when closed.
 */
@Composable
fun OrbitDial(
    expanded: Boolean,
    pulse: Boolean,
    items: List<OrbitSpec>,
    onToggle: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p by animateFloatAsState(if (expanded) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 260f), label = "orbit")
    val rot by animateFloatAsState(if (expanded) 135f else 0f, spring(dampingRatio = 0.7f, stiffness = 300f), label = "orbitRot")
    val inf = rememberInfiniteTransition(label = "ring")
    val ring by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "ringP",
    )
    val radius = 142f
    Box(modifier.size(250.dp)) {
        items.forEachIndexed { i, spec ->
            val theta = Math.toRadians(i * 22.5)
            OrbitItem(
                index = i,
                count = items.size,
                expanded = expanded,
                tx = -(sin(theta) * radius).toFloat(),
                ty = -(cos(theta) * radius).toFloat(),
                spec = spec,
                onCollapse = onCollapse,
            )
        }
        val corner = (22f + 10f * p.coerceIn(0f, 1f)).dp
        val shape = RoundedCornerShape(corner)
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .size(64.dp)
                .drawBehind {
                    if (pulse && !expanded) {
                        val rr = size.minDimension / 2f * (1f + 0.7f * ring)
                        drawCircle(Pal.accent.copy(alpha = 0.35f * (1f - ring)), rr)
                    }
                }
                .shadow(14.dp, shape, spotColor = Pal.accent, ambientColor = Pal.accent)
                .clip(shape)
                .background(Pal.accent)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            UiIcon(UiPaths.PLUS, Pal.bg, 30.dp, Modifier.rotate(rot), stroke = 2.6f)
        }
    }
}

@Composable
private fun BoxScope.OrbitItem(
    index: Int,
    count: Int,
    expanded: Boolean,
    tx: Float,
    ty: Float,
    spec: OrbitSpec,
    onCollapse: () -> Unit,
) {
    val prog = remember { Animatable(0f) }
    val dens = LocalDensity.current.density
    val click by rememberUpdatedState(spec.onClick)
    val long by rememberUpdatedState(spec.onLongPress)
    LaunchedEffect(expanded) {
        delay(if (expanded) index * 45L else (count - 1 - index) * 20L)
        prog.animateTo(if (expanded) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 300f))
    }
    val v = prog.value
    if (v <= 0.001f && !expanded) return
    val tint = if (spec.active) Pal.bg else Pal.text
    Column(
        Modifier
            .align(Alignment.BottomEnd)
            .offset { IntOffset(((tx + 2f) * v * dens).roundToInt(), ((ty + 15f) * v * dens).roundToInt()) }
            .graphicsLayer {
                alpha = v.coerceIn(0f, 1f)
                val s = 0.4f + 0.6f * v
                scaleX = s
                scaleY = s
            }
            .width(68.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(50.dp)
                .shadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(if (spec.active) Pal.accent else Pal.surface2)
                .border(1.dp, Pal.line, CircleShape)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            onCollapse()
                            click()
                        },
                        onLongPress = {
                            val l = long
                            if (l != null) {
                                onCollapse()
                                l()
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) { spec.icon(tint) }
        Text(
            spec.label,
            color = Pal.text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Pal.bg.copy(alpha = 0.7f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
