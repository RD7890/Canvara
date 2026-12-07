package com.rohan.canvara

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class Loaded(val nodes: List<Node>, val board: Artboard, val nextId: Long, val nextGroup: Long)

object Persist {
    fun save(file: File, nodes: List<Node>, board: Artboard, nextId: Long, nextGroup: Long) {
        val root = JSONObject()
        root.put("nextId", nextId)
        root.put("nextGroup", nextGroup)
        root.put("board", JSONObject().put("w", board.w.toDouble()).put("h", board.h.toDouble()).put("c", board.color))
        val arr = JSONArray()
        nodes.forEach { arr.put(toJson(it)) }
        root.put("nodes", arr)
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(root.toString())
        tmp.renameTo(file)
    }

    fun load(file: File): Loaded? {
        if (!file.exists()) return null
        return try {
            val root = JSONObject(file.readText())
            val b = root.getJSONObject("board")
            val board = Artboard(b.optDouble("w", 390.0).toFloat(), b.optDouble("h", 844.0).toFloat(), b.optInt("c", -1))
            val arr = root.getJSONArray("nodes")
            val nodes = List(arr.length()) { fromJson(arr.getJSONObject(it)) }
            Loaded(nodes, board, root.optLong("nextId", nodes.size + 1L), root.optLong("nextGroup", 1L))
        } catch (e: Exception) {
            null
        }
    }

    private fun toJson(n: Node): JSONObject = JSONObject().apply {
        put("id", n.id); put("kind", n.kind.name); put("name", n.name)
        put("x", n.x.toDouble()); put("y", n.y.toDouble()); put("w", n.w.toDouble()); put("h", n.h.toDouble())
        put("rot", n.rotation.toDouble()); put("op", n.opacity.toDouble())
        put("vis", n.visible); put("lock", n.locked); put("grp", n.groupId ?: -1L)
        put("f", JSONObject().put("on", n.fill.enabled).put("c", n.fill.color).put("g", n.fill.gradient)
            .put("c2", n.fill.color2).put("a", n.fill.angle.toDouble()))
        put("o", JSONObject().put("on", n.outline.enabled).put("c", n.outline.color).put("w", n.outline.width.toDouble()))
        put("s", JSONObject().put("on", n.shadow.enabled).put("c", n.shadow.color).put("dx", n.shadow.dx.toDouble())
            .put("dy", n.shadow.dy.toDouble()).put("b", n.shadow.blur.toDouble()).put("op", n.shadow.opacity.toDouble()))
        put("corner", n.corner.toDouble()); put("sides", n.sides); put("inner", n.innerRatio.toDouble())
        put("text", n.text); put("fs", n.fontSize.toDouble()); put("lh", n.lineHeight.toDouble())
        put("ls", n.letterSpacing.toDouble()); put("al", n.align); put("b", n.bold); put("i", n.italic)
        put("font", n.fontKey)
        put("d", n.iconD); put("iw", n.iconW.toDouble()); put("ih", n.iconH.toDouble())
    }

    private fun fromJson(o: JSONObject): Node {
        val f = o.optJSONObject("f") ?: JSONObject()
        val ol = o.optJSONObject("o") ?: JSONObject()
        val s = o.optJSONObject("s") ?: JSONObject()
        val df = Fill()
        val dol = Outline()
        val ds = Shadow()
        val grp = o.optLong("grp", -1L)
        return Node(
            id = o.getLong("id"),
            kind = Kind.valueOf(o.getString("kind")),
            name = o.optString("name", "Layer"),
            x = o.optDouble("x", 0.0).toFloat(), y = o.optDouble("y", 0.0).toFloat(),
            w = o.optDouble("w", 100.0).toFloat(), h = o.optDouble("h", 100.0).toFloat(),
            rotation = o.optDouble("rot", 0.0).toFloat(), opacity = o.optDouble("op", 1.0).toFloat(),
            visible = o.optBoolean("vis", true), locked = o.optBoolean("lock", false),
            groupId = if (grp < 0) null else grp,
            fill = Fill(
                enabled = f.optBoolean("on", df.enabled), color = f.optInt("c", df.color),
                gradient = f.optBoolean("g", df.gradient), color2 = f.optInt("c2", df.color2),
                angle = f.optDouble("a", df.angle.toDouble()).toFloat(),
            ),
            outline = Outline(
                enabled = ol.optBoolean("on", dol.enabled), color = ol.optInt("c", dol.color),
                width = ol.optDouble("w", dol.width.toDouble()).toFloat(),
            ),
            shadow = Shadow(
                enabled = s.optBoolean("on", ds.enabled), color = s.optInt("c", ds.color),
                dx = s.optDouble("dx", ds.dx.toDouble()).toFloat(), dy = s.optDouble("dy", ds.dy.toDouble()).toFloat(),
                blur = s.optDouble("b", ds.blur.toDouble()).toFloat(),
                opacity = s.optDouble("op", ds.opacity.toDouble()).toFloat(),
            ),
            corner = o.optDouble("corner", 0.0).toFloat(), sides = o.optInt("sides", 6),
            innerRatio = o.optDouble("inner", 0.5).toFloat(),
            text = o.optString("text", ""), fontSize = o.optDouble("fs", 32.0).toFloat(),
            lineHeight = o.optDouble("lh", 1.2).toFloat(), letterSpacing = o.optDouble("ls", 0.0).toFloat(),
            align = o.optInt("al", 0), bold = o.optBoolean("b", false), italic = o.optBoolean("i", false),
            fontKey = o.optString("font", "sans"),
            iconD = o.optString("d", ""), iconW = o.optDouble("iw", 24.0).toFloat(), iconH = o.optDouble("ih", 24.0).toFloat(),
        )
    }
}
