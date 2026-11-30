package io.hugouwu.d3mons.geometry

/**
 * A position in user space: logical pixels, y down, origin top-left.
 *
 * Coordinates are `Double` everywhere in the public API; packed `Float` storage is a backend
 * detail.
 */
public data class Point(val x: Double, val y: Double) {
    public operator fun plus(other: Point): Point = Point(x + other.x, y + other.y)

    public operator fun minus(other: Point): Point = Point(x - other.x, y - other.y)

    public operator fun times(factor: Double): Point = Point(x * factor, y * factor)

    public companion object {
        public val Zero: Point = Point(0.0, 0.0)
    }
}
