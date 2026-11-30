package io.hugouwu.d3mons.axis

import io.hugouwu.d3mons.array.Extent
import io.hugouwu.d3mons.render.Scene
import io.hugouwu.d3mons.render.scene
import io.hugouwu.d3mons.scale.Scales
import io.hugouwu.d3mons.svg.Svg
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AxisTest {
    private val x = Scales.linear(Extent(0.0, 100.0), Extent(0.0, 200.0))

    private fun sceneWith(block: io.hugouwu.d3mons.render.SceneScope.() -> Unit): Scene =
        scene(220.0, 120.0) { block() }

    @Test
    fun bottomAxisEmitsDomainLineTicksAndLabels() {
        val scene = sceneWith { axis(Axes.bottom(x).ticks(5), at = 100.0) }
        val svg = Svg.serialize(scene)

        // 6 ticks: 0, 20, 40, 60, 80, 100.
        assertEquals(6, svg.split("<text").size - 1)
        assertTrue(svg.contains(">0<"))
        assertTrue(svg.contains(">100<"))
        assertTrue(svg.contains("translate(0, 100)") || svg.contains("matrix(1 0 0 1 0 100)"))
    }

    @Test
    fun explicitTickValuesReplaceScaleTicks() {
        val scene = sceneWith { axis(Axes.bottom(x).tickValues(listOf(0.0, 50.0)), at = 100.0) }

        assertEquals(2, Svg.serialize(scene).split("<text").size - 1)
    }

    @Test
    fun formattingIsOverridable() {
        val scene = sceneWith {
            axis(Axes.bottom(x).ticks(1).format { "${it.toInt()}%" }, at = 100.0)
        }

        assertTrue(Svg.serialize(scene).contains(">100%<"))
    }

    @Test
    fun leftAxisAnchorsLabelsAtTheirEnd() {
        val scene = sceneWith { axis(Axes.left(x).ticks(2), at = 40.0) }
        val svg = Svg.serialize(scene)

        // Core resolves alignment into x positions, so the labels are left of the axis line.
        assertTrue(svg.contains("matrix(1 0 0 1 40 0)"), svg)
        assertTrue(svg.contains(">0<"), svg)
    }

    @Test
    fun bandAxisLabelsComeFromTheDomain() {
        val band = Scales.band(listOf("alpha", "beta"), Extent(0.0, 100.0))
        val scene = sceneWith { axis(Axes.bottom(band), at = 100.0) }
        val svg = Svg.serialize(scene)

        assertTrue(svg.contains(">alpha<"))
        assertTrue(svg.contains(">beta<"))
    }

    @Test
    fun labelIsPlacedAwayFromTheTicks() {
        val scene = sceneWith { axis(Axes.bottom(x).label("Temperature"), at = 100.0) }

        assertTrue(Svg.serialize(scene).contains(">Temperature<"))
    }
}
