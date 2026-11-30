package io.hugouwu.d3mons.scale

import io.hugouwu.d3mons.array.Extent
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContinuousScaleTest {
    private val x = Scales.linear(Extent(0.0, 720.0), Extent(0.0, 640.0))

    private fun assertClose(
        expected: Double,
        actual: Double,
        tolerance: Double = 1e-9,
    ) {
        assertTrue(abs(expected - actual) <= tolerance, "expected $expected, got $actual")
    }

    @Test
    fun mapsLinearly() {
        assertClose(0.0, x(0.0))
        assertClose(320.0, x(360.0))
        assertClose(640.0, x(720.0))
    }

    @Test
    fun mapsInvertedRangesForScreenY() {
        val y = Scales.linear(Extent(0.0, 10.0), Extent(320.0, 0.0))

        assertClose(320.0, y(0.0))
        assertClose(160.0, y(5.0))
        assertClose(0.0, y(10.0))
        assertClose(5.0, y.invert(160.0))
    }

    @Test
    fun extrapolatesByDefaultAndClampsOnRequest() {
        val scale = Scales.linear(Extent(0.0, 10.0), Extent(0.0, 100.0))

        assertClose(200.0, scale(20.0))
        assertClose(100.0, scale.clamp()(20.0))
        assertClose(-50.0, scale(-5.0))
        assertClose(0.0, scale.clamp()(-5.0))
    }

    @Test
    fun invertRoundTrips() {
        for (value in listOf(-10.0, 0.0, 123.456, 720.0, 1000.0)) {
            assertClose(value, x.invert(x(value)), 1e-9)
        }
    }

    @Test
    fun niceWidensDomainAndKeepsDirection() {
        val niced = Scales.linear(Extent(0.5, 9.5), Extent(0.0, 100.0)).nice(5)
        assertEquals(Extent(0.0, 10.0), niced.domain)

        val reversed = Scales.linear(Extent(9.5, 0.5), Extent(0.0, 100.0)).nice(5)
        assertEquals(Extent(10.0, 0.0), reversed.domain)
    }

    @Test
    fun degenerateDomainCollapsesToRangeStart() {
        val flat = Scales.linear(Extent(5.0, 5.0), Extent(10.0, 20.0))

        assertClose(10.0, flat(5.0))
        assertClose(10.0, flat(100.0))
        assertClose(5.0, flat.invert(20.0))
    }

    @Test
    fun nonFiniteInputYieldsNaN() {
        assertTrue(x(Double.NaN).isNaN())
        assertTrue(x.invert(Double.POSITIVE_INFINITY).isNaN())
        assertFalse(x.bandwidth > 0.0)
    }

    @Test
    fun configurationMethodsReturnCopies() {
        val clamped = x.clamp()
        assertFalse(x.isClamped)
        assertTrue(clamped.isClamped)
        assertEquals(Extent(0.0, 720.0), clamped.domain)
    }

    @Test
    fun ticksComeFromTheDomain() {
        assertEquals(listOf(0.0, 200.0, 400.0, 600.0), x.ticks(3))
    }

    @Test
    fun rejectsNonFiniteConfiguration() {
        assertFailsWith<IllegalArgumentException> {
            Scales.linear(Extent(Double.NaN, 1.0), Extent(0.0, 1.0))
        }
    }
}
