package io.hugouwu.d3mons.render

import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.geometry.Affine
import io.hugouwu.d3mons.geometry.Point
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SceneTest {
    @Test
    fun assignsSequentialIdsInEmissionOrder() {
        val scene =
            scene(100.0, 100.0) {
                circle(Point(10.0, 10.0), 5.0, Style.filled(Color.Black))
                circle(Point(90.0, 90.0), 5.0, Style.filled(Color.Black))
            }

        assertEquals(NodeId(0), (scene.nodes[0] as PathNode).id)
        assertEquals(NodeId(1), (scene.nodes[1] as PathNode).id)
    }

    @Test
    fun hitIndexReturnsTopmostNode() {
        val scene =
            scene(100.0, 100.0) {
                circle(Point(50.0, 50.0), 20.0, Style.filled(Color.Black))
                circle(Point(55.0, 50.0), 5.0, Style.filled(Color.White))
            }

        assertEquals(NodeId(1), scene.hitIndex.at(55.0, 50.0))
        assertEquals(NodeId(0), scene.hitIndex.at(35.0, 50.0))
        assertNull(scene.hitIndex.at(0.0, 0.0))
        assertEquals(listOf(NodeId(1), NodeId(0)), scene.hitIndex.all(Point(55.0, 50.0)))
    }

    @Test
    fun strokeOnlyPathsAreNotHitRegions() {
        val scene =
            scene(100.0, 100.0) {
                line(Point(0.0, 0.0), Point(100.0, 100.0), Style.stroked(Color.Black))
            }

        assertEquals(0, scene.hitIndex.size)
    }

    @Test
    fun groupTransformsReachHitRegions() {
        val scene =
            scene(100.0, 100.0) {
                group(groupTransform = Affine.translate(10.0, 20.0)) {
                    circle(Point.Zero, 5.0, Style.filled(Color.Black))
                }
            }

        assertEquals(NodeId(1), scene.hitIndex.at(10.0, 20.0))
        assertNull(scene.hitIndex.at(0.0, 0.0))
    }

    @Test
    fun textRegistersItsMeasuredBounds() {
        val scene = scene(200.0, 100.0) { text("hello", Point(20.0, 50.0), TextStyle(size = 10.0)) }

        assertEquals(NodeId(0), scene.hitIndex.at(30.0, 45.0))
        assertNull(scene.hitIndex.at(150.0, 45.0))
    }

    @Test
    fun textAnchorsResolveIntoPositions() {
        val measurer = FixedWidthTextMeasurer(advanceRatio = 0.5)
        val style = TextStyle(size = 10.0)

        val middle = TextLayout.layout("abcd", style, measurer, Point(100.0, 10.0), Anchor.Middle)
        val end = TextLayout.layout("abcd", style, measurer, Point(100.0, 10.0), Anchor.End)

        assertEquals(90.0, middle.lines.single().x)
        assertEquals(80.0, end.lines.single().x)
        assertEquals(20.0, measurer.measure("abcd", style).advance)
    }

    @Test
    fun newlinesStackOnLineHeight() {
        val style = TextStyle(size = 10.0, lineHeight = 15.0)
        val block = TextLayout.layout("a\nb", style, FixedWidthTextMeasurer(), Point(0.0, 10.0))

        assertTrue(block.lines.size == 2)
        assertEquals(10.0, block.lines[0].baseline)
        assertEquals(25.0, block.lines[1].baseline)
    }
}
