package com.pixelquota.widget

import kotlin.math.roundToInt

internal object PixelArt {
    const val HEIGHT = 62
    const val WEEK_ROW = 22
    const val FIVE_ROW = 41
    const val SOIL_OFFSET = 12
    const val MIN_WIDTH = 108
    const val MAX_WIDTH = 186
    const val PAPER = 0xfffbf5eb.toInt()
    const val INK = 0xff282e36.toInt()
    const val BLUE = 0xff235982.toInt()
    private const val TRACK = 0xffe6e2dc.toInt()

    private val font = mapOf(
        '0' to "699996", '1' to "262227", '2' to "69124f", '3' to "e1611e",
        '4' to "26af22", '5' to "f8e11e", '6' to "68e996", '7' to "f12444",
        '8' to "696996", '9' to "699716", '%' to "dd24bb", '-' to "000c00",
        'h' to "88e999", 'm' to "00eaaa", 'd' to "117997"
    )
    private val clock = listOf(
        "....bbbbbb....", "..bbccccccbb..", ".bcwwwwwwwwcb.", ".bcwwiwwwwwcb.",
        "bcwwwiwwwwwwcb", "bcwwwiwwwwwwcb", "bcwwwiiwwwwwcb", "bcwwwwwiwwwwcb",
        "bcwwwwwwwwwwcb", "bcwwwwwwwwwwcb", ".bcwwwwwwwwcb.", ".bccwwwwcccb.",
        "..bbccccccbb..", "....bbbbbb...."
    )
    private val calendar = listOf(
        "..bb......bb..", ".bbbbbbbbbbbb.", "brrbbrrrrbbrrb", "brrrrrrrrrrrrb",
        "bssssssssssssb", "bwwwwwwwwwwwwb", "bwwbwwbwwbwwwb", "bwwwwwwwwwwwwb",
        "bwwbwwbwwbwwwb", "bwwwwwwwwwwwwb", "bccccccccccccb", ".bbbbbbbbbbbb."
    )
    private val sun = listOf(
        ".......g.......", ".g.....g.....g.", "..g.........g..", ".....ggggg.....",
        "....gyyyyyg....", "...gyyyyyyng...", "...gyyyyyyng...", "gg.gyyyyynng.gg",
        "...gyyynnng...", "...gnnnnnng...", "....gnnnnng....", ".....ggggg.....",
        "..g.........g..", ".g.....g.....g.", ".......g......."
    )
    private val cloud = listOf(
        ".....bbbb.....", "....bwwwwb....", "..bbwwwwwwb...", ".bwwwwwwwwwbb.",
        ".bwwwwwwwwwwwb", "bccccccccccccb", "bbbbbbbbbbbbbb"
    )
    private val snowflake = listOf(
        "......c......", "....c.c.c....", ".c...ccc...c.", "..c...c...c..",
        "..cc..c..cc..", "....c.c.c....", ".....ccc.....", "ccccccccccccc",
        ".....ccc.....", "....c.c.c....", "..cc..c..cc..", "..c...c...c..",
        ".c...ccc...c.", "....c.c.c....", "......c......"
    )

    data class Grass(val top: Int, val body: Int, val shadow: Int, val outline: Int,
        val flowers: Int, val snow: Float)

