package io.hugouwu.d3mons.svg

import io.hugouwu.d3mons.array.Extent
import io.hugouwu.d3mons.axis.Axes
import io.hugouwu.d3mons.axis.axis
import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.geometry.Affine
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.geometry.Rect
import io.hugouwu.d3mons.render.Paint
import io.hugouwu.d3mons.render.Scene
import io.hugouwu.d3mons.render.Style
import io.hugouwu.d3mons.render.TextStyle
import io.hugouwu.d3mons.render.scene
import io.hugouwu.d3mons.scale.Scales
import io.hugouwu.d3mons.shape.Curves
import io.hugouwu.d3mons.shape.Shapes
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Four whole charts serialised to SVG and diffed against committed goldens — the P2 exit criterion.
 *
 * Regenerate after an intentional change with `D3MONS_UPDATE_GOLDENS=1 ./gradlew
 * :backend-svg:jvmTest`, then read the SVG diff.
 */
class GalleryTest {
    @Test
    fun galleryMatchesGoldens() {
        val update = System.getenv("D3MONS_UPDATE_GOLDENS") == "1"
        val directory = File("src/jvmTest/resources/golden")

        for ((name, scene) in charts()) {
            val actual = Svg.serialize(scene)
            val golden = File(directory, "$name.svg")
            if (update) {
                golden.parentFile.mkdirs()
                golden.writeText(actual)
                continue
            }
            assertTrue(
                golden.exists(),
                "missing golden ${golden.path}; regenerate with D3MONS_UPDATE_GOLDENS=1",
            )
            assertEquals(golden.readText(), actual, "golden mismatch for $name")
        }
    }

    private fun charts(): List<Pair<String, Scene>> =
        listOf(
            "scatter" to scatterChart(),
            "line-area" to lineAreaChart(),
            "bars" to barChart(),
            "pie" to pieChart(),
        )

    private fun scatterChart(): Scene {
        val data =
            listOf(1 to 3, 2 to 5, 3 to 4, 4 to 7, 5 to 6, 6 to 9, 7 to 7, 8 to 8, 9 to 9, 10 to 6)
        val x = Scales.linear(Extent(0.0, 10.0), Extent(48.0, 616.0))
        val y = Scales.linear(Extent(0.0, 10.0), Extent(280.0, 24.0))

        return scene(640.0, 320.0, background = Paint.Solid(Color.White)) {
            for ((px, py) in data) {
                circle(
                    Point(x(px.toDouble()), y(py.toDouble())),
                    4.0,
                    Style.filled(Color.parse("#3b82f6")!!),
                )
            }
            axis(Axes.bottom(x).label("x"), at = 280.0)
            axis(Axes.left(y).label("y"), at = 48.0)
            text("scatter", Point(48.0, 16.0), TextStyle(size = 14.0))
        }
    }

    private fun lineAreaChart(): Scene {
        val data =
            listOf(
                1.0 to 3.0,
                2.0 to 6.0,
                3.0 to 4.5,
                4.0 to 8.0,
                5.0 to 5.5,
                6.0 to 9.5,
                7.0 to 8.5,
                8.0 to 7.0,
            )
        val x = Scales.linear(Extent(1.0, 8.0), Extent(48.0, 616.0))
        val y = Scales.linear(Extent(0.0, 10.0), Extent(280.0, 24.0))

        return scene(640.0, 320.0, background = Paint.Solid(Color.White)) {
            path(
                Shapes.area(data)
                    .x0 { x(it.first) }
                    .x1 { x(it.first) }
                    .y0 { y(0.0) }
                    .y1 { y(it.second) }
                    .curve(Curves.monotoneX)
                    .toPath(),
                Style.filled(Color.parse("#3b82f6")!!.withAlpha(0.25)),
            )
            path(
                Shapes.line(data)
                    .x { x(it.first) }
                    .y { y(it.second) }
                    .curve(Curves.monotoneX)
                    .toPath(),
                Style.stroked(Color.parse("#1d4ed8")!!, width = 2.0),
            )
            axis(Axes.bottom(x), at = 280.0)
            axis(Axes.left(y), at = 48.0)
            text("line + area", Point(48.0, 16.0), TextStyle(size = 14.0))
        }
    }

    private fun barChart(): Scene {
        val data =
            listOf("alpha" to 4.0, "beta" to 7.0, "gamma" to 5.0, "delta" to 9.0, "epsilon" to 3.0)
        val band = Scales.band(data.map { it.first }, Extent(56.0, 616.0)).padding(0.25)
        val y = Scales.linear(Extent(0.0, 10.0), Extent(280.0, 24.0))

        return scene(640.0, 320.0, background = Paint.Solid(Color.White)) {
            for ((category, value) in data) {
                rect(
                    Rect(band(category), y(value), band.bandwidth, y(0.0) - y(value)),
                    Style.filled(Color.parse("#10b981")!!),
                )
            }
            axis(Axes.bottom(band), at = 280.0)
            axis(Axes.left(y).ticks(5), at = 56.0)
            text("bars", Point(48.0, 16.0), TextStyle(size = 14.0))
        }
    }

    private fun pieChart(): Scene {
        val data = listOf("a" to 4.0, "b" to 3.0, "c" to 2.0, "d" to 1.0)
        val palette = listOf("#4e79a7", "#f28e2b", "#e15759", "#76b7b2").map { Color.parse(it)!! }
        val slices = Shapes.pie(data).value { it.second }.generate()
        val arc = Shapes.arc().innerRadius(40.0).outerRadius(110.0).padAngle(0.02)

        return scene(640.0, 320.0, background = Paint.Solid(Color.White)) {
            group(groupTransform = Affine.translate(320.0, 176.0)) {
                slices.forEachIndexed { index, slice ->
                    path(
                        arc.startAngle(slice.startAngle).endAngle(slice.endAngle).toPath(),
                        Style.filled(palette[index % palette.size]),
                    )
                }
            }
            text("pie", Point(48.0, 16.0), TextStyle(size = 14.0))
        }
    }
}
