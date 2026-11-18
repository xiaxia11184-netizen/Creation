package com.pixelquota.widget

import kotlin.math.roundToInt

internal object PixelArt {
    const val HEIGHT = 40
    const val MIN_WIDTH = 108
    const val MAX_WIDTH = 186
    const val PAPER = 0xfffaf3e8.toInt()
    const val INK = 0xff292e35.toInt()
    const val BLUE = 0xff264f74.toInt()
    private const val TRACK = 0xffe6e2dc.toInt()

    private val font = mapOf(
        '0' to "699996", '1' to "262227", '2' to "69124f", '3' to "e1611e",
        '4' to "26af22", '5' to "f8e11e", '6' to "68e996", '7' to "f12444",
        '8' to "696996", '9' to "699716", '%' to "c1248b", '-' to "000e00",
        'h' to "88e999", 'm' to "00eaaa", 'd' to "117997"
    )
    private val clock = listOf(
        "...bbbb...", "..bwwwwb..", ".bwwiwwwb.", "bwwwiwwwwb", "bwwwiiwwwb",
        "bwwwwwwwwb", "bwccccccwb", ".bccccccb.", "..bbbbbb.."
    )
    private val calendar = listOf(
        "..b....b..", ".bbbbbbbb.", "brrbrrbrrb", "brrrrrrrrb", "bwwwwwwwwb",
        "bwbwbwbwwb", "bwwwwwwwwb", "bwbwbwbwwb", ".bbbbbbbb."
    )

    data class Grass(val top: Int, val body: Int, val shadow: Int, val outline: Int,
        val flowers: Int, val snow: Float)

    private data class Stop(val percent: Int, val body: Int)
    private val colors = listOf(
        Stop(0, 0xffdfe8ec.toInt()), Stop(24, 0xffc8d1ce.toInt()),
        Stop(35, 0xffc69c4d.toInt()), Stop(49, 0xffdfb653.toInt()),
        Stop(62, 0xff458940.toInt()), Stop(74, 0xff599b41.toInt()),
        Stop(86, 0xff8ebc42.toInt()), Stop(100, 0xffa1cf4f.toInt())
    )

    fun grass(percent: Int): Grass {
        val p = percent.coerceIn(0, 100)
        val upper = colors.indexOfFirst { it.percent >= p }.coerceAtLeast(1)
        val a = colors[upper - 1]
        val b = colors[upper]
        val body = mix(a.body, b.body, (p - a.percent).toFloat() / (b.percent - a.percent))
        val flowers = when (p) {
            in 92..100 -> 4
            in 75..91 -> 3
            in 60..74 -> 2
            in 50..59 -> 1
            else -> 0
        }
        return Grass(mix(body, PAPER, .28f), body, mix(body, INK, .24f),
            mix(body, INK, .68f), flowers, ((25 - p) / 25f).coerceIn(0f, 1f))
    }

    fun filledPixels(trackPixels: Int, percent: Int): Int =
        if (percent <= 0 || trackPixels <= 0) 0 else (trackPixels * percent.coerceAtMost(100) / 100.0).roundToInt().coerceAtLeast(1)

