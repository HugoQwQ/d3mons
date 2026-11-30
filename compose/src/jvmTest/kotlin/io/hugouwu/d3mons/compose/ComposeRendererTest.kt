package io.hugouwu.d3mons.compose

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.renderComposeScene
import androidx.compose.ui.unit.dp
import io.hugouwu.d3mons.array.Extent
import io.hugouwu.d3mons.axis.Axes
import io.hugouwu.d3mons.axis.axis
import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.geometry.Rect
import io.hugouwu.d3mons.render.Paint
import io.hugouwu.d3mons.render.Scene
import io.hugouwu.d3mons.render.Style
import io.hugouwu.d3mons.render.TextStyle
import io.hugouwu.d3mons.render.scene
import io.hugouwu.d3mons.scale.Scales
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap

/**
 * Renders the `Chart` composable headlessly into a Skia image and checks pixels, so the Compose
 * draw path is verified in CI without a window.
 */
class ComposeRendererTest {
    private val scene = buildScene()

    private fun buildScene(): Scene {
        val x = Scales.linear(Extent(0.0, 10.0), Extent(40.0, 180.0))
        val y = Scales.linear(Extent(0.0, 10.0), Extent(90.0, 20.0))
        return scene(200.0, 110.0, background = Paint.Solid(Color.White)) {
            rect(Rect.of(10.0, 10.0, 30.0, 15.0), Style.filled(Color.parse("#ff0000")!!))
            path(
                io.hugouwu.d3mons.geometry.path {
                    moveTo(x(0.0), y(0.0))
                    lineTo(x(5.0), y(5.0))
                    lineTo(x(10.0), y(10.0))
                },
                Style.stroked(Color.parse("#0000ff")!!, width = 2.0),
            )
            text("d3mons", Point(10.0, 100.0), TextStyle(size = 12.0), color = Color.Black)
            axis(Axes.bottom(x).ticks(2), at = 90.0)
        }
    }

    private fun raster(
        width: Int = 200,
        height: Int = 110,
    ): Bitmap =
        Bitmap.makeFromImage(
            renderComposeScene(width = width, height = height) {
                Chart(scene, androidx.compose.ui.Modifier.size(200.dp, 110.dp))
            },
        )

    @Test
    fun drawsSceneBackgroundAndShapes() {
        val bitmap = raster()

        assertEquals(0xFFFF0000.toInt(), bitmap.getColor(20, 17))
        assertEquals(0xFFFFFFFF.toInt(), bitmap.getColor(150, 15))
    }

    @Test
    fun drawsStrokedLines() {
        val bitmap = raster()
        var blue = 0
        for (px in 40..180) {
            for (py in 20..90) {
                val pixel = bitmap.getColor(px, py)
                if ((pixel and 0xFF) > 200 && ((pixel ushr 16) and 0xFF) < 80) blue++
            }
        }
        assertTrue(blue > 10, "expected blue stroke pixels, found $blue")
    }

    @Test
    fun drawsText() {
        val bitmap = raster()
        var dark = 0
        for (px in 8..70) {
            for (py in 88..106) {
                val pixel = bitmap.getColor(px, py)
                if (((pixel ushr 16) and 0xFF) < 100) dark++
            }
        }
        assertTrue(dark > 5, "expected glyph pixels, found $dark")
    }
}
