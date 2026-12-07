package com.rohan.canvara

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import kotlin.math.min

val Display = androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Font(R.font.ab_ryzix))

object Pal {
    val bg = Color(0xFF0D0F14)
    val surface = Color(0xFF171A22)
    val surface2 = Color(0xFF212633)
    val line = Color(0xFF2C3242)
    val text = Color(0xFFE9ECF5)
    val dim = Color(0xFF8D94A8)
    val accent = Color(0xFF00BEAC)
    val accent2 = Color(0xFF63DCD0)
    val danger = Color(0xFFF87171)
    val guide = Color(0xFFFF3D81)
    val mint = Color(0xFFB8F4EE)
    val deep = Color(0xFF006064)
    val grad: Brush = SolidColor(accent)
}

@Composable
fun CanvaraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Pal.accent,
            onPrimary = Pal.bg,
            secondary = Pal.accent2,
            background = Pal.bg,
            surface = Pal.surface,
            onSurface = Pal.text,
            onBackground = Pal.text,
            surfaceVariant = Pal.surface2,
            outline = Pal.line,
        ),
        content = content,
    )
}

object UiPaths {
    const val UNDO = "M9 14L4 9l5-5M4 9h10.5a5.5 5.5 0 0 1 0 11H11"
    const val REDO = "M15 14l5-5-5-5M20 9H9.5a5.5 5.5 0 0 0 0 11H13"
    const val LAYERS = "M12 3l9 5-9 5-9-5 9-5zM3 12.5l9 5 9-5M3 16.5l9 5 9-5"
    const val EXPORT = "M12 15V3M7.5 7.5L12 3l4.5 4.5M5 13v6a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-6"
    const val TRASH = "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v6M14 11v6"
    const val COPY = "M9 9h11v11H9zM5 15H4V4h11v1"
    const val EYE = "M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12zM12 9.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z"
    const val EYE_OFF = EYE + "M4 4l16 16"
    const val LOCK = "M6 11h12v9H6zM8.5 11V8a3.5 3.5 0 0 1 7 0v3"
    const val UNLOCK = "M6 11h12v9H6zM8.5 11V8a3.5 3.5 0 0 1 6.8-1.2"
    const val PLUS = "M12 5v14M5 12h14"
    const val TEXT = "M5 6V4h14v2M12 4v16M9 20h6"
    const val GROUP = "M4 4h10v10H4zM10 10h10v10H10z"
    const val STAR = "M12 3l2.7 5.6 6.1.8-4.4 4.3 1 6.1L12 16.9 6.6 19.8l1-6.1L3.2 9.4l6.1-.8z"
    const val GRIP = "M9 6h.01M15 6h.01M9 12h.01M15 12h.01M9 18h.01M15 18h.01"
    const val CLOSE = "M6 6l12 12M18 6L6 18"
    const val CHECK = "M5 12.5l4.5 4.5L19 7.5"
    const val CHEVRON_DOWN = "M6 9l6 6 6-6"
    const val CHEVRON_UP = "M6 15l6-6 6 6"
    const val FIT = "M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5"
    const val SEARCH = "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14zM20 20l-4-4"
    const val FRONT = "M12 4v12M7 9l5-5 5 5M5 20h14"
    const val BACK = "M12 20V8M7 15l5 5 5-5M5 4h14"
    const val UP = "M12 19V5M6 11l6-6 6 6"
    const val DOWN = "M12 5v14M6 13l6 6 6-6"
    const val ALIGN_H = "M12 3v18M7 8h10v8H7z"
    const val ALIGN_V = "M3 12h18M8 7v10h8V7z"
    const val RENAME = "M4 20h4L19 9l-4-4L4 16zM13 7l4 4"
    const val UNGROUP = "M4 4h7v7H4zM13 13h7v7h-7z"
    const val FILL_DROP = "M12 3C9 7.5 6 10.5 6 14.5a6 6 0 0 0 12 0C18 10.5 15 7.5 12 3z"
    const val OUTLINE_SQ = "M6 4h12a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z"
    const val SHADOW = "M4 4h11v11H4zM9 19h11V9"
    const val HEX = "M12 3l8 4.5v9L12 21l-8-4.5v-9z"
    const val SCALE = "M14 4h6v6M10 20H4v-6M20 4l-7 7M4 20l7-7"

    /** Phosphor "shapes" (bold), 256 grid, MIT (c) Phosphor Icons. */
    const val PH_SHAPES =
        "M71.49 60.55a12 12 0 0 0-23 0l-36 120A12 12 0 0 0 24 196h72a12 12 0 0 0 11.49-15.45ZM40.13 172L60 105.76L79.87 172Z" +
            "M212 74a54 54 0 1 0-54 54a54.06 54.06 0 0 0 54-54m-84 0a30 30 0 1 1 30 30a30 30 0 0 1-30-30" +
            "m96 70h-88a12 12 0 0 0-12 12v52a12 12 0 0 0 12 12h88a12 12 0 0 0 12-12v-52a12 12 0 0 0-12-12m-12 52h-64v-28h64Z"
}

