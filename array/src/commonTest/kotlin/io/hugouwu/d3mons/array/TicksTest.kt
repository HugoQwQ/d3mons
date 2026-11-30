package io.hugouwu.d3mons.array

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TicksTest {
    private fun assertTicks(
        expected: List<Double>,
        actual: List<Double>,
    ) {
        assertEquals(expected.size, actual.size, "expected $expected, got $actual")
        for (index in expected.indices) {
            assertTrue(
                abs(expected[index] - actual[index]) < 1e-9,
                "tick $index: expected $expected, got $actual",
            )
        }
    }

    @Test
    fun ticksAtIntegerSteps() {
        assertTicks(listOf(0.0, 2.0, 4.0, 6.0, 8.0, 10.0), ticks(0.0, 10.0, 5))
    }

    @Test
    fun ticksAtSubUnitSteps() {
        assertTicks(listOf(0.0, 0.2, 0.4, 0.6, 0.8, 1.0), ticks(0.0, 1.0, 5))
    }

    @Test
    fun ticksDescendForInvertedExtents() {
        assertTicks(listOf(10.0, 8.0, 6.0, 4.0, 2.0, 0.0), ticks(10.0, 0.0, 5))
    }

    @Test
    fun tickIncrementMatchesD3() {
        assertEquals(2.0, tickIncrement(0.0, 10.0, 5))
        assertEquals(10.0, tickIncrement(0.0, 100.0, 10))
        assertEquals(-5.0, tickIncrement(0.0, 1.0, 5))
    }

    @Test
    fun niceWidensToTickBoundaries() {
        assertEquals(Extent(0.0, 10.0), nice(0.5, 9.5, 5))
        assertEquals(Extent(0.0, 100.0), nice(3.0, 97.0, 10))
    }

    @Test
    fun degenerateExtentYieldsSingleTick() {
        assertEquals(listOf(5.0), ticks(5.0, 5.0, 5))
    }

    @Test
    fun nonPositiveCountYieldsNoTicks() {
        assertTrue(ticks(0.0, 10.0, 0).isEmpty())
        assertTrue(ticks(0.0, 10.0, -3).isEmpty())
    }

    @Test
    fun extentIgnoresNonFiniteValues() {
        assertEquals(
            Extent(1.0, 3.0),
            extent(listOf(Double.NaN, 1.0, Double.POSITIVE_INFINITY, 3.0)),
        )
        assertNull(extent(listOf(Double.NaN)))
    }

    @Test
    fun extentOfSelector() {
        val rows = listOf(1.5, 2.5, 0.5)
        assertEquals(Extent(1.0, 5.0), extent(rows) { it * 2.0 })
    }

    @Test
    fun invertedExtentKeepsOrder() {
        val extent = Extent(320.0, 0.0)
        assertTrue(extent.isReversed)
        assertEquals(0.0, extent.min)
        assertEquals(320.0, extent.max)
        assertEquals(-320.0, extent.span)
    }
}