    private data class Stop(val percent: Int, val body: Int)
    private val colors = listOf(
        Stop(0, 0xffdfe8ec.toInt()), Stop(24, 0xffc8d1ce.toInt()),
        Stop(35, 0xffd4a34b.toInt()), Stop(49, 0xffe2b64b.toInt()),
        Stop(62, 0xff47993e.toInt()), Stop(74, 0xff57a33b.toInt()),
        Stop(86, 0xff8bbe35.toInt()), Stop(100, 0xffa2cd3c.toInt())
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
        art.frame(0, 1, width, HEIGHT - 1, 0xff857c73.toInt(), 8)
        art.frame(0, 0, width, HEIGHT - 2, INK, 8)
        art.frame(1, 1, width - 2, HEIGHT - 4, 0xffe3d9cb.toInt(), 7)
        art.frame(2, 2, width - 4, HEIGHT - 6, PAPER, 6)
        val winter = (face.weekRemaining ?: 100) < 25 && (face.fiveRemaining ?: 100) < 25
        art.sprite(if (winter) snowflake else sun, 10, 5)
        art.sprite(cloud, 30, 10)
        art.row(WEEK_ROW, calendar, face.week, face.weekRemaining, face.weekReset)
        art.row(FIVE_ROW, clock, face.five, face.fiveRemaining, face.fiveReset)
        val status = when (face.indicator) {
            Indicator.NONE -> null
            Indicator.DEMO -> 0xff7595aa.toInt()
            Indicator.STALE -> 0xffa46a23.toInt()
            Indicator.UNAVAILABLE -> 0xff8e8680.toInt()
        }
        status?.let { art.rect(width - 11, 12, width - 8, 13, it) }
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

        fun frame(x: Int, y: Int, w: Int, h: Int, color: Int, corner: Int = 3) {
            val insets = if (corner <= 3) intArrayOf(3, 1, 1)
                else intArrayOf(corner, corner - 3, corner - 5, 2, 1, 1)
            for ((step, inset) in insets.withIndex()) {
                rect(x + inset, y + step, x + w - inset, y + step + 1, color)
                rect(x + inset, y + h - step - 1, x + w - inset, y + h - step, color)
            }
            rect(x, y + insets.size, x + w, y + h - insets.size, color)
        }

        private fun label(value: String, x: Int, y: Int, zoom: Int, color: Int, narrow: Boolean = false) {
            fun columnX(column: Int) = x + if (narrow) column * 3 / 2 else column * zoom
            value.forEachIndexed { index, letter ->
                font[letter]?.forEachIndexed { row, bits ->
                    val mask = bits.digitToInt(16)
                    for (column in 0..3) {
                        if (mask and (8 shr column) != 0) {
                            val offset = index * 5 + column
                            val py = y + row * zoom
                            rect(columnX(offset), py, columnX(offset + 1), py + zoom, color)
                        }
                    }
                }
            }
        }

        fun sprite(sprite: List<String>, x: Int, y: Int) {
            sprite.forEachIndexed { iy, line ->
                line.forEachIndexed { ix, pixel ->
                    val color = when (pixel) {
                        'b' -> BLUE
                        'i' -> INK
                        'r' -> 0xffdf5d56.toInt()
                        's' -> 0xfff1967e.toInt()
                        'w' -> 0xfffffdf7.toInt()
                        'c' -> 0xffb8d2e7.toInt()
                        'g' -> 0xffefa31b.toInt()
                        'y' -> 0xffffd553.toInt()
                        'n' -> 0xfff8bc2f.toInt()
                        else -> null
                    }
                    color?.let { rect(x + ix, y + iy, x + ix + 1, y + iy + 1, it) }
                }
            }
        }

        fun row(y: Int, icon: List<String>, percent: String, level: Int?, reset: String) {
            sprite(icon, 6, y + (14 - icon.size) / 2)
            rect(23, y + 2, 24, y + 12, 0xffbfb7ac.toInt())
            val resetText = reset.take(3)
            val resetZoom = if ((width >= 144 && resetText.length <= 2) || width >= 170) 2 else 1
            val resetWidth = (resetText.length * 5 - 1) * resetZoom
            val trackX = 56
            val resetColumn = width - 6 - when {
                width >= 170 -> 28
                width >= 144 -> 18
                else -> 14
            }
            val trackEnd = resetColumn - 3
            label(percent, 26, y + 1, 2, INK, narrow = percent.length == 4)
            label(resetText, resetColumn + (width - 6 - resetColumn - resetWidth) / 2,
                y + (14 - 6 * resetZoom) / 2, resetZoom, BLUE)

            frame(trackX, y + 3, trackEnd - trackX, 11, INK)
            rect(trackX + 2, y + 5, trackEnd - 2, y + 12, TRACK)
            rect(trackX + 1, y + 6, trackEnd - 1, y + 11, TRACK)
            rect(trackX + 3, y + 4, trackEnd - 3, y + 5, 0xfff3efea.toInt())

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
                val tuft = when ((i + 4) % 23) {
                    10, 16 -> 4
                    11, 15, 17 -> 3
                    12, 14 -> 2
                    2, 4, 9, 13, 18, 20, 21 -> 1
                    else -> 0
                }
                val top = if (end && visible > 1) 7 else 5 - tuft
                val snow = palette.snow > ((i * 7 + 3) % 17) / 17f
                rect(px, y + top, px + 1, y + 12, palette.outline)
                if (visible == 1 || !end) {
                    rect(px, y + top + 1, px + 1, y + 11, palette.body)
                    rect(px, y + top + 1, px + 1, y + top + 3,
                        if (snow) 0xfff4fafc.toInt() else palette.top)
                    if ((i * 7 + i / 5) % 17 < 5) rect(px, y + 8, px + 1, y + 9, palette.top)
                    if ((i * 3) % 7 < 4) rect(px, y + 10, px + 1, y + 11, palette.shadow)
                    if (snow) rect(px, y + 7, px + 1, y + 9, 0xffdbe9ef.toInt())
                }
                if (!end && i % 4 == 0) rect(px, y + 11, px + 1, y + 12, 0xffb78659.toInt())
                rect(px, y + SOIL_OFFSET, px + 1, y + 13, 0xffa16d49.toInt())
                rect(px, y + 13, px + 1, y + 14, 0xff5c4238.toInt())
            }
            val count = minOf(palette.flowers, visible / 9)
            for (i in 1..count) {
                val px = x + i * visible / (count + 1)
                val flowerY = y + (i % 2)
                rect(px - 2, flowerY + 1, px + 3, flowerY + 5, palette.outline)
                rect(px - 1, flowerY, px + 2, flowerY + 6, palette.outline)
                rect(px - 1, flowerY + 1, px + 2, flowerY + 5, 0xfffffcef.toInt())
                rect(px, flowerY + 2, px + 1, flowerY + 4, 0xffe6b734.toInt())
            }
            limit = stride
        }
    }
}
