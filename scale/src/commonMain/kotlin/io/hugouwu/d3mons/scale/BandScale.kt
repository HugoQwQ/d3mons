package io.hugouwu.d3mons.scale

import io.hugouwu.d3mons.array.Extent
import kotlin.math.roundToInt

/**
 * A discrete scale with a [bandwidth] per key: `x(key)` returns the left edge of that key's band.
 *
 * Unknown keys throw instead of yielding `NaN`, so a typo in a category surfaces at the call site.
 */
public class BandScale<K>
internal constructor(
    public val domain: List<K>,
    public val range: Extent,
    public val paddingInner: Double = 0.0,
    public val paddingOuter: Double = 0.0,
    public val align: Double = 0.5,
) : Scale<K, Double> {
    private val index: Map<K, Int>

    /** Distance between the left edges of adjacent bands. */
    public val step: Double

    /** Width of one band after inner padding. */
    public val bandwidth: Double

    private val offset: Double

    init {
        require(paddingInner in 0.0..1.0) { "paddingInner must be in [0, 1], was $paddingInner" }
        require(paddingOuter >= 0.0) { "paddingOuter must be >= 0, was $paddingOuter" }
        require(align in 0.0..1.0) { "align must be in [0, 1], was $align" }
        val duplicates = domain.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        require(duplicates.isEmpty()) { "domain contains duplicate keys: $duplicates" }

        index = domain.withIndex().associate { it.value to it.index }
        val count = domain.size
        step =
            if (count == 0) 0.0
            else range.span / maxOf(1.0, count - paddingInner + 2.0 * paddingOuter)
        offset = range.start + (range.span - step * (count - paddingInner)) * align
        bandwidth = step * (1.0 - paddingInner)
    }

    override fun invoke(value: K): Double {
        val position =
            index[value]
                ?: throw IllegalArgumentException("value is not in the band domain: $value")
        return offset + step * position
    }

    /** The key whose band is closest to [pixel], clamped to the domain. */
    public fun nearest(pixel: Double): K? {
        if (domain.isEmpty()) return null
        val position = ((pixel - offset) / step).roundToInt().coerceIn(0, domain.lastIndex)
        return domain[position]
    }

    public fun padding(value: Double): BandScale<K> = BandScale(domain, range, value, value, align)

    public fun paddingInner(value: Double): BandScale<K> =
        BandScale(domain, range, value, paddingOuter, align)

    public fun paddingOuter(value: Double): BandScale<K> =
        BandScale(domain, range, paddingInner, value, align)

    public fun align(value: Double): BandScale<K> =
        BandScale(domain, range, paddingInner, paddingOuter, value)
}
