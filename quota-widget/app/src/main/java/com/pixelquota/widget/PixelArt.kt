package com.pixelquota.widget

import kotlin.math.roundToInt

internal object PixelArt {
    const val HEIGHT = 60
    const val FIVE_ROW = 21
    const val WEEK_ROW = 39
    const val SOIL_OFFSET = 10
    const val MIN_WIDTH = 108
    const val MAX_WIDTH = 186
    const val MAX_WIDE_WIDTH = 264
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
    private val transitionStarts = intArrayOf(18, 43, 68)
    private const val TRANSITION_LENGTH = 15f
    const val ATLAS_WIDTH = 96
    const val ATLAS_HEIGHT = 68
    private const val ICON_SIZE = 16
    private const val SUN = 0
    private const val CLOUD = 1
    private const val CALENDAR = 2
    private const val CLOCK = 3
    private const val SNOWFLAKE = 4
    private const val FLOWER = 5
    private const val STRIP_WIDTH = 72
    private const val STRIP_HEIGHT = 13
    private const val SOIL = 0xffa16d49.toInt()

    class Sprites(private val atlas: IntArray) {
        init {
            require(atlas.size == ATLAS_WIDTH * ATLAS_HEIGHT)
        }

        fun pixel(x: Int, y: Int): Int = atlas[y * ATLAS_WIDTH + x]
    }

    data class Grass(val first: Int, val mix: Float, val flowers: Int) {
        val progress: Float get() = first + mix
    }

    fun grass(percent: Int): Grass {
        val p = percent.coerceIn(0, 100)
        val first = transitionStarts.indexOfLast { it <= p }.coerceAtLeast(0)
        val mix = ((p - transitionStarts[first]) / TRANSITION_LENGTH).coerceIn(0f, 1f)
        val flowers = when (p) {
            in 92..100 -> 4
            in 75..91 -> 3
            in 60..74 -> 2
            in 50..59 -> 1
            else -> 0
        }
        return Grass(first, mix, flowers)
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

    fun render(width: Int, scale: Int, face: WidgetFace, sprites: Sprites): IntArray {
        val art = Raster(width, scale, sprites)
        art.frame(0, 0, width, HEIGHT, INK, 7)
        art.frame(1, 1, width - 2, HEIGHT - 2, PAPER, 6)
        val winter = (face.weekRemaining ?: 100) < 25 && (face.fiveRemaining ?: 100) < 25
        art.sprite(if (winter) SNOWFLAKE else SUN, 12, 3)
        art.sprite(CLOUD, 30, 6)
        art.row(FIVE_ROW, CLOCK, face.five, face.fiveRemaining, face.fiveReset)
        art.row(WEEK_ROW, CALENDAR, face.week, face.weekRemaining, face.weekReset)
        val status = when (face.indicator) {
            Indicator.NONE -> null
            Indicator.DEMO -> 0xff7595aa.toInt()
            Indicator.STALE -> 0xffa46a23.toInt()
            Indicator.UNAVAILABLE -> 0xff8e8680.toInt()
        }
        status?.let { art.rect(width - 11, 12, width - 8, 13, it) }
        return art.pixels
    }

    private class Raster(val width: Int, val scale: Int, private val sprites: Sprites) {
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

        fun sprite(slot: Int, x: Int, y: Int) {
            for (iy in 0 until ICON_SIZE) {
                for (ix in 0 until ICON_SIZE) {
                    val color = sprites.pixel(slot * ICON_SIZE + ix, iy)
                    if (color != 0) rect(x + ix, y + iy, x + ix + 1, y + iy + 1, color)
                }
            }
        }

        fun row(y: Int, icon: Int, percent: String, level: Int?, reset: String) {
            sprite(icon, 6, y)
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
            val season = grass(remaining)
            val fill = filledPixels(span * scale, remaining)
            val visible = (fill + scale - 1) / scale
            val cap = minOf(visible / 2, 4)
            limit = x * scale + fill

            for (i in 0 until visible) {
                val column = when {
                    i < cap -> i
                    i >= visible - cap -> STRIP_WIDTH - visible + i
                    else -> 4 + (i - cap) % (STRIP_WIDTH - 8)
                }
                for (line in 0..SOIL_OFFSET) {
                    val sheetY = ICON_SIZE + season.first * STRIP_HEIGHT + line
                    val first = sprites.pixel(column, sheetY)
                    val second = sprites.pixel(column, sheetY + STRIP_HEIGHT)
                    val px = x + i
                    val py = y - 1 + line
                    val a = if (first == 0) 0f else 1f - season.mix
                    val b = if (second == 0) 0f else season.mix
                    val opacity = a + b
                    if (opacity > 0f) {
                        val color = mix(first, second, b / opacity)
                        val background = pixels[(py * stride + px) * scale]
                        rect(px, py, px + 1, py + 1, mix(background, color, opacity))
                    }
                }
                rect(x + i, y + SOIL_OFFSET, x + i + 1, y + SOIL_OFFSET + 1, SOIL)
                rect(x + i, y + SOIL_OFFSET + 1, x + i + 1, y + SOIL_OFFSET + 2, INK)
            }

            val count = minOf(season.flowers, visible / 12)
            for (index in 1..count) {
                val center = index * visible / (count + 1)
                sprite(FLOWER, x + center - 3, y - 1 + (index + 1) % 2)
            }
            limit = stride
        }
    }
}