@Composable
fun UiIcon(d: String, tint: Color, sz: Dp = 22.dp, modifier: Modifier = Modifier, stroke: Float = 2f) {
    val path = remember(d) { PathCache.get(d).asComposePath() }
    Canvas(modifier.size(sz)) {
        val s = this.size.minDimension / 24f
        withTransform({ scale(s, s, pivot = Offset.Zero) }) {
            drawPath(path, tint, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun FilledIcon(d: String, vb: Float, tint: Color, sz: Dp = 22.dp, modifier: Modifier = Modifier) {
    val path = remember(d) { PathCache.get(d).asComposePath() }
    Canvas(modifier.size(sz)) {
        val s = this.size.minDimension / vb
        withTransform({ scale(s, s, pivot = Offset.Zero) }) {
            drawPath(path, tint)
        }
    }
}

@Composable
fun IconThumb(e: IconEntry, tint: Color, modifier: Modifier = Modifier) {
    val path = remember(e) { PathCache.get(e.d).asComposePath() }
    Canvas(modifier) {
        val s = min(size.width / e.w, size.height / e.h)
        val tx = (size.width - e.w * s) / 2f
        val ty = (size.height - e.h * s) / 2f
        withTransform({
            translate(tx, ty)
            scale(s, s, pivot = Offset.Zero)
        }) {
            drawPath(path, tint)
        }
    }
}

object IconPacks {
    private val cache = HashMap<String, List<IconEntry>>()

    private val BASIC = listOf(
        IconEntry("heart", "basic", 24f, 24f, "M12 21C12 21 3 14.6 3 8.7A4.7 4.7 0 0 1 12 6.6 4.7 4.7 0 0 1 21 8.7C21 14.6 12 21 12 21Z"),
        IconEntry("star", "basic", 24f, 24f, "M12 2.5l2.9 6.2 6.8.8-5 4.7 1.3 6.7L12 17.5l-6 3.4 1.3-6.7-5-4.7 6.8-.8z"),
        IconEntry("circle", "basic", 24f, 24f, "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z"),
        IconEntry("ring", "basic", 24f, 24f, "M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7a5 5 0 1 1 0 10 5 5 0 0 1 0-10z"),
        IconEntry("plus", "basic", 24f, 24f, "M10 3h4v7h7v4h-7v7h-4v-7H3v-4h7z"),
        IconEntry("check", "basic", 24f, 24f, "M9 16.2 4.8 12l-1.4 1.4L9 19 21 7l-1.4-1.4z"),
        IconEntry("close", "basic", 24f, 24f, "M19 6.4 17.6 5 12 10.6 6.4 5 5 6.4 10.6 12 5 17.6 6.4 19 12 13.4 17.6 19 19 17.6 13.4 12z"),
        IconEntry("arrow-right", "basic", 24f, 24f, "M4 11h12.2l-5.6-5.6L12 4l8 8-8 8-1.4-1.4 5.6-5.6H4z"),
        IconEntry("bolt", "basic", 24f, 24f, "M13 2 4 14h6l-1 8 9-12h-6z"),
        IconEntry("home", "basic", 24f, 24f, "M12 3 2 12h3v8h5v-5h4v5h5v-8h3z"),
        IconEntry("bubble", "basic", 24f, 24f, "M5 4h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H10l-5 4v-4H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z"),
        IconEntry("moon", "basic", 24f, 24f, "M20 14.5A8.5 8.5 0 0 1 9.5 4 8.5 8.5 0 1 0 20 14.5z"),
        IconEntry("drop", "basic", 24f, 24f, "M12 2.5C9 7 6 10 6 14a6 6 0 0 0 12 0c0-4-3-7-6-11.5z"),
        IconEntry("diamond", "basic", 24f, 24f, "M12 2l8 10-8 10-8-10z"),
        IconEntry("shapes (phosphor)", "basic", 256f, 256f, UiPaths.PH_SHAPES),
    )

    fun load(ctx: Context, pack: String): List<IconEntry> = synchronized(cache) {
        cache.getOrPut(pack) { read(ctx, pack) }
    }

    private fun read(ctx: Context, pack: String): List<IconEntry> {
        if (pack == "basic") return BASIC
        val file = if (pack == "phosphor") "icons/phosphor.json" else "icons/fontawesome.json"
        return try {
            val txt = ctx.assets.open(file).bufferedReader().use { it.readText() }
            val arr = JSONArray(txt)
            List(arr.length()) { i ->
                val a = arr.getJSONArray(i)
                IconEntry(a.getString(0), a.getString(1), a.getDouble(2).toFloat(), a.getDouble(3).toFloat(), a.getString(4))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
