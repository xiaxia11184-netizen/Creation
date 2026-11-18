package com.pixelquota.widget

import kotlin.math.roundToInt

internal object PixelArt {
    const val HEIGHT = 60
    const val WEEK_ROW = 21
    const val FIVE_ROW = 39
    const val SOIL_OFFSET = 10
    const val MIN_WIDTH = 108
    const val MAX_WIDTH = 186
    const val PAPER = 0xfffcf7ef.toInt()
    const val INK = 0xff202733.toInt()
    const val BLUE = 0xff25568b.toInt()
    private const val TRACK = 0xffebe5df.toInt()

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
        '%' to "skt248al",
        '-' to "000uu000",
        'h' to "ooourrrr",
        'm' to "000qvlll",
        'd' to "333frrrf"
    )
    private val clock = listOf(
        "....bbbb....", "..bbvvvvbb..", ".bvwwwwwwvb.", ".vwwwiwwwwv.",
        "bvwwwiwwwwvb", "bvwwwiwwwwvb", "bvwwwiiwwwvb", "bvwwwwwiwwvb",
        ".vwwwwwwwwv.", ".bvwwwwwwvb.", "..bbvvvvbb..", "....bbbb...."
    )
    private val calendar = listOf(
        "...b....b...", ".bbbbbbbbbb.", "brrvrrrrvrrb", "brrrrrrrrrrb",
        "bssssssssssb", "bwwwwwwwwwwb", "bwwvwwvwwvwb", "bwwwwwwwwwwb",
        "bwwvwwvwwvwb", "bccccccccccb", ".bbbbbbbbbb."
    )
    private val sun = listOf(
        ".......g.......", ".g.....g.....g.", "..g.........g..", ".....ggggg.....",
        "....gyyyyyg....", "...gyyyyyyng...", "...gyyyyyyng...", "gg.gyyyyynng.gg",
        "...gyyynnng...", "...gnnnnnng...", "....gnnnnng....", ".....ggggg.....",
        "..g.........g..", ".g.....g.....g.", ".......g......."
    )
    private val cloud = listOf(
        ".....bbbb.....", "....bwwwwb....", "..bbwwwwwwbb..", ".bwwwwwwwwwwb.",
        "bwwwwwwwwwwwwb", "bccccccccccccb", ".bbbbbbbbbbbb."
    )
    private val snowflake = listOf(
        "......c......", "....c.c.c....", ".c...ccc...c.", "..c...c...c..",
        "..cc..c..cc..", "....c.c.c....", ".....ccc.....", "ccccccccccccc",
        ".....ccc.....", "....c.c.c....", "..cc..c..cc..", "..c...c...c..",
        ".c...ccc...c.", "....c.c.c....", "......c......"
    )
    private val blade = listOf(
        "......xx.", "xx...x+.x", "x+x.x+xx.", ".x+xx+x..", "..x+++x.."
    )
    private val bloom = listOf(
        "..xx..", ".xwwx.", "xwggwx", "xwggwx", ".xwwx.", "..xx.."
    )

    data class Grass(val top: Int, val body: Int, val shadow: Int, val outline: Int,
        val flowers: Int, val snow: Float)

    private data class Stop(val percent: Int, val body: Int)
    private val colors = listOf(
        Stop(0, 0xffdfe8ec.toInt()), Stop(24, 0xffc8d1ce.toInt()),
        Stop(35, 0xffd4a34b.toInt()), Stop(49, 0xffe2b64b.toInt()),
        Stop(62, 0xff489c35.toInt()), Stop(74, 0xff65a934.toInt()),
        Stop(86, 0xff8abd21.toInt()), Stop(100, 0xffa3cd23.toInt())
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
            mix(body, 0xff202e19.toInt(), .56f), flowers, ((25 - p) / 25f).coerceIn(0f, 1f))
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
        art.frame(0, 0, width, HEIGHT, INK, 7)
        art.frame(1, 1, width - 2, HEIGHT - 2, PAPER, 6)
        val winter = (face.weekRemaining ?: 100) < 25 && (face.fiveRemaining ?: 100) < 25
        art.sprite(if (winter) snowflake else sun, 12, 3)
        art.sprite(cloud, 30, 7)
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

        fun frame(x: Int, y: Int, w: Int, h: Int, color: Int, corner: Int = 2) {
            for (step in 0 until corner) {
                val inset = corner - step
                rect(x + inset, y + step, x + w - inset, y + step + 1, color)
                rect(x + inset, y + h - 1 - step, x + w - inset, y + h - step, color)
            }
            rect(x, y + corner, x + w, y + h - corner, color)
        }

        private fun label(value: String, x: Int, y: Int, color: Int, compact: Boolean = false) {
            val columns = if (compact) 4 else 5
            value.forEachIndexed { index, glyph ->
                font[glyph]?.forEachIndexed { line, bits ->
                    val mask = bits.digitToInt(32)
                    for (column in 0 until columns) {
                        val bit = if (compact && column == 3) 1 else 16 shr column
                        if (mask and bit != 0) {
                            val px = x + index * (columns + 1) + column
                            rect(px, y + line, px + 1, y + line + 1, color)
                        }
                    }
                }
            }
        }

        private fun pattern(sprite: List<String>, x: Int, y: Int, colorOf: (Char) -> Int?) {
            sprite.forEachIndexed { iy, line ->
                line.forEachIndexed { ix, pixel ->
                    colorOf(pixel)?.let { rect(x + ix, y + iy, x + ix + 1, y + iy + 1, it) }
                }
            }
        }

        fun sprite(sprite: List<String>, x: Int, y: Int) {
            pattern(sprite, x, y) {
                when (it) {
                    'b' -> 0xff183b5c.toInt()
                    'v' -> 0xff326da2.toInt()
                    'i' -> INK
                    'r' -> 0xffea5e57.toInt()
                    's' -> 0xffb74444.toInt()
                    'w' -> 0xfffffdf8.toInt()
                    'c' -> 0xffc9e1ed.toInt()
                    'g' -> 0xffefa31b.toInt()
                    'y' -> 0xffffdb58.toInt()
                    'n' -> 0xfff8bc2f.toInt()
                    else -> null
                }
            }
        }

        fun row(y: Int, icon: List<String>, percent: String, level: Int?, reset: String) {
            sprite(icon, 6, y + (12 - icon.size) / 2)
            rect(21, y + 2, 22, y + 10, 0xffc9c7c6.toInt())
            label(percent, 25, y + 2, INK)

            val resetText = reset.take(3)
            val compact = resetText.length == 3
            val resetWidth = resetText.length * (if (compact) 5 else 6) - 1
            label(resetText, width - 12 - resetWidth / 2, y + 2, BLUE, compact)

            val trackX = 49
            val trackEnd = width - 19
            frame(trackX, y + 2, trackEnd - trackX, 10, INK)
            frame(trackX + 1, y + 3, trackEnd - trackX - 2, 8, TRACK, 1)
            rect(trackX + 3, y + 3, trackEnd - 3, y + 4, 0xffdcd6d0.toInt())

            if (level != null && level > 0) lawn(trackX + 1, y, trackEnd - trackX - 2, level)
        }

        private fun lawn(x: Int, y: Int, span: Int, remaining: Int) {
            val palette = grass(remaining)
            val fill = filledPixels(span * scale, remaining)
            val visible = (fill + scale - 1) / scale
            limit = x * scale + fill

            for (i in 0 until visible) {
                val px = x + i
                val edge = visible > 2 && (i == 0 || i == visible - 1)
                val clump = (i + i / 6 + i / 13) % 11
                val top = when {
                    edge -> 4
                    clump in 2..4 || clump == 9 -> 2
                    else -> 3
                }
                rect(px, y + top, px + 1, y + SOIL_OFFSET, palette.outline)
                if (!edge) {
                    val snow = palette.snow > (i * 3 % 11) / 11f
                    val highlightBottom = if (i / 2 % 3 == 2) 6 else 5
                    rect(px, y + top + 1, px + 1, y + 8, palette.body)
                    rect(px, y + top + 1, px + 1, y + highlightBottom,
                        if (snow) 0xfff1f8fb.toInt() else palette.top)
                    rect(px, y + if (clump < 5) 7 else 8, px + 1, y + 9,
                        if (snow) 0xffb3c9d5.toInt() else palette.shadow)
                }
                if (i % 6 in 1..3) rect(px, y + 9, px + 1, y + SOIL_OFFSET, 0xff8f6436.toInt())
                rect(px, y + SOIL_OFFSET, px + 1, y + SOIL_OFFSET + 1, 0xffa16d49.toInt())
                rect(px, y + 11, px + 1, y + 12, INK)
            }

            val count = minOf(palette.flowers, visible / 9)
            val flowers = (1..count).map { it * visible / (count + 1) - 3 }
            for (start in 5..visible - 9 step 21) {
                if (flowers.any { kotlin.math.abs(it - start) < 7 }) continue
                pattern(blade, x + start, y - 1) {
                    when (it) {
                        'x' -> palette.outline
                        '+' -> palette.top
                        else -> null
                    }
                }
            }
            flowers.forEachIndexed { index, start ->
                pattern(bloom, x + start, y - 1 + index % 2) {
                    when (it) {
                        'x' -> palette.outline
                        'w' -> 0xfffffcee.toInt()
                        'g' -> 0xffffca2d.toInt()
                        else -> null
                    }
                }
            }
            limit = stride
        }
    }
}
