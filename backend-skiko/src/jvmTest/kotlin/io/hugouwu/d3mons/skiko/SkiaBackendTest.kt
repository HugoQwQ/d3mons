package io.hugouwu.d3mons.skiko

import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.geometry.Rect
import io.hugouwu.d3mons.render.Paint
import io.hugouwu.d3mons.render.Style
import io.hugouwu.d3mons.render.TextStyle
import io.hugouwu.d3mons.render.scene
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap

class SkiaBackendTest {
    private fun rasterOf(scale: Float = 1.0f) =
        Bitmap.makeFromImage(
            SkiaBackend.render(
                scene(120.0, 60.0, background = Paint.Solid(Color.White)) {
                    rect(Rect.of(10.0, 10.0, 40.0, 20.0), Style.filled(Color.parse("#ff0000")!!))
                    circle(Point(90.0, 30.0), 12.0, Style.filled(Color.parse("#0000ff")!!))
                    text("Aa", Point(10.0, 55.0), TextStyle(size = 16.0), color = Color.Black)
                },
                scale = scale,
            ),
        )

    @Test
    fun fillsRectanglesAtSceneCoordinates() {
        val bitmap = rasterOf()

        assertEquals(0xFFFF0000.toInt(), bitmap.getColor(20, 20))
        assertEquals(0xFFFFFFFF.toInt(), bitmap.getColor(60, 5))
    }

    @Test
    fun fillsCirclesAndLeavesTheCornersAlone() {
        val bitmap = rasterOf()

        assertEquals(0xFF0000FF.toInt(), bitmap.getColor(90, 30))
        assertEquals(0xFFFFFFFF.toInt(), bitmap.getColor(110, 2))
    }

    @Test
    fun drawsGlyphs() {
        val bitmap = rasterOf()
        var dark = 0
        for (x in 10 until 40) {
            for (y in 40 until 58) {
                val pixel = bitmap.getColor(x, y)
                if (((pixel ushr 16) and 0xFF) < 128) dark++
            }
        }
        assertTrue(dark > 5, "expected glyph pixels in the text area, found $dark")
    }

    @Test
    fun scaleMultipliesDevicePixels() {
        val bitmap = rasterOf(scale = 2.0f)

        assertEquals(240, bitmap.width)
        assertEquals(120, bitmap.height)
        assertEquals(0xFFFF0000.toInt(), bitmap.getColor(40, 40))
    }

    @Test
    fun encodesPng() {
        val bytes =
            SkiaBackend.png(
                scene(40.0, 20.0, background = Paint.Solid(Color.White)) {
                    rect(Rect.of(0.0, 0.0, 10.0, 10.0), Style.filled(Color.Black))
                },
            )

        assertTrue(bytes.size > 100, "png too small: ${bytes.size}")
        assertEquals(0x89.toByte(), bytes[0])
        assertEquals('P'.code.toByte(), bytes[1])
        assertEquals('N'.code.toByte(), bytes[2])
        assertEquals('G'.code.toByte(), bytes[3])
    }
}
