package io.hugouwu.d3mons.svg

import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.geometry.Affine
import io.hugouwu.d3mons.geometry.PathBuilder
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.geometry.Rect
import io.hugouwu.d3mons.geometry.path
import io.hugouwu.d3mons.render.NodeId
import io.hugouwu.d3mons.render.Paint
import io.hugouwu.d3mons.render.Stop
import io.hugouwu.d3mons.render.Style
import io.hugouwu.d3mons.render.TextStyle
import io.hugouwu.d3mons.render.scene
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SvgTest {
    @Test
    fun serialisesAPathAndATextRun() {
        val scene =
            scene(100.0, 50.0, background = Paint.Solid(Color.White)) {
                path(
                    path { rect(Rect(0.0, 0.0, 10.0, 10.0)) },
                    Style.filled(Color.parse("#123456")!!),
                    id = NodeId(0),
                )
                text(
                    "hi",
                    Point(0.0, 20.0),
                    TextStyle(size = 10.0),
                    color = Color.Black,
                    id = NodeId(1),
                )
            }

        val expected =
            """
            <svg xmlns="http://www.w3.org/2000/svg" width="100" height="50" viewBox="0 0 100 50">
              <rect x="0" y="0" width="100" height="50" fill="#ffffff"/>
              <path d="M 0 0 L 10 0 L 10 10 L 0 10 Z" fill="#123456" data-id="0"/>
              <text x="0" y="20" font-family="sans-serif" font-size="10" fill="#000000" data-id="1">hi</text>
            </svg>
            """
                .trimIndent() + "\n"

        assertEquals(expected, Svg.serialize(scene))
    }

    @Test
    fun emitsGradientsAndGroupsInPaintOrder() {
        val gradient =
            Paint.LinearGradient(
                stops = listOf(Stop(0.0, Color.White), Stop(1.0, Color.Black)),
                from = Point(0.0, 0.0),
                to = Point(0.0, 10.0),
            )
        val scene =
            scene(100.0, 100.0) {
                group(groupTransform = Affine.translate(5.0, 5.0), opacity = 0.5) {
                    path(
                        PathBuilder().apply { circle(Point.Zero, 10.0) }.build(),
                        Style(fill = gradient),
                    )
                }
            }

        val svg = Svg.serialize(scene)

        assertTrue(svg.contains("<defs>"), svg)
        assertTrue(
            svg.contains("<linearGradient id=\"gradient0\" gradientUnits=\"userSpaceOnUse\""),
        )
        assertTrue(svg.contains("<stop offset=\"0\" stop-color=\"#ffffff\"/>"), svg)
        assertTrue(svg.contains("<stop offset=\"1\" stop-color=\"#000000\"/>"), svg)
        assertTrue(
            svg.contains("<g transform=\"matrix(1 0 0 1 5 5)\" opacity=\"0.5\" data-id=\"-1\">"),
            svg,
        )
        assertTrue(svg.contains("fill=\"url(#gradient0)\""), svg)
    }

    @Test
    fun emitsClipPathsBeforeTheirUse() {
        val scene =
            scene(100.0, 100.0) {
                group(clip = path { rect(Rect(0.0, 0.0, 50.0, 50.0)) }) {
                    path(path { rect(Rect(0.0, 0.0, 100.0, 100.0)) }, Style.filled(Color.Black))
                }
            }

        val svg = Svg.serialize(scene)
        val defsAt = svg.indexOf("<defs>")
        val clipAt = svg.indexOf("<clipPath id=\"clip0\">")
        val useAt = svg.indexOf("clip-path=\"url(#clip0)\"")

        assertTrue(defsAt in 0 until clipAt)
        assertTrue(clipAt < useAt)
    }

    @Test
    fun reusesOneDefinitionForTheSamePaint() {
        val color = Paint.Solid(Color.White)
        val scene =
            scene(100.0, 100.0) {
                rect(Rect(0.0, 0.0, 10.0, 10.0), Style(fill = color))
                rect(Rect(20.0, 0.0, 30.0, 10.0), Style(fill = color))
            }

        val svg = Svg.serialize(scene)
        assertEquals(2, svg.split("fill=\"#ffffff\"").size - 1)
        assertTrue(!svg.contains("<defs>"))
    }

    @Test
    fun escapesText() {
        val scene = scene(100.0, 20.0) { text("<a & b>", Point(0.0, 15.0), TextStyle(size = 10.0)) }

        assertTrue(Svg.serialize(scene).contains("&lt;a &amp; b&gt;"))
    }
}
