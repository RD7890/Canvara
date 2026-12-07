package com.rohan.canvara

import android.graphics.Path
import android.util.LruCache
import androidx.core.graphics.PathParser
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object PathCache {
    private val cache = LruCache<String, Path>(400)

    fun get(d: String): Path {
        cache.get(d)?.let { return it }
        val p = try {
            PathParser.createPathFromPathData(d)
        } catch (e: Exception) {
            Path()
        }
        val safe: Path = p ?: Path()
        cache.put(d, safe)
        return safe
    }
}

object Geometry {
    fun f(v: Float): String = String.format(Locale.US, "%.2f", v)

    /** Path data (local coordinates 0..w, 0..h) for every node kind except TEXT/ICON glyph transforms. */
    fun nodeD(n: Node): String = when (n.kind) {
        Kind.RECT -> rectD(n.w, n.h, n.corner)
        Kind.ELLIPSE -> ellipseD(n.w, n.h)
        Kind.TRIANGLE -> polygonD(listOf(n.w / 2f to 0f, n.w to n.h, 0f to n.h), n.corner)
        Kind.POLYGON -> polygonD(regular(n.sides.coerceIn(3, 12), n.w, n.h), n.corner)
        Kind.STAR -> polygonD(star(n.sides.coerceIn(3, 12), n.innerRatio, n.w, n.h), n.corner)
        Kind.ICON -> n.iconD
        Kind.TEXT -> rectD(n.w, n.h, 0f)
    }

    /** scale, translateX, translateY that fit the icon into the node box (centered, aspect kept). */
    fun iconFit(n: Node): FloatArray {
        val s = min(n.w / n.iconW, n.h / n.iconH)
        return floatArrayOf(s, (n.w - n.iconW * s) / 2f, (n.h - n.iconH * s) / 2f)
    }

    fun rectD(w: Float, h: Float, corner: Float): String {
        val r = min(corner, min(w, h) / 2f)
        if (r <= 0.01f) return "M0,0H${f(w)}V${f(h)}H0Z"
        return "M${f(r)},0H${f(w - r)}A${f(r)},${f(r)} 0 0 1 ${f(w)},${f(r)}" +
            "V${f(h - r)}A${f(r)},${f(r)} 0 0 1 ${f(w - r)},${f(h)}" +
            "H${f(r)}A${f(r)},${f(r)} 0 0 1 0,${f(h - r)}" +
            "V${f(r)}A${f(r)},${f(r)} 0 0 1 ${f(r)},0Z"
    }

    fun ellipseD(w: Float, h: Float): String {
        val rx = w / 2f
        val ry = h / 2f
        return "M0,${f(ry)}A${f(rx)},${f(ry)} 0 1 0 ${f(w)},${f(ry)}A${f(rx)},${f(ry)} 0 1 0 0,${f(ry)}Z"
    }

    fun regular(n: Int, w: Float, h: Float): List<Pair<Float, Float>> =
        List(n) { i ->
            val a = -PI / 2.0 + 2.0 * PI * i / n
            (w / 2f + (w / 2f) * cos(a).toFloat()) to (h / 2f + (h / 2f) * sin(a).toFloat())
        }

    fun star(points: Int, inner: Float, w: Float, h: Float): List<Pair<Float, Float>> =
        List(points * 2) { i ->
            val a = -PI / 2.0 + PI * i / points
            val r = if (i % 2 == 0) 1f else inner.coerceIn(0.1f, 0.95f)
            (w / 2f + (w / 2f) * r * cos(a).toFloat()) to (h / 2f + (h / 2f) * r * sin(a).toFloat())
        }

    /** Closed polygon with quadratic-rounded corners. r = 0 gives sharp corners. */
    fun polygonD(pts: List<Pair<Float, Float>>, r: Float): String {
        val n = pts.size
        val sb = StringBuilder()
        if (r <= 0.01f) {
            pts.forEachIndexed { i, p ->
                sb.append(if (i == 0) "M" else "L").append(f(p.first)).append(',').append(f(p.second))
            }
            return sb.append('Z').toString()
        }
        for (i in 0 until n) {
            val v = pts[i]
            val p = pts[(i + n - 1) % n]
            val q = pts[(i + 1) % n]
            val d1 = hypot(v.first - p.first, v.second - p.second)
            val d2 = hypot(q.first - v.first, q.second - v.second)
            if (d1 < 0.001f || d2 < 0.001f) continue
            val t = min(r, min(d1, d2) / 2f)
            val sx = v.first + (p.first - v.first) / d1 * t
            val sy = v.second + (p.second - v.second) / d1 * t
            val ex = v.first + (q.first - v.first) / d2 * t
            val ey = v.second + (q.second - v.second) / d2 * t
            sb.append(if (sb.isEmpty()) "M" else "L").append(f(sx)).append(',').append(f(sy))
            sb.append("Q").append(f(v.first)).append(',').append(f(v.second)).append(' ')
                .append(f(ex)).append(',').append(f(ey))
        }
        return sb.append('Z').toString()
    }

    fun maxCorner(n: Node): Float = max(1f, min(n.w, n.h) / 2f)
}
