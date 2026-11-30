package io.hugouwu.d3mons.shape

import io.hugouwu.d3mons.geometry.Path
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.geometry.Rect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ShapeTest {
    @Test
    fun arcCoversTheSector() {
        val sector = Shapes.arc().outerRadius(10.0).startAngle(0.0).endAngle(PI / 2.0).toPath()
        val bounds = sector.bounds ?: error("empty arc")

        // d3 angles start at twelve o'clock, so 0..pi/2 is the top-right quadrant.
        assertTrue(abs(bounds.left) < 1e-5, "left ${bounds.left}")
        assertTrue(abs(bounds.top + 10.0) < 1e-3, "top ${bounds.top}")
        assertTrue(abs(bounds.right - 10.0) < 1e-3, "right ${bounds.right}")
        assertTrue(abs(bounds.bottom) < 1e-5, "bottom ${bounds.bottom}")
        assertTrue(sector.contains(Point(2.0, -2.0)))
        assertTrue(!sector.contains(Point(-2.0, 2.0)))
    }

    @Test
    fun arcCentroidSitsAtMidAngle() {
        val centroid =
            Shapes.arc().innerRadius(10.0).outerRadius(20.0).startAngle(0.0).endAngle(PI).centroid()

        assertTrue(abs(centroid.x - 15.0) < 1e-9)
        assertTrue(abs(centroid.y) < 1e-9)
    }

    @Test
    fun pieSlicesFillTheCircle() {
        val slices = Shapes.pie(listOf(1.0, 1.0, 2.0)).value { it }.generate()

        assertEquals(3, slices.size)
        assertEquals(4.0, slices.sumOf { it.value })
        val largest = slices.first { it.value == 2.0 }
        assertEquals(0.0, largest.startAngle, 1e-12)
        assertEquals(0, largest.index)
        assertEquals(TAU, slices.maxOf { it.endAngle }, 1e-12)
    }

    @Test
    fun piePaddingShrinksEverySlice() {
        val padded = Shapes.pie(listOf(1.0, 1.0, 1.0, 1.0)).value { it }.padAngle(0.1).generate()

        // d3 reports the full pad angle per slice and subtracts it before dividing the circle.
        assertTrue(padded.all { it.padAngle == 0.1 })
        val sweep = (TAU - 4 * 0.1) / 4 + 0.1
        assertTrue(padded.all { abs(it.endAngle - it.startAngle - sweep) < 1e-9 })
    }

    @Test
    fun symbolsAreSizedByArea() {
        val circle = Shapes.symbol(Symbols.circle, 64.0).toPath()
        val r = kotlin.math.sqrt(64.0 / PI)
        val bounds = circle.bounds ?: error("empty symbol")

        assertTrue(bounds.width in (2 * r - 1e-3)..(2 * r + 1e-3), "width ${bounds.width}")
        assertTrue(bounds.contains(Point.Zero))
        assertTrue(!bounds.contains(Point(r + 1.0, 0.0)))
    }

    @Test
    fun squareSymbolIsCentred() {
        val bounds = Shapes.symbol(Symbols.square, 64.0).toPath().bounds ?: error("empty symbol")

        assertEquals(Rect(-4.0, -4.0, 4.0, 4.0), bounds)
    }

    @Test
    fun stackAccumulatesInOrder() {
        val series =
            Shapes.stack(listOf("a", "b")) { datum: Map<String, Double>, key: String ->
                    datum.getValue(key)
                }
                .generate(listOf(mapOf("a" to 1.0, "b" to 2.0), mapOf("a" to 3.0, "b" to 1.0)))

        assertEquals(0.0 to 1.0, series[0].spans[0].let { it.y0 to it.y1 })
        assertEquals(1.0 to 3.0, series[1].spans[0].let { it.y0 to it.y1 })
        assertEquals(3.0 to 4.0, series[1].spans[1].let { it.y0 to it.y1 })
    }

    @Test
    fun stackExpandNormalisesToUnitHeight() {
        val series =
            Shapes.stack(listOf("a", "b")) { datum: Map<String, Double>, key: String ->
                    datum.getValue(key)
                }
                .offset(StackOffset.Expand)
                .generate(listOf(mapOf("a" to 1.0, "b" to 3.0)))

        assertEquals(1.0, series.last().spans.single().y1, 1e-12)
        assertEquals(0.25, series.first().spans.single().y1, 1e-12)
    }

    @Test
    fun lineBreaksOnUndefinedPoints() {
        val data = listOf(Point(0.0, 0.0), Point(10.0, 10.0), null, Point(30.0, 30.0))
        val path =
            Shapes.line(data).x { it?.x ?: 0.0 }.y { it?.y ?: 0.0 }.defined { it != null }.toPath()

        assertEquals(2, moveCount(path))
    }

    private fun moveCount(path: Path): Int {
        var moves = 0
        path.writeTo(
            object : io.hugouwu.d3mons.geometry.PathSink {
                override fun moveTo(
                    x: Double,
                    y: Double,
                ) {
                    moves++
                }

                override fun lineTo(
                    x: Double,
                    y: Double,
                ) = Unit

                override fun quadTo(
                    cx: Double,
                    cy: Double,
                    x: Double,
                    y: Double,
                ) = Unit

                override fun cubicTo(
                    c1x: Double,
                    c1y: Double,
                    c2x: Double,
                    c2y: Double,
                    x: Double,
                    y: Double,
                ) = Unit

                override fun close() = Unit
            },
        )
        return moves
    }
}