    private fun mix(a: Int, b: Int, fraction: Float): Int {
        fun channel(shift: Int): Int {
            val start = a shr shift and 255
            val end = b shr shift and 255
            return (start + (end - start) * fraction).roundToInt()
        }
        return (0xff shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    fun render(width: Int, scale: Int, face: WidgetFace): IntArray {
        val art = Raster(width, scale)
        art.frame(0, 0, width, HEIGHT, INK)
        art.frame(1, 1, width - 2, HEIGHT - 3, PAPER)
        art.rect(2, HEIGHT - 3, width - 2, HEIGHT - 2, 0xffdbceba.toInt())
        art.row(6, calendar, face.week, face.weekRemaining, face.weekReset)
        art.row(23, clock, face.five, face.fiveRemaining, face.fiveReset)
        val status = when (face.indicator) {
            Indicator.NONE -> null
            Indicator.DEMO -> 0xff7595aa.toInt()
            Indicator.STALE -> 0xffa46a23.toInt()
            Indicator.UNAVAILABLE -> 0xff8e8680.toInt()
        }
        status?.let { art.rect(width - 8, 35, width - 5, 36, it) }
        return art.pixels
    }

    private class Raster(val width: Int, val scale: Int) {
        private val stride = width * scale
        val pixels = IntArray(stride * HEIGHT * scale)
        private var limit = stride

        fun rect(left: Int, top: Int, right: Int, bottom: Int, color: Int) {
            val x = left * scale
            val end = minOf(right * scale, limit)
            if (x >= end) return
            for (y in top * scale until bottom * scale) {
                pixels.fill(color, y * stride + x, y * stride + end)
            }
        }

        fun frame(x: Int, y: Int, w: Int, h: Int, color: Int) {
            rect(x + 3, y, x + w - 3, y + 1, color)
            rect(x + 1, y + 1, x + w - 1, y + 3, color)
            rect(x, y + 3, x + w, y + h - 3, color)
            rect(x + 1, y + h - 3, x + w - 1, y + h - 1, color)
            rect(x + 3, y + h - 1, x + w - 3, y + h, color)
        }

        private fun label(value: String, x: Int, y: Int, zoom: Int, color: Int) {
            value.forEachIndexed { index, letter ->
                font[letter]?.forEachIndexed { row, bits ->
                    val mask = bits.digitToInt(16)
                    for (column in 0..3) {
                        if (mask and (8 shr column) != 0) {
                            val px = x + (index * 5 + column) * zoom
                            val py = y + row * zoom
                            rect(px, py, px + zoom, py + zoom, color)
                        }
                    }
                }
            }
        }

        fun row(y: Int, icon: List<String>, percent: String, level: Int?, reset: String) {
            icon.forEachIndexed { iy, line ->
                line.forEachIndexed { ix, pixel ->
                    val color = when (pixel) {
                        'b' -> BLUE
                        'i' -> INK
                        'r' -> 0xffd96756.toInt()
                        'w' -> 0xfffffdf7.toInt()
                        'c' -> 0xffa8c7df.toInt()
                        else -> null
                    }
                    color?.let { rect(5 + ix, y + 1 + iy, 6 + ix, y + 2 + iy, it) }
                }
            }
            rect(17, y + 2, 18, y + 10, 0xffc8beb0.toInt())
            val textZoom = 2
            val resetZoom = if (width >= 141) 2 else 1
            val percentWidth = (percent.length * 5 - 1) * textZoom
            val resetWidth = (reset.length * 5 - 1) * resetZoom
            val trackX = 24 + 19 * textZoom
            val resetColumn = width - 6 - 14 * resetZoom
            val trackEnd = resetColumn - 3
            label(percent, trackX - 4 - percentWidth, y + (12 - 6 * textZoom) / 2, textZoom, INK)
            // A three-glyph countdown fits even on the narrowest layout.
            label(reset.take(3), width - 5 - minOf(resetWidth, 14 * resetZoom),
                y + (12 - 6 * resetZoom) / 2, resetZoom, BLUE)

            frame(trackX, y + 2, trackEnd - trackX, 10, INK)
            rect(trackX + 2, y + 4, trackEnd - 2, y + 10, TRACK)
            rect(trackX + 1, y + 5, trackEnd - 1, y + 9, TRACK)
            rect(trackX + 3, y + 3, trackEnd - 3, y + 4, 0xfff3efea.toInt())

            if (level == null || level == 0) return
            lawn(trackX + 1, y, trackEnd - trackX - 2, level)
        }

        private fun lawn(x: Int, y: Int, span: Int, remaining: Int) {
            val palette = grass(remaining)
            val fill = filledPixels(span * scale, remaining)
            if (fill == 0) return
            val visible = (fill + scale - 1) / scale
            limit = x * scale + fill
            for (i in 0 until visible) {
                val px = x + i
                val end = i == 0 || i == visible - 1
                val tuft = when (i % 19) {
                    7, 11 -> 2
                    6, 8, 10, 12 -> 1
                    else -> 0
                }
                val top = if (end && visible > 1) 5 else 3 - tuft
                val snow = palette.snow > ((i * 7 + 3) % 17) / 17f
                rect(px, y + top, px + 1, y + 10, palette.outline)
                if (visible == 1 || !end) {
                    rect(px, y + top + 1, px + 1, y + 8, palette.body)
                    rect(px, y + top + 1, px + 1, y + top + 2,
                        if (snow) 0xfffdfdfb.toInt() else palette.top)
                    rect(px, y + 7, px + 1, y + 8, palette.shadow)
                }
                rect(px, y + 8, px + 1, y + 10, 0xffa16d49.toInt())
                rect(px, y + 10, px + 1, y + 11, 0xff5c4238.toInt())
            }
            val count = minOf(palette.flowers, visible / 9)
            for (i in 1..count) {
                val px = x + i * visible / (count + 1)
                rect(px, y, px + 1, y + 5, 0xfffffcef.toInt())
                rect(px - 1, y + 1, px + 2, y + 4, 0xfffffcef.toInt())
                rect(px - 2, y + 2, px + 3, y + 3, 0xfffffcef.toInt())
                rect(px, y + 2, px + 1, y + 3, 0xffdda73d.toInt())
            }
            limit = stride
        }
    }
}
