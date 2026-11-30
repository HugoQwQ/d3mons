package io.hugouwu.d3mons.array

/**
 * Two ordered endpoints: a domain, a range, or any pair of numbers.
 *
 * [start] and [end] keep the order they were given, so an inverted range (`320..0`) is expressible;
 * [min] and [max] give the ordered view.
 */
public data class Extent(val start: Double, val end: Double) {
    public val min: Double
        get() = minOf(start, end)

    public val max: Double
        get() = maxOf(start, end)

    /** Signed: negative for an inverted extent. */
    public val span: Double
        get() = end - start

    public val isReversed: Boolean
        get() = start > end

    public fun contains(value: Double): Boolean = value >= min && value <= max

    public fun reversed(): Extent = Extent(end, start)

    public fun normalized(): Extent = Extent(min, max)

    override fun toString(): String = "[$start, $end]"
}

/** The extent of [values], ignoring non-finite numbers; `null` when nothing finite remains. */
public fun extent(values: Iterable<Double>): Extent? {
    var min = Double.POSITIVE_INFINITY
    var max = Double.NEGATIVE_INFINITY
    for (value in values) {
        if (!value.isFinite()) continue
        if (value < min) min = value
        if (value > max) max = value
    }
    return if (min <= max) Extent(min, max) else null
}

/**
 * The extent of [value] over [values], ignoring non-finite results; `null` when nothing finite
 * remains.
 */
public inline fun <T> extent(values: Iterable<T>, value: (T) -> Double): Extent? {
    var min = Double.POSITIVE_INFINITY
    var max = Double.NEGATIVE_INFINITY
    for (item in values) {
        val result = value(item)
        if (!result.isFinite()) continue
        if (result < min) min = result
        if (result > max) max = result
    }
    return if (min <= max) Extent(min, max) else null
}
