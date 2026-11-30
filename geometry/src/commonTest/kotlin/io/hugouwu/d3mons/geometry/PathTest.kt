package io.hugouwu.d3mons.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PathTest {
    @Test
    fun emptyPathHasNoBounds() {
        val path = path {}
        assertTrue(path.isEmpty)
        assertNull(path.bounds)
    }

    @Test
    fun rectPathHasExactBounds() {
        val path = path { rect(Rect(0.0, 0.0, 10.0, 4.0)) }
        assertEquals(Rect(0.0, 0.0, 10.0, 4.0), path.bounds)
        assertEquals(5, path.verbCount())
    }

    @Test
    fun replayPreservesGeometry() {
        val original = path {
            moveTo(0.0, 0.0)
            lineTo(10.0, 0.0)
            cubicTo(12.0, 4.0, 12.0, 8.0, 10.0, 12.0)
            close()
        }
        val copy = path { original.writeTo(this) }

        assertEquals(original.bounds, copy.bounds)
        assertEquals(original.describe(), copy.describe())
    }

    @Test
    fun transformMapsEveryPoint() {
        val square = path { rect(Rect(0.0, 0.0, 10.0, 10.0)) }
        val moved = square.transform(Affine.translate(5.0, 7.0))

        assertEquals(Rect(5.0, 7.0, 15.0, 17.0), moved.bounds)
        assertTrue(moved.contains(Point(6.0, 8.0)))
        assertFalse(moved.contains(Point(1.0, 1.0)))
    }

    @Test
    fun containsHandlesCurves() {
        val disc = path { circle(Point.Zero, 10.0) }

        assertTrue(disc.contains(Point.Zero))
        assertTrue(disc.contains(Point(6.0, 6.0)))
        assertFalse(disc.contains(Point(8.0, 8.0)))
    }

    @Test
    fun closeReturnsToSubpathStart() {
        val triangle = path {
            moveTo(0.0, 0.0)
            lineTo(10.0, 0.0)
            lineTo(0.0, 10.0)
            close()
        }

        assertTrue(triangle.contains(Point(1.0, 1.0)))
        assertFalse(triangle.contains(Point(8.0, 8.0)))
    }

    private fun Path.verbCount(): Int {
        var count = 0
        val sink =
            object : PathSink {
                override fun moveTo(x: Double, y: Double) {
                    count++
                }

                override fun lineTo(x: Double, y: Double) {
                    count++
                }

                override fun quadTo(cx: Double, cy: Double, x: Double, y: Double) {
                    count++
                }

                override fun cubicTo(
                    c1x: Double,
                    c1y: Double,
                    c2x: Double,
                    c2y: Double,
                    x: Double,
                    y: Double,
                ) {
                    count++
                }

                override fun close() {
                    count++
                }
            }
        writeTo(sink)
        return count
    }

    private fun Path.describe(): List<String> {
        val commands = mutableListOf<String>()
        writeTo(
            object : PathSink {
                private fun num(value: Double): String =
                    if (value == value.toLong().toDouble()) value.toLong().toString()
                    else value.toString()

                override fun moveTo(x: Double, y: Double) {
                    commands += "M ${num(x)} ${num(y)}"
                }

                override fun lineTo(x: Double, y: Double) {
                    commands += "L ${num(x)} ${num(y)}"
                }

                override fun quadTo(cx: Double, cy: Double, x: Double, y: Double) {
                    commands += "Q ${num(cx)} ${num(cy)} ${num(x)} ${num(y)}"
                }

                override fun cubicTo(
                    c1x: Double,
                    c1y: Double,
                    c2x: Double,
                    c2y: Double,
                    x: Double,
                    y: Double,
                ) {
                    commands +=
                        "C ${num(c1x)} ${num(c1y)} ${num(c2x)} ${num(c2y)} ${num(x)} ${num(y)}"
                }

                override fun close() {
                    commands += "Z"
                }
            },
        )
        return commands
    }
}
