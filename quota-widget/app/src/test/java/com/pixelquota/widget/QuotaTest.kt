package com.pixelquota.widget

import java.io.DataOutputStream
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.*
import org.junit.Test

class QuotaTest {
    private val levels = listOf(0, 1, 24, 25, 49, 50, 74, 75, 99, 100)
    private val sprites by lazy {
        val image = ImageIO.read(File("src/main/res/drawable-nodpi/season_atlas.png"))
        PixelArt.Sprites(image.getRGB(0, 0, image.width, image.height, null, 0, image.width))
    }

    @Test fun countdownUsesOnlyKnownFutureResets() {
        val now = 1_000L
        assertEquals("--", Window(68).countdown(now))
        assertEquals("--", Window(68, now - 1).countdown(now))
        assertEquals("35m", Window(68, now + 2_100).countdown(now))
        assertEquals("2h", Window(68, now + 7_200).countdown(now))
        assertEquals("1d", Window(68, now + 86_400).countdown(now))
    }

    @Test fun stalenessPreservesLastPercentages() {
        val snapshot = Snapshot(Window(68), Window(42, 2_000), 1_000)
        assertEquals(Indicator.NONE, snapshot.face(1_001, false).indicator)
        val expired = snapshot.face(2_000, false)
        assertEquals(Indicator.STALE, expired.indicator)
        assertEquals("68%", expired.week)
        assertEquals("42%", expired.five)
        assertEquals("--", expired.fiveReset)
        assertEquals(Indicator.STALE, Snapshot(Window(68), Window(42), 1_000).face(3700, false).indicator)
        assertEquals(Indicator.UNAVAILABLE, Snapshot().face(1_000, false).indicator)
    }

    @Test fun seasonBoundariesInterpolateAndDecorationsAreMonotonic() {
        val states = (0..100).map(PixelArt::grass)
        assertEquals(4, states.last().flowers)
        assertEquals(0, states[49].flowers)
        assertEquals(0f, states.first().progress, 0f)
        assertEquals(3f, states.last().progress, 0f)
        states.zipWithNext().forEach { (left, right) ->
            assertTrue(left.flowers <= right.flowers)
            assertTrue(right.progress - left.progress in 0f..0.07f)
        }
    }

    @Test fun fillTracksPercentIndependentlyWithoutOverflow() {
        val soil = 0xffa16d49.toInt()
        val weekY = PixelArt.WEEK_ROW + PixelArt.SOIL_OFFSET
        val fiveY = PixelArt.FIVE_ROW + PixelArt.SOIL_OFFSET
        for (width in listOf(108, 123, 124, 150, 186, PixelArt.MAX_WIDE_WIDTH)) {
            for (scale in listOf(1, 3, 5)) {
                val stride = width * scale
                fun draw(week: Int, five: Int) = PixelArt.render(width, scale,
                    Snapshot(Window(week, 7 * 86_400L), Window(five, 300L)).face(1, false), sprites)
                fun row(pixels: IntArray, y: Int) = pixels.sliceArray(y * stride until (y + 1) * stride)
                val full = row(draw(100, 100), weekY * scale)
                val track = full.count { it == soil }
                assertTrue(track > 10)
                for (level in levels) {
                    val weekRow = row(draw(level, 42), weekY * scale)
                    assertEquals(PixelArt.filledPixels(track, level), weekRow.count { it == soil })
                    assertTrue(weekRow.indices.all { weekRow[it] != soil || full[it] == soil })
                    assertArrayEquals(row(draw(68, 42), fiveY * scale), row(draw(level, 42), fiveY * scale))
                }
                val recovering = draw(99, 1)
                assertTrue(row(recovering, weekY * scale).count { it == soil } > track / 2)
                assertTrue(row(recovering, fiveY * scale).count { it == soil } > 0)
                assertFalse(draw(0, 0).contains(soil))
            }
        }
    }

    @Test fun widgetPreviewUsesTheSameRenderer() {
        val scale = 5
        val face = Snapshot(Window(68), Window(42)).face(1L, true)
        for ((name, width) in listOf("pixel-preview" to 146, "pixel-preview-wide" to 219)) {
            val report = File("build/reports/$name.argb")
            report.parentFile?.mkdirs()
            DataOutputStream(report.outputStream().buffered()).use { stream ->
                stream.writeInt(width * scale)
                stream.writeInt(PixelArt.HEIGHT * scale)
                PixelArt.render(width, scale, face, sprites).forEach(stream::writeInt)
            }
        }
    }
}
