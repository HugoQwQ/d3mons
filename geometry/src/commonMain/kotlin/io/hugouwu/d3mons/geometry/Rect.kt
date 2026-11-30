package io.hugouwu.d3mons.geometry

/**
 * An axis-aligned rectangle in user space.
 *
 * Edges are ordered as given: [left] <= [right] and [top] <= [bottom] for every rectangle produced
 * by this library.
 */
public data class Rect(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double,
) {
    public val width: Double
        get() = right - left

    public val height: Double
        get() = bottom - top

    public val center: Point
        get() = Point((left + right) / 2.0, (top + bottom) / 2.0)

    public fun contains(point: Point): Boolean =
        point.x >= left && point.x <= right && point.y >= top && point.y <= bottom

    public fun union(other: Rect): Rect =
        Rect(
            left = minOf(left, other.left),
            top = minOf(top, other.top),
            right = maxOf(right, other.right),
            bottom = maxOf(bottom, other.bottom),
        )

    public fun padded(amount: Double): Rect =
        Rect(left - amount, top - amount, right + amount, bottom + amount)

    public companion object {
        public fun of(left: Double, top: Double, width: Double, height: Double): Rect =
            Rect(left, top, left + width, top + height)

        public val Empty: Rect = Rect(0.0, 0.0, 0.0, 0.0)
    }
}
