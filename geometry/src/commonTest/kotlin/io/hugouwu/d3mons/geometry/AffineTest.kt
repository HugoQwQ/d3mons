package io.hugouwu.d3mons.geometry

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AffineTest {
    @Test
    fun identityMapsPointsUnchanged() {
        assertEquals(Point(3.0, -4.0), Affine.Identity.map(Point(3.0, -4.0)))
    }

    @Test
    fun compositionAppliesRightThenLeft() {
        val scaled = Affine.scale(2.0).map(Point(1.0, 1.0))
        assertEquals(Point(2.0, 2.0), scaled)

        val translatedAndScaled =
            (Affine.translate(10.0, 20.0) * Affine.scale(2.0)).map(Point(1.0, 1.0))
        assertEquals(Point(12.0, 22.0), translatedAndScaled)
    }

    @Test
    fun rotationTurnsClockwiseOnScreen() {
        val rotated = Affine.rotate(90.0).map(Point(1.0, 0.0))
        assertTrue(abs(rotated.x) < 1e-12)
        assertTrue(abs(rotated.y - 1.0) < 1e-12)
    }

    @Test
    fun mapsRectAroundAllFourCorners() {
        val mapped = Affine.rotate(180.0).map(Rect(0.0, 0.0, 2.0, 4.0))
        assertTrue(abs(mapped.left + 2.0) < 1e-12)
        assertTrue(abs(mapped.top + 4.0) < 1e-12)
        assertTrue(abs(mapped.right) < 1e-12)
        assertTrue(abs(mapped.bottom) < 1e-12)
    }
}
