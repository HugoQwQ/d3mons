package io.hugouwu.d3mons.interpolate

import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.color.oklch
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InterpolatorsTest {
    @Test
    fun piecewiseHitsItsControlPoints() {
        val ramp = Interpolators.piecewise(listOf(Color.Black, Color.White), ColorSpace.Rgb)

        assertEquals(Color.Black, ramp(0.0))
        assertEquals(Color.White, ramp(1.0))
        assertEquals(128, ramp(0.5).red)
    }

    @Test
    fun listInterpolatesElementwise() {
        val interpolate = Interpolators.list(listOf(0.0, 10.0), listOf(10.0, 20.0))

        assertEquals(listOf(5.0, 15.0), interpolate(0.5))
    }

    @Test
    fun alphaInterpolatesAlongsideColour() {
        val interpolate = Interpolators.color(Color.rgba(0, 0, 0, 0.0), Color.rgba(0, 0, 0, 1.0))

        assertEquals(128, interpolate(0.5).alpha)
    }

    @Test
    fun discreteStepsWithoutBlending() {
        val interpolate = Interpolators.discrete(listOf("a", "b", "c"))

        assertEquals("a", interpolate(0.0))
        assertEquals("b", interpolate(0.4))
        assertEquals("c", interpolate(0.99))
    }

    @Test
    fun oklchTakesTheShortestHuePath() {
        val start = oklch(0.6, 0.1, 350.0)
        val end = oklch(0.6, 0.1, 10.0)
        val midpoint = Interpolators.color(start, end, ColorSpace.Oklch)(0.5)

        // 350 → 10 passes through 0, not through the far side of the wheel.
        assertEquals(oklch(0.6, 0.1, 0.0).toHex(), midpoint.toHex())
    }

    @Test
    fun numbersAndRoundsAreLinearAndHalfUp() {
        assertEquals(2.5, Interpolators.number(0.0, 10.0)(0.25))
        assertEquals(3.0, Interpolators.round(0.0, 10.0)(0.25))
        // Math.round breaks halves toward +infinity, so -2.5 rounds to -2.
        assertEquals(-2.0, Interpolators.round(0.0, -10.0)(0.25))
        assertTrue(abs(Interpolators.number(1.0, 2.0)(0.5) - 1.5) < 1e-12)
    }
}
