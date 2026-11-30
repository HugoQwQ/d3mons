package io.hugouwu.d3mons.compose

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.renderComposeScene
import androidx.compose.ui.unit.dp
import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.geometry.Affine
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.geometry.Rect
import io.hugouwu.d3mons.render.Paint
import io.hugouwu.d3mons.render.Style
import io.hugouwu.d3mons.render.scene
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap

class TransformTest {
    private fun rasterOf(
        build: io.hugouwu.d3mons.render.SceneScope.() -> Unit,
    ): Bitmap =
        Bitmap.makeFromImage(
            renderComposeScene(width = 60, height = 60) {
                Chart(
                    scene(60.0, 60.0, background = Paint.Solid(Color.White), build = build),
                    Modifier.size(60.dp, 60.dp),
                )
            },
        )

    @Test
    fun translatesGroups() {
        val bitmap = rasterOf {
            group(groupTransform = Affine.translate(10.0, 10.0)) {
                rect(Rect.of(0.0, 0.0, 5.0, 5.0), Style.filled(Color.parse("#ff0000")!!))
            }
        }

        assertEquals(0xFFFF0000.toInt(), bitmap.getColor(12, 12))
        assertEquals(0xFFFFFFFF.toInt(), bitmap.getColor(2, 2))
    }

    @Test
    fun composesNestedTranslations() {
        val bitmap = rasterOf {
            group(groupTransform = Affine.translate(10.0, 0.0)) {
                group(groupTransform = Affine.translate(0.0, 10.0)) {
                    rect(Rect.of(0.0, 0.0, 5.0, 5.0), Style.filled(Color.parse("#0000ff")!!))
                }
            }
        }

        assertEquals(0xFF0000FF.toInt(), bitmap.getColor(12, 12))
    }

    @Test
    fun rotatesGroups() {
        // A 10x2 bar at y=0..2 rotated 90° lands on the y axis; translating +10 keeps it on canvas.
        val bitmap = rasterOf {
            group(groupTransform = Affine.translate(10.0, 0.0) * Affine.rotate(90.0)) {
                rect(Rect.of(20.0, 0.0, 30.0, 2.0), Style.filled(Color.parse("#00aa00")!!))
            }
        }

        assertEquals(0xFF00AA00.toInt(), bitmap.getColor(9, 25))
    }

    @Test
    fun appliesGroupOpacity() {
        val bitmap = rasterOf {
            group(groupTransform = Affine.translate(10.0, 10.0), opacity = 0.5) {
                rect(Rect.of(0.0, 0.0, 5.0, 5.0), Style.filled(Color.parse("#000000")!!))
            }
        }

        val pixel = bitmap.getColor(12, 12)
        val red = (pixel ushr 16) and 0xFF
        assertTrue(
            kotlin.math.abs(red - 127) <= 3,
            "expected half-opacity black, red channel was $red",
        )
    }

    @Test
    fun clipsGroups() {
        val bitmap = rasterOf {
            group(clip = io.hugouwu.d3mons.geometry.path { rect(Rect.of(0.0, 0.0, 5.0, 5.0)) }) {
                rect(Rect.of(0.0, 0.0, 40.0, 40.0), Style.filled(Color.parse("#ff0000")!!))
            }
        }

        assertEquals(0xFFFF0000.toInt(), bitmap.getColor(2, 2))
        assertEquals(0xFFFFFFFF.toInt(), bitmap.getColor(20, 20))
    }

    @Test
    fun pointIsUnchangedByNoOpGroup() {
        val bitmap = rasterOf {
            group { circle(Point(10.0, 10.0), 3.0, Style.filled(Color.parse("#ff0000")!!)) }
        }

        assertEquals(0xFFFF0000.toInt(), bitmap.getColor(10, 10))
    }
}
