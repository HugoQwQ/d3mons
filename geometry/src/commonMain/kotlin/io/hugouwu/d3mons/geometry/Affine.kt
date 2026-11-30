package io.hugouwu.d3mons.geometry

import kotlin.math.cos
import kotlin.math.sin

/**
 * A 2D affine transform, in the same six-value layout as SVG's `matrix(a b c d e f)`:
 * ```
 * | a c e |
 * | b d f |
 * | 0 0 1 |
 * ```
 */
public data class Affine(
    val a: Double,
    val b: Double,
    val c: Double,
    val d: Double,
    val e: Double,
    val f: Double,
) {
    /** Returns the transform that applies [other] first, then this one. */
    public operator fun times(other: Affine): Affine =
        Affine(
            a = a * other.a + c * other.b,
            b = b * other.a + d * other.b,
            c = a * other.c + c * other.d,
            d = b * other.c + d * other.d,
            e = a * other.e + c * other.f + e,
            f = b * other.e + d * other.f + f,
        )

    public fun map(point: Point): Point =
        Point(a * point.x + c * point.y + e, b * point.x + d * point.y + f)

    public fun map(rect: Rect): Rect {
        val p0 = map(Point(rect.left, rect.top))
        val p1 = map(Point(rect.right, rect.top))
        val p2 = map(Point(rect.right, rect.bottom))
        val p3 = map(Point(rect.left, rect.bottom))
        return Rect(
            left = minOf(p0.x, p1.x, p2.x, p3.x),
            top = minOf(p0.y, p1.y, p2.y, p3.y),
            right = maxOf(p0.x, p1.x, p2.x, p3.x),
            bottom = maxOf(p0.y, p1.y, p2.y, p3.y),
        )
    }

    public companion object {
        public val Identity: Affine = Affine(1.0, 0.0, 0.0, 1.0, 0.0, 0.0)

        public fun translate(dx: Double, dy: Double): Affine = Affine(1.0, 0.0, 0.0, 1.0, dx, dy)

        public fun scale(sx: Double, sy: Double = sx): Affine = Affine(sx, 0.0, 0.0, sy, 0.0, 0.0)

        /** Rotates clockwise on screen, because y grows downward. */
        public fun rotate(degrees: Double): Affine {
            val radians = degrees * kotlin.math.PI / 180.0
            val cos = cos(radians)
            val sin = sin(radians)
            return Affine(cos, sin, -sin, cos, 0.0, 0.0)
        }
    }
}
