package io.hugouwu.d3mons.scale

import io.hugouwu.d3mons.array.Extent
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BandScaleTest {
    private val letters = listOf("a", "b", "c")

    private fun assertClose(
        expected: Double,
        actual: Double,
        tolerance: Double = 1e-9,
    ) {
        assertTrue(abs(expected - actual) <= tolerance, "expected $expected, got $actual")
    }

    @Test
    fun dividesTheRangeIntoEqualBands() {
        val scale = Scales.band(letters, Extent(0.0, 120.0))

        assertClose(40.0, scale.step)
        assertClose(40.0, scale.bandwidth)
        assertClose(0.0, scale("a"))
        assertClose(40.0, scale("b"))
        assertClose(80.0, scale("c"))
    }

    @Test
    fun innerPaddingShrinksBandsWithoutMovingEdges() {
        val scale = Scales.band(letters, Extent(0.0, 120.0)).paddingInner(0.5)

        assertClose(48.0, scale.step)
        assertClose(24.0, scale.bandwidth)
        assertClose(0.0, scale("a"))
        assertClose(48.0, scale("b"))
        assertClose(96.0, scale("c"))
    }

    @Test
    fun paddingSetsInnerAndOuter() {
        val scale = Scales.band(letters, Extent(0.0, 120.0)).padding(0.5)
        val step = 120.0 / 3.5

        assertClose(step, scale.step)
        assertClose(step / 2.0, scale.bandwidth)
        assertClose((120.0 - step * 2.5) * 0.5, scale("a"))
    }

    @Test
    fun outerPaddingCentersTheBands() {
        val scale = Scales.band(letters, Extent(0.0, 120.0)).paddingOuter(0.5)

        assertClose(30.0, scale.step)
        assertClose(30.0, scale.bandwidth)
        assertClose(15.0, scale("a"))
        assertClose(45.0, scale("b"))
        assertClose(75.0, scale("c"))
    }

    @Test
    fun innerPaddingLeavesBandsInPlace() {
        val scale = Scales.band(letters, Extent(0.0, 120.0)).paddingInner(0.2)

        assertClose(120.0 / 2.8, scale.step)
        assertClose(120.0 / 2.8 * 0.8, scale.bandwidth)
        assertClose(0.0, scale("a"))
    }

    @Test
    fun alignMovesTheWholeRow() {
        val centred = Scales.band(letters, Extent(0.0, 120.0)).paddingOuter(0.5)
        val rightAligned = centred.align(1.0)

        assertClose(15.0, centred("a"))
        assertClose(30.0, rightAligned("a"))
        assertClose(60.0, rightAligned("b"))
    }

    @Test
    fun emptyDomainHasZeroGeometry() {
        val scale = Scales.band(emptyList<String>(), Extent(0.0, 120.0))

        assertClose(0.0, scale.step)
        assertClose(0.0, scale.bandwidth)
        assertNull(scale.nearest(10.0))
    }

    @Test
    fun unknownKeysThrow() {
        val scale = Scales.band(letters, Extent(0.0, 120.0))

        assertFailsWith<IllegalArgumentException> { scale("d") }
    }

    @Test
    fun duplicateKeysAreRejected() {
        assertFailsWith<IllegalArgumentException> {
            Scales.band(listOf("a", "a"), Extent(0.0, 120.0))
        }
    }

    @Test
    fun nearestClampsToTheDomain() {
        val scale = Scales.band(letters, Extent(0.0, 120.0))

        assertEquals("a", scale.nearest(-50.0))
        assertEquals("b", scale.nearest(50.0))
        assertEquals("c", scale.nearest(1000.0))
    }

    @Test
    fun configurationMethodsReturnCopies() {
        val base = Scales.band(letters, Extent(0.0, 120.0))
        val padded = base.padding(0.25)

        assertClose(0.0, base.paddingInner)
        assertClose(0.25, padded.paddingInner)
        assertClose(0.25, padded.paddingOuter)
    }
}
