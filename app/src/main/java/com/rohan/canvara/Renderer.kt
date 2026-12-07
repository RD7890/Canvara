package com.rohan.canvara

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

object Fonts {
    lateinit var dir: File
        private set
    private val cache = HashMap<String, Typeface>()

    fun init(ctx: Context) {
        dir = File(ctx.filesDir, "fonts").apply { mkdirs() }
    }

    @Synchronized
    fun typeface(key: String, bold: Boolean, italic: Boolean): Typeface {
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val ck = "$key|$style"
        return cache.getOrPut(ck) { Typeface.create(base(key), style) }
    }

    private fun base(key: String): Typeface = when {
        key == "serif" -> Typeface.SERIF
        key == "mono" -> Typeface.MONOSPACE
        key == "cursive" -> Typeface.create("cursive", Typeface.NORMAL)
        key.startsWith("file:") -> try {
            Typeface.createFromFile(File(dir, key.removePrefix("file:"))) ?: Typeface.SANS_SERIF
        } catch (e: Exception) {
            Typeface.SANS_SERIF
        }
        else -> Typeface.SANS_SERIF
    }

    fun listImported(): List<String> =
        (dir.listFiles()?.map { it.name } ?: emptyList()).sorted()

    /** Copies the picked font into app storage. Returns the stored file name or null if it is not a usable font. */
    fun importFont(ctx: Context, uri: Uri): String? {
        var name = "font.ttf"
        ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (i >= 0 && c.moveToFirst()) name = c.getString(i) ?: name
        }
        name = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        if (!name.contains('.')) name += ".ttf"
        val out = File(dir, name)
        try {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { input.copyTo(it) }
            } ?: return null
            val tf: Typeface? = Typeface.createFromFile(out)
            if (tf == null) {
                out.delete()
                return null
            }
        } catch (e: Exception) {
            out.delete()
            return null
        }
        synchronized(this) { cache.keys.removeAll { it.startsWith("file:$name|") } }
        return name
    }
}

object TextEngine {
    class Laid(val lines: List<String>)

    fun paint(n: Node): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = n.fontSize
        typeface = Fonts.typeface(n.fontKey, n.bold, n.italic)
        letterSpacing = n.letterSpacing
    }

    fun layout(n: Node): Laid {
        val txt = n.text
        val width = max(1, n.w.roundToInt())
        val sl = StaticLayout.Builder.obtain(txt, 0, txt.length, paint(n), width)
            .setIncludePad(false)
            .build()
        val lines = (0 until sl.lineCount).map { i ->
            txt.substring(sl.getLineStart(i), sl.getLineEnd(i)).trimEnd('\n', '\r', ' ')
        }
        return Laid(lines)
    }

    fun height(n: Node): Float = max(1, layout(n).lines.size) * n.fontSize * n.lineHeight
}

object Renderer {
    fun gradPts(angleDeg: Float, w: Float, h: Float): FloatArray {
        val a = Math.toRadians(angleDeg.toDouble())
        val dx = cos(a).toFloat()
        val dy = sin(a).toFloat()
        val len = abs(w * dx) + abs(h * dy)
        val cx = w / 2f
        val cy = h / 2f
        return floatArrayOf(cx - dx * len / 2f, cy - dy * len / 2f, cx + dx * len / 2f, cy + dy * len / 2f)
    }

    private fun shader(f: Fill, w: Float, h: Float): Shader {
        val p = gradPts(f.angle, w, h)
        return LinearGradient(p[0], p[1], p[2], p[3], f.color, f.color2, Shader.TileMode.CLAMP)
    }

    /** Skia sigma = 0.57735 * radius + 0.5 ; CSS sigma = blur / 2. */
    fun blurRadius(blur: Float): Float = max(0.5f, (blur / 2f - 0.5f) / 0.57735f)

    fun pad(n: Node): Float {
        var p = 4f
        if (n.outline.enabled) p += n.outline.width
        if (n.shadow.enabled) p += n.shadow.blur * 2f + max(abs(n.shadow.dx), abs(n.shadow.dy)) + 4f
        return p
    }

