package io.hugouwu.d3mons.render

import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.geometry.Affine
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.geometry.Rect
import io.hugouwu.d3mons.geometry.path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SceneTest {
    @Test
    fun autoIdsAreNegativeAndNeverCollideWithCallerIds() {
        val scene =
            scene(100.0, 100.0) {
                text("title", Point(0.0, 10.0), TextStyle(size = 10.0))
                circle(Point(10.0, 10.0), 5.0, Style.filled(Color.Black), id = NodeId(0))
                circle(Point(90.0, 90.0), 5.0, Style.filled(Color.Black))
            }

        assertEquals(NodeId(-1), (scene.nodes[0] as TextNode).id)
        assertEquals(NodeId(0), (scene.nodes[1] as PathNode).id)
        assertEquals(NodeId(-2), (scene.nodes[2] as PathNode).id)
        assertEquals(1, scene.hitIndex.size)
    }

    @Test
    fun duplicateExplicitIdsAreRejected() {
        assertFailsWith<IllegalArgumentException> {
            scene(100.0, 100.0) {
                circle(Point(10.0, 10.0), 5.0, Style.filled(Color.Black), id = NodeId(1))
                circle(Point(20.0, 10.0), 5.0, Style.filled(Color.Black), id = NodeId(1))
            }
        }
    }

    @Test
    fun filledDecorationIsNotHitTestable() {
        val scene =
            scene(100.0, 100.0) {
                path(
                    path { rect(Rect(0.0, 0.0, 100.0, 100.0)) },
                    Style.filled(Color.Black.withAlpha(0.2)),
                )
            }

        assertEquals(0, scene.hitIndex.size)
        assertNull(scene.hitIndex.at(50.0, 50.0))
    }

    @Test
    fun decorationDoesNotStealMarkerHits() {
        // Regression: a filled area under a line chart used to register itself as a hit region,
        // so every pointer position inside the plot reported the area''s node id.
        val scene =
            scene(100.0, 100.0) {
                path(
                    path { rect(Rect(0.0, 0.0, 100.0, 100.0)) },
                    Style.filled(Color.Black.withAlpha(0.2)),
                )
                circle(Point(50.0, 50.0), 5.0, Style.filled(Color.Black), id = NodeId(3))
            }

        assertEquals(NodeId(3), scene.hitIndex.at(50.0, 50.0))
        assertNull(scene.hitIndex.at(10.0, 10.0))
    }

    @Test
    fun allocateIdGivesCollisionFreeCallerIds() {
        val scene =
            scene(100.0, 100.0) {
                val first = allocateId()
                val second = allocateId()
                circle(Point(10.0, 10.0), 5.0, Style.filled(Color.Black), id = first)
                circle(Point(90.0, 90.0), 5.0, Style.filled(Color.Black), id = second)
                assertEquals(NodeId(0), first)
                assertEquals(NodeId(1), second)
            }

        assertEquals(NodeId(1), scene.hitIndex.at(90.0, 90.0))
    }

    @Test
    fun hitIndexReturnsTopmostNode() {
        val scene =
            scene(100.0, 100.0) {
                circle(Point(50.0, 50.0), 20.0, Style.filled(Color.Black), id = NodeId(0))
                circle(Point(55.0, 50.0), 5.0, Style.filled(Color.White), id = NodeId(1))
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
                line(
                    Point(0.0, 0.0),
                    Point(100.0, 100.0),
                    Style.stroked(Color.Black),
                    id = NodeId(4),
                )
            }

        assertEquals(0, scene.hitIndex.size)
    }

    @Test
    fun groupTransformsReachHitRegions() {
        val scene =
            scene(100.0, 100.0) {
                group(groupTransform = Affine.translate(10.0, 20.0)) {
                    circle(Point.Zero, 5.0, Style.filled(Color.Black), id = NodeId(7))
                }
            }

        assertEquals(NodeId(7), scene.hitIndex.at(10.0, 20.0))
        assertNull(scene.hitIndex.at(0.0, 0.0))
    }

    @Test
    fun textRegistersItsMeasuredBoundsWhenNamed() {
        val scene =
            scene(200.0, 100.0) {
                text("hello", Point(20.0, 50.0), TextStyle(size = 10.0), id = NodeId(3))
            }

        assertEquals(NodeId(3), scene.hitIndex.at(30.0, 45.0))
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
