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
        '0' to "erhhhhre",
        '1' to "4ck4444v",
        '2' to "er36coov",
        '3' to "uv3e33vu",
        '4' to "6eiivv22",
        '5' to "vvou33vu",
        '6' to "eogujhre",
        '7' to "vv366ccc",
        '8' to "erhehhre",
        '9' to "evrrf3fe",
        '%' to "pp2248jj",
        '-' to "000uu000",
        'h' to "ooourrrr",
        'm' to "000qvlll",
        'd' to "333frrrf"
    )
    private val clock = listOf(
        "....bbbbbb....", "..bbccccccbb..", ".bcwwwwwwwwcb.", ".bcwwwwwwwwcb.",
        "bcwwwwwwwwwwcb", "bcwwwwwwwwwwcb", "bcwwwwwwwwwwcb", "bcwwwwwwwwwwcb",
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

        fun rect(left: Int, top: Int, right: Int, bottom: Int, color: Int) =
            fineRect(left * 2, top * 2, right * 2, bottom * 2, color)

        // Fine artwork uses half-cell coordinates, snapped to the output pixel grid.
        private fun fineRect(left: Int, top: Int, right: Int, bottom: Int, color: Int) {
            fun snap(value: Int) = (value * scale + 1) / 2
            val x = snap(left)
            val end = minOf(snap(right), limit)
            if (x >= end) return
            for (y in snap(top) until snap(bottom)) {
                pixels.fill(color, y * stride + x, y * stride + end)
            }
        }

        fun frame(x: Int, y: Int, w: Int, h: Int, color: Int, corner: Int = 3) {
            val insets = if (corner <= 3) intArrayOf(6, 4, 2, 1)
                else intArrayOf(16, 12, 10, 8, 6, 5, 4, 3, 2, 1)
            val right = (x + w) * 2
            val bottom = (y + h) * 2
            for ((step, template) in insets.withIndex()) {
                val inset = if (corner <= 3) template else (template * corner + 7) / 8
                fineRect(x * 2 + inset, y * 2 + step, right - inset, y * 2 + step + 1, color)
                fineRect(x * 2 + inset, bottom - step - 1, right - inset, bottom - step, color)
            }
            fineRect(x * 2, y * 2 + insets.size, right, bottom - insets.size, color)
        }

        private fun label(value: String, x: Int, row: Int, w: Int, h: Int, color: Int) {
            val y = row * 2 + (28 - h) / 2
            val columns = value.length * 6 - 1
            value.forEachIndexed { index, letter ->
                font[letter]?.forEachIndexed { line, bits ->
                    val mask = bits.digitToInt(32)
                    for (column in 0..4) {
                        if (mask and (16 shr column) != 0) {
                            val offset = index * 6 + column
                            fineRect(x + offset * w / columns, y + line * h / 8,
                                x + (offset + 1) * w / columns, y + (line + 1) * h / 8, color)
                        }
                    }
                }
            }
        }

        fun sprite(sprite: List<String>, x: Int, y: Int) {
            fun empty(column: Int, row: Int) = sprite.getOrNull(row)?.getOrNull(column).let { it == null || it == '.' }
            sprite.forEachIndexed { iy, line ->
                line.forEachIndexed pixel@{ ix, pixel ->
                    val color = when (pixel) {
                        'b' -> BLUE
                        'r' -> 0xffdf5d56.toInt()
                        's' -> 0xfff1967e.toInt()
                        'w' -> 0xfffffdf7.toInt()
                        'c' -> 0xffb8d2e7.toInt()
                        'g' -> 0xffefa31b.toInt()
                        'y' -> 0xffffd553.toInt()
                        'n' -> 0xfff8bc2f.toInt()
                        else -> null
                    }
                    if (color == null) return@pixel
                    val left = empty(ix - 1, iy)
                    val right = empty(ix + 1, iy)
                    val top = empty(ix, iy - 1)
                    val bottom = empty(ix, iy + 1)
                    val px = (x + ix) * 2
                    val py = (y + iy) * 2
                    if (left == right || top == bottom) {
                        fineRect(px, py, px + 2, py + 2, color)
                    } else {
                        fineRect(px + (if (left && top) 1 else 0), py, px + (if (right && top) 1 else 2), py + 1, color)
                        fineRect(px + (if (left && bottom) 1 else 0), py + 1, px + (if (right && bottom) 1 else 2), py + 2, color)
                    }
                }
            }
        }

        fun row(y: Int, icon: List<String>, percent: String, level: Int?, reset: String) {
            sprite(icon, 6, y + (14 - icon.size) / 2)
            if (icon === clock) {
                fineRect(25, y * 2 + 7, 27, y * 2 + 16, INK)
                fineRect(27, y * 2 + 14, 29, y * 2 + 17, INK)
                fineRect(29, y * 2 + 15, 31, y * 2 + 18, INK)
                fineRect(31, y * 2 + 16, 32, y * 2 + 18, INK)
            }
            rect(23, y + 2, 24, y + 12, 0xffbfb7ac.toInt())
            val resetText = reset.take(3)
            val trackX = 56
            val resetColumn = width - 6 - when {
                width >= 170 -> 28
                width >= 144 -> 18
                else -> 14
            }
            val trackEnd = resetColumn - 3
            val percentWidth = minOf(percent.length * 19 - 3, 56)
            label(percent, 52, y, percentWidth, 25, INK)
            val resetWidth = minOf((width - 6 - resetColumn) * 2, resetText.length * 18 - 3)
            label(resetText, resetColumn + width - 6 - resetWidth / 2,
                y, resetWidth, if (resetWidth >= 30) 23 else 17, BLUE)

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
                val tip = (y + top) * 2
                val halfX = px * 2
                val slope = if (end) 0 else (i * 3 + i / 4) % 2
                val snow = palette.snow > ((i * 7 + 3) % 17) / 17f
                fineRect(halfX, tip, halfX + 1, (y + 12) * 2, palette.outline)
                fineRect(halfX + 1, tip + slope, halfX + 2, (y + 12) * 2, palette.outline)
                if (visible == 1 || !end) {
                    rect(px, y + top + 1, px + 1, y + 11, palette.body)
                    val cap = if (snow) 0xfff4fafc.toInt() else palette.top
                    fineRect(halfX, tip + 1, halfX + 1, tip + 4 + slope, cap)
                    fineRect(halfX + 1, tip + 1 + slope, halfX + 2, tip + 4, cap)
                    if ((i * 7 + i / 5) % 17 < 8) {
                        val fleckY = y * 2 + 13 + i % 5
                        fineRect(halfX + slope, fleckY, halfX + slope + 1, fleckY + 2, palette.top)
                    }
                    if ((i * 3) % 7 < 4) {
                        fineRect(halfX, y * 2 + 20 + slope, halfX + 2, y * 2 + 22, palette.shadow)
                    }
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
                val center = px * 2 + 1
                val petalY = flowerY * 2
                fineRect(center - 3, petalY + 3, center + 4, petalY + 9, 0xfffffcef.toInt())
                fineRect(center - 2, petalY + 1, center + 3, petalY + 11, 0xfffffcef.toInt())
                fineRect(center - 1, petalY + 4, center + 2, petalY + 8, 0xffe6b734.toInt())
            }
            limit = stride
        }
    }
}