    fun draw(canvas: Canvas, n: Node) {
        if (!n.visible) return
        val saved = canvas.save()
        canvas.translate(n.x + n.w / 2f, n.y + n.h / 2f)
        canvas.rotate(n.rotation)
        canvas.translate(-n.w / 2f, -n.h / 2f)
        val a = (n.opacity.coerceIn(0f, 1f) * 255f).roundToInt()
        if (a < 255) {
            val p = pad(n)
            canvas.saveLayerAlpha(-p, -p, n.w + p, n.h + p, a)
        }
        if (n.kind == Kind.TEXT) drawText(canvas, n) else drawShape(canvas, n)
        canvas.restoreToCount(saved)
    }

    private fun shapePath(n: Node): Path {
        if (n.kind != Kind.ICON) return PathCache.get(Geometry.nodeD(n))
        val fit = Geometry.iconFit(n)
        val m = Matrix().apply {
            setScale(fit[0], fit[0])
            postTranslate(fit[1], fit[2])
        }
        return Path(PathCache.get(n.iconD)).apply { transform(m) }
    }

    private fun drawShape(canvas: Canvas, n: Node) {
        val path = shapePath(n)
        val sh = n.shadow
        if (sh.enabled && sh.opacity > 0f) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.color = sh.color.withAlpha(sh.opacity)
            if (sh.blur > 0.5f) p.maskFilter = BlurMaskFilter(blurRadius(sh.blur), BlurMaskFilter.Blur.NORMAL)
            canvas.save()
            canvas.translate(sh.dx, sh.dy)
            if (n.fill.enabled) {
                p.style = Paint.Style.FILL
                canvas.drawPath(path, p)
            }
            if (n.outline.enabled) {
                p.style = Paint.Style.STROKE
                p.strokeWidth = n.outline.width
                p.strokeJoin = Paint.Join.ROUND
                canvas.drawPath(path, p)
            }
            canvas.restore()
        }
        if (n.fill.enabled) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.style = Paint.Style.FILL
            if (n.fill.gradient) p.shader = shader(n.fill, n.w, n.h) else p.color = n.fill.color
            canvas.drawPath(path, p)
        }
        if (n.outline.enabled) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.style = Paint.Style.STROKE
            p.strokeWidth = n.outline.width
            p.strokeJoin = Paint.Join.ROUND
            p.color = n.outline.color
            canvas.drawPath(path, p)
        }
    }

    private fun drawText(canvas: Canvas, n: Node) {
        val laid = TextEngine.layout(n)
        val fm = TextEngine.paint(n).fontMetrics
        val lineH = n.fontSize * n.lineHeight

        fun drawLines(p: TextPaint) {
            laid.lines.forEachIndexed { i, line ->
                val tw = p.measureText(line)
                val x = when (n.align) {
                    1 -> (n.w - tw) / 2f
                    2 -> n.w - tw
                    else -> 0f
                }
                val y = i * lineH + (lineH - (fm.descent - fm.ascent)) / 2f - fm.ascent
                canvas.drawText(line, x, y, p)
            }
        }

        val sh = n.shadow
        if (sh.enabled && sh.opacity > 0f) {
            val p = TextEngine.paint(n)
            p.color = sh.color.withAlpha(sh.opacity)
            if (sh.blur > 0.5f) p.maskFilter = BlurMaskFilter(blurRadius(sh.blur), BlurMaskFilter.Blur.NORMAL)
            canvas.save()
            canvas.translate(sh.dx, sh.dy)
            p.style = Paint.Style.FILL
            drawLines(p)
            if (n.outline.enabled) {
                p.style = Paint.Style.STROKE
                p.strokeWidth = n.outline.width
                p.strokeJoin = Paint.Join.ROUND
                drawLines(p)
            }
            canvas.restore()
        }
        if (n.outline.enabled) {
            val p = TextEngine.paint(n)
            p.style = Paint.Style.STROKE
            p.strokeWidth = n.outline.width
            p.strokeJoin = Paint.Join.ROUND
            p.color = n.outline.color
            drawLines(p)
        }
        val p = TextEngine.paint(n)
        p.style = Paint.Style.FILL
        if (n.fill.gradient) p.shader = shader(n.fill, n.w, n.h) else p.color = n.fill.color
        drawLines(p)
    }
}
