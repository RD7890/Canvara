package com.rohan.canvara

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.lerp as lerpOffset
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

private fun easeOutBack(t: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val x = t - 1f
    return 1f + c3 * x * x * x + c1 * x * x
}

private fun easeOutCubic(t: Float): Float {
    val x = 1f - t
    return 1f - x * x * x
}

/**
 * Animated launch screen: four shapes fly in and snap together with a springy overshoot, the name
 * rises in letter by letter, then an iris opens from the centre to reveal the editor.
 */
@Composable
fun SplashOverlay(onDone: () -> Unit) {
    val enter = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    val inf = rememberInfiniteTransition(label = "splashSway")
    val sway by inf.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)), RepeatMode.Reverse),
        label = "sway",
    )

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { enter.animateTo(1f, tween(1100, easing = LinearEasing)) }
            launch {
                delay(520)
                title.animateTo(1f, tween(900, easing = LinearEasing))
            }
        }
        delay(380)
        exit.animateTo(1f, tween(720, easing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)))
        onDone()
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val e = exit.value
                if (e > 0f) {
                    val maxR = hypot(size.width, size.height) / 2f * 1.05f
                    drawCircle(
                        Color.Black,
                        radius = maxR * e,
                        center = Offset(size.width / 2f, size.height / 2f),
                        blendMode = BlendMode.Clear,
                    )
                }
            }
            .background(Pal.bg)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.graphicsLayer {
                val s = 1f + 0.14f * exit.value
                scaleX = s
                scaleY = s
                alpha = 1f - exit.value
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.size(210.dp)) { drawLogo(enter.value, sway) }
            Spacer(Modifier.height(18.dp))
            Row {
                "Canvara".forEachIndexed { i, ch ->
                    Text(
                        ch.toString(),
                        color = if (i >= 4) Pal.accent else Pal.text,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.graphicsLayer {
                            val q = easeOutCubic(((title.value - i * 0.07f) / 0.5f).coerceIn(0f, 1f))
                            alpha = q
                            translationY = (1f - q) * 28.dp.toPx()
                        },
                    )
                }
            }
            Text(
                "DESIGN ANYWHERE",
                color = Pal.dim,
                fontSize = 12.sp,
                letterSpacing = 3.sp,
                modifier = Modifier
                    .height(24.dp)
                    .graphicsLayer { alpha = ((title.value - 0.6f) / 0.4f).coerceIn(0f, 1f) },
            )
        }
    }
}

private fun DrawScope.drawLogo(enter: Float, sway: Float) {
    val u = size.minDimension / 6f
    val c = center
    fun prog(i: Int) = ((enter - i * 0.12f) / 0.64f).coerceIn(0f, 1f)

    rotate(sway * 3f, pivot = c) {
        // circle
        val p0 = prog(0)
        val e0 = easeOutBack(p0)
        val pos0 = lerpOffset(Offset(-5.5f * u, -4f * u), Offset(-0.55f * u, -0.45f * u), e0) + c
        drawCircle(Pal.accent.copy(alpha = p0), 1.35f * u * e0.coerceAtLeast(0f), pos0)

        // rounded square
        val p1 = prog(1)
        val e1 = easeOutBack(p1)
        val pos1 = lerpOffset(Offset(5.5f * u, -2.5f * u), Offset(0.7f * u, 0.1f * u), e1) + c
        val side = 2.2f * u * e1.coerceAtLeast(0f)
        rotate(lerp(-140f, 14f, e1), pivot = pos1) {
            drawRoundRect(
                Pal.accent2.copy(alpha = p1 * 0.92f),
                topLeft = pos1 - Offset(side / 2f, side / 2f),
                size = Size(side, side),
                cornerRadius = CornerRadius(side * 0.28f),
            )
        }

        // triangle
        val p2 = prog(2)
        val e2 = easeOutBack(p2)
        val pos2 = lerpOffset(Offset(-2f * u, 6f * u), Offset(-0.15f * u, 1.25f * u), e2) + c
        val tri = 2.1f * u * e2.coerceAtLeast(0f)
        rotate(lerp(160f, -6f, e2), pivot = pos2) {
            val path = Path().apply {
                moveTo(pos2.x, pos2.y - tri * 0.55f)
                lineTo(pos2.x + tri * 0.6f, pos2.y + tri * 0.45f)
                lineTo(pos2.x - tri * 0.6f, pos2.y + tri * 0.45f)
                close()
            }
            drawPath(path, Pal.mint.copy(alpha = p2 * 0.95f))
        }

        // spark
        val p3 = prog(3)
        val e3 = easeOutBack(p3)
        val pos3 = lerpOffset(Offset(5f * u, -5.5f * u), Offset(1.55f * u, -1.2f * u), e3) + c
        drawCircle(Pal.text.copy(alpha = p3), 0.3f * u * e3.coerceAtLeast(0f), pos3)
    }
}
