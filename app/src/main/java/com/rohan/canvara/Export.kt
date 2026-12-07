package com.rohan.canvara

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import java.io.BufferedOutputStream
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object Exporter {
    fun bitmap(nodes: List<Node>, board: Artboard, scaleReq: Float): Bitmap {
        val scale = min(scaleReq, 4096f / max(board.w, board.h)).coerceAtLeast(0.1f)
        val bw = (board.w * scale).roundToInt().coerceAtLeast(1)
        val bh = (board.h * scale).roundToInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(board.color)
        c.scale(scale, scale)
        c.clipRect(0f, 0f, board.w, board.h)
        nodes.forEach { Renderer.draw(c, it) }
        return bmp
    }

    fun writePng(ctx: Context, uri: Uri, nodes: List<Node>, board: Artboard, scale: Float) {
        val bmp = bitmap(nodes, board, scale)
        val os = ctx.contentResolver.openOutputStream(uri, "w") ?: error("Cannot open output")
        os.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
    }

    fun writeZip(ctx: Context, uri: Uri, nodes: List<Node>, board: Artboard, scale: Float) {
        val bmp = bitmap(nodes, board, scale)
        val os = ctx.contentResolver.openOutputStream(uri, "w") ?: error("Cannot open output")
        os.use { raw ->
            ZipOutputStream(BufferedOutputStream(raw)).use { zip ->
                zip.putNextEntry(ZipEntry("design.png"))
                bmp.compress(Bitmap.CompressFormat.PNG, 100, zip)
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("design.html"))
                zip.write(buildHtml(nodes, board).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                usedFonts(nodes).forEach { name ->
                    val f = File(Fonts.dir, name)
                    if (f.exists()) {
                        zip.putNextEntry(ZipEntry("fonts/$name"))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        }
        bmp.recycle()
    }

    private fun usedFonts(nodes: List<Node>): List<String> =
        nodes.filter { it.kind == Kind.TEXT && it.fontKey.startsWith("file:") }
            .map { it.fontKey.removePrefix("file:") }.distinct()

    private fun f(v: Float) = String.format(Locale.US, "%.2f", v)
    private fun hex(c: Int) = String.format(Locale.US, "#%06X", c and 0xFFFFFF)
    private fun alpha(c: Int) = (c ushr 24) / 255f
    private fun cssFamily(file: String) = "CV_" + file.replace(Regex("[^A-Za-z0-9]"), "_")
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun fontFamily(n: Node): String = when {
        n.fontKey == "serif" -> "'Noto Serif', Georgia, 'Times New Roman', serif"
        n.fontKey == "mono" -> "'Roboto Mono', Menlo, Consolas, monospace"
        n.fontKey == "cursive" -> "'Comic Sans MS', cursive"
        n.fontKey.startsWith("file:") -> "'${cssFamily(n.fontKey.removePrefix("file:"))}', sans-serif"
        else -> "Roboto, 'Helvetica Neue', Arial, sans-serif"
    }

    /** Board colour flattened over white, used as the page colour so the design fills the screen seamlessly. */
    private fun flatHex(c: Int): String {
        val a = alpha(c)
        fun ch(v: Int) = (v * a + 255f * (1f - a)).toInt().coerceIn(0, 255)
        return String.format(Locale.US, "#%02X%02X%02X", ch((c shr 16) and 0xFF), ch((c shr 8) and 0xFF), ch(c and 0xFF))
    }

    fun buildHtml(nodes: List<Node>, board: Artboard): String {
        val page = flatHex(board.color)
        val sb = StringBuilder()
        sb.append("<!doctype html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n")
        sb.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,viewport-fit=cover\">\n")
        sb.append("<meta name=\"theme-color\" content=\"$page\">\n")
        sb.append("<title>Canvara design</title>\n<style>\n")
        usedFonts(nodes).forEach {
            sb.append("@font-face{font-family:'${cssFamily(it)}';src:url('fonts/$it');}\n")
        }
        // Full-screen: no margins, no padding, no frame. The SVG covers the whole viewport.
        sb.append("html,body{margin:0;padding:0;width:100%;height:100%;overflow:hidden;background:$page;}\n")
        sb.append("svg{position:fixed;top:0;left:0;width:100vw;height:100vh;display:block;}\n")
        sb.append("@supports(height:100dvh){svg{height:100dvh;}}\n")
        sb.append("</style>\n</head>\n<body>\n")
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ${f(board.w)} ${f(board.h)}\" ")
        sb.append("preserveAspectRatio=\"xMidYMid meet\">\n")

        val defs = StringBuilder()
        val body = StringBuilder()
        nodes.forEach { nodeSvg(it, body, defs) }
        sb.append("<defs>\n<clipPath id=\"board\"><rect width=\"${f(board.w)}\" height=\"${f(board.h)}\"/></clipPath>\n")
        sb.append(defs).append("</defs>\n")
        sb.append("<rect width=\"${f(board.w)}\" height=\"${f(board.h)}\" fill=\"$page\"")
        sb.append("/>\n<g clip-path=\"url(#board)\">\n").append(body).append("</g>\n</svg>\n</body>\n</html>\n")
        return sb.toString()
    }

    private fun fillAttrs(n: Node, defs: StringBuilder): String {
        if (n.fill.gradient) {
            val p = Renderer.gradPts(n.fill.angle, n.w, n.h)
            defs.append("<linearGradient id=\"g${n.id}\" gradientUnits=\"userSpaceOnUse\" ")
            defs.append("x1=\"${f(p[0])}\" y1=\"${f(p[1])}\" x2=\"${f(p[2])}\" y2=\"${f(p[3])}\">")
            defs.append("<stop offset=\"0\" stop-color=\"${hex(n.fill.color)}\" stop-opacity=\"${f(alpha(n.fill.color))}\"/>")
            defs.append("<stop offset=\"1\" stop-color=\"${hex(n.fill.color2)}\" stop-opacity=\"${f(alpha(n.fill.color2))}\"/>")
            defs.append("</linearGradient>\n")
            return "fill=\"url(#g${n.id})\""
        }
        val a = alpha(n.fill.color)
        return "fill=\"${hex(n.fill.color)}\"" + if (a < 1f) " fill-opacity=\"${f(a)}\"" else ""
    }

    private fun strokeAttrs(n: Node, widthDiv: Float = 1f): String {
        val a = alpha(n.outline.color)
        return "stroke=\"${hex(n.outline.color)}\" stroke-width=\"${f(n.outline.width / widthDiv)}\" " +
            "stroke-linejoin=\"round\"" + if (a < 1f) " stroke-opacity=\"${f(a)}\"" else ""
    }

    private fun nodeSvg(n: Node, out: StringBuilder, defs: StringBuilder) {
        if (!n.visible) return
        val tf = "translate(${f(n.x + n.w / 2f)} ${f(n.y + n.h / 2f)}) rotate(${f(n.rotation)}) " +
            "translate(${f(-n.w / 2f)} ${f(-n.h / 2f)})"
        val sh = n.shadow
        val shadowOn = sh.enabled && sh.opacity > 0f
        if (shadowOn) {
            defs.append("<filter id=\"s${n.id}\" x=\"-100%\" y=\"-100%\" width=\"300%\" height=\"300%\">")
            defs.append("<feDropShadow dx=\"${f(sh.dx)}\" dy=\"${f(sh.dy)}\" stdDeviation=\"${f(sh.blur / 2f)}\" ")
            defs.append("flood-color=\"${hex(sh.color)}\" flood-opacity=\"${f(sh.opacity * alpha(sh.color))}\"/></filter>\n")
        }
        out.append("<g id=\"n${n.id}\" transform=\"$tf\"")
        if (n.opacity < 0.999f) out.append(" opacity=\"${f(n.opacity)}\"")
        if (shadowOn) out.append(" filter=\"url(#s${n.id})\"")
        out.append(">\n")

        if (n.kind == Kind.TEXT) {
            val laid = TextEngine.layout(n)
            val fm = TextEngine.paint(n).fontMetrics
            val lineH = n.fontSize * n.lineHeight
            val anchor = when (n.align) { 1 -> "middle"; 2 -> "end"; else -> "start" }
            val x = when (n.align) { 1 -> n.w / 2f; 2 -> n.w; else -> 0f }
            val common = StringBuilder()
            common.append("font-family=\"${fontFamily(n)}\" font-size=\"${f(n.fontSize)}\" ")
            if (n.bold) common.append("font-weight=\"700\" ")
            if (n.italic) common.append("font-style=\"italic\" ")
            if (n.letterSpacing != 0f) common.append("letter-spacing=\"${f(n.letterSpacing)}em\" ")
            common.append("text-anchor=\"$anchor\" style=\"white-space:pre\" ")
            common.append(fillAttrs(n, defs))
            if (n.outline.enabled) common.append(" ").append(strokeAttrs(n)).append(" paint-order=\"stroke\"")
            laid.lines.forEachIndexed { i, line ->
                val y = i * lineH + (lineH - (fm.descent - fm.ascent)) / 2f - fm.ascent
                out.append("<text x=\"${f(x)}\" y=\"${f(y)}\" $common>${esc(line)}</text>\n")
            }
        } else {
            val fill = if (n.fill.enabled) fillAttrs(n, defs) else "fill=\"none\""
            val stroke = if (n.outline.enabled) {
                " " + strokeAttrs(n, if (n.kind == Kind.ICON) Geometry.iconFit(n)[0] else 1f)
            } else ""
            if (n.kind == Kind.ICON) {
                val fit = Geometry.iconFit(n)
                out.append("<g transform=\"translate(${f(fit[1])} ${f(fit[2])}) scale(${fit[0]})\">")
                out.append("<path d=\"${n.iconD}\" $fill$stroke/></g>\n")
            } else {
                out.append("<path d=\"${Geometry.nodeD(n)}\" $fill$stroke/>\n")
            }
        }
        out.append("</g>\n")
    }
}
