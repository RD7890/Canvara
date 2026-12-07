package com.rohan.canvara

import java.util.Locale

enum class Kind { RECT, ELLIPSE, TRIANGLE, POLYGON, STAR, TEXT, ICON }

data class Fill(
    val enabled: Boolean = true,
    val color: Int = 0xFF7C5CFF.toInt(),
    val gradient: Boolean = false,
    val color2: Int = 0xFFFF5FA2.toInt(),
    val angle: Float = 45f,
)

data class Outline(
    val enabled: Boolean = false,
    val color: Int = 0xFFFFFFFF.toInt(),
    val width: Float = 4f,
)

data class Shadow(
    val enabled: Boolean = false,
    val color: Int = 0xFF000000.toInt(),
    val dx: Float = 0f,
    val dy: Float = 8f,
    val blur: Float = 16f,
    val opacity: Float = 0.35f,
)

data class Node(
    val id: Long,
    val kind: Kind,
    val name: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val groupId: Long? = null,
    val fill: Fill = Fill(),
    val outline: Outline = Outline(),
    val shadow: Shadow = Shadow(),
    val corner: Float = 0f,
    val sides: Int = 6,
    val innerRatio: Float = 0.5f,
    // text
    val text: String = "",
    val fontSize: Float = 32f,
    val lineHeight: Float = 1.2f,
    val letterSpacing: Float = 0f,
    val align: Int = 0,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val fontKey: String = "sans",
    // icon
    val iconD: String = "",
    val iconW: Float = 24f,
    val iconH: Float = 24f,
)

data class Artboard(
    val w: Float = 390f,
    val h: Float = 844f,
    val color: Int = 0xFFFFFFFF.toInt(),
)

class IconEntry(
    val name: String,
    val style: String,
    val w: Float,
    val h: Float,
    val d: String,
)

fun Int.withAlpha(factor: Float): Int {
    val a = ((this ushr 24) * factor.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
    return (a shl 24) or (this and 0x00FFFFFF)
}

fun Int.toHexRgb(): String = String.format(Locale.US, "#%06X", this and 0xFFFFFF)

val BOARD_PRESETS = listOf(
    Triple("Phone (360 x 800)", 360f, 800f),
    Triple("iPhone 15 (393 x 852)", 393f, 852f),
    Triple("Pixel 8 (412 x 915)", 412f, 915f),
    Triple("Tablet (768 x 1024)", 768f, 1024f),
    Triple("Desktop (1440 x 900)", 1440f, 900f),
    Triple("Square (1080 x 1080)", 1080f, 1080f),
)

val SWATCHES = listOf(
    0xFF7C5CFF, 0xFFEC4899, 0xFFF97316, 0xFFFACC15, 0xFF22C55E, 0xFF06B6D4,
    0xFF3B82F6, 0xFFFFFFFF, 0xFF9CA3AF, 0xFF111827, 0xFF000000, 0x00000000L,
).map { it.toInt() }
