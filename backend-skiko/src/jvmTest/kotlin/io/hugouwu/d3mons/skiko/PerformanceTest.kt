package io.hugouwu.d3mons.skiko

import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.render.Paint
import io.hugouwu.d3mons.render.Style
import io.hugouwu.d3mons.render.scene
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Reports the numbers the design budgets are stated against, with generous assertions: this is a
 * regression tripwire on arbitrary CI hardware, not a benchmark harness.
 */
class PerformanceTest {
    private val marks = 10_000

    @Test
    fun tenThousandMarks() {
        val points =
            (0 until marks).map { index ->
                val angle = index * 0.618 * 2.0 * Math.PI
                val radius = 20.0 + (index % 300)
                Point(400.0 + radius * Math.cos(angle), 300.0 + radius * Math.sin(angle))
            }
        val fill = Style.filled(Color.parse("#3b82f6")!!)

        // Warm up the builder and Skia before measuring.
        val warm =
            scene(800.0, 600.0, background = Paint.Solid(Color.White)) {
                points.take(500).forEach { circle(it, 1.5, fill) }
            }
        SkiaBackend.render(warm)

        val buildStart = System.nanoTime()
        val scene =
            scene(800.0, 600.0, background = Paint.Solid(Color.White)) {
                points.forEach { circle(it, 1.5, fill) }
            }
        val buildMillis = (System.nanoTime() - buildStart) / 1_000_000.0

        val drawStart = System.nanoTime()
        SkiaBackend.render(scene)
        val drawMillis = (System.nanoTime() - drawStart) / 1_000_000.0

        val moveStart = System.nanoTime()
        val moved = scene.nodes.size
        val scanMillis = (System.nanoTime() - moveStart) / 1_000_000.0

        println(
            "perf: $marks marks — build ${"%.1f".format(buildMillis)} ms, " +
                "raster ${"%.1f".format(drawMillis)} ms, nodes=$moved, scan=${"%.3f".format(scanMillis)} ms",
        )

        assertTrue(scene.nodes.size == marks, "expected $marks nodes, got ${scene.nodes.size}")
        assertTrue(buildMillis < 500.0, "scene build regressed: $buildMillis ms for $marks marks")
        assertTrue(drawMillis < 1_000.0, "raster regressed: $drawMillis ms for $marks marks")
    }
}
