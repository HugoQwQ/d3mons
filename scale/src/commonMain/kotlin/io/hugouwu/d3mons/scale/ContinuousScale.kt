package io.hugouwu.d3mons.scale

import io.hugouwu.d3mons.array.Extent
import io.hugouwu.d3mons.array.nice
import io.hugouwu.d3mons.array.ticks

/**
 * A linear continuous scale.
 *
 * The transform is linear in this release; log, pow and symlog arrive as sibling scales behind the
 * same [Scale] interface rather than as a pluggable transform here.
 *
 * Every configuration method returns a copy, so a scale can be hoisted, shared and reused without
 * surprises.
 */
public class ContinuousScale
internal constructor(
    public val domain: Extent,
    public val range: Extent,
    public val isClamped: Boolean = false,
) : Scale<Double, Double> {
    init {
        require(domain.start.isFinite() && domain.end.isFinite()) {
            "domain must be finite, was $domain"
        }
        require(range.start.isFinite() && range.end.isFinite()) {
            "range must be finite, was $range"
        }
    }

    /** Continuous scales have no bands; present so callers can treat every x-scale the same way. */
    public val bandwidth: Double
        get() = 0.0

    override fun invoke(value: Double): Double {
        if (!value.isFinite()) return Double.NaN
        val d0 = domain.start
        val d1 = domain.end
        if (d0 == d1) return range.start
        var t = (value - d0) / (d1 - d0)
        if (isClamped) t = t.coerceIn(0.0, 1.0)
        return range.start + t * range.span
    }

    /** The inverse of [invoke]. */
    public fun invert(pixel: Double): Double {
        if (!pixel.isFinite()) return Double.NaN
        if (range.start == range.end) return domain.start
        var t = (pixel - range.start) / range.span
        if (isClamped) t = t.coerceIn(0.0, 1.0)
        return domain.start + t * domain.span
    }

    public fun domain(domain: Extent): ContinuousScale = ContinuousScale(domain, range, isClamped)

    public fun range(range: Extent): ContinuousScale = ContinuousScale(domain, range, isClamped)

    public fun clamp(enabled: Boolean = true): ContinuousScale =
        ContinuousScale(domain, range, enabled)

    /** Widens the domain outward to tick boundaries, preserving direction. */
    public fun nice(count: Int = 10): ContinuousScale {
        val niced = nice(domain.min, domain.max, count)
        val aligned = if (domain.isReversed) niced.reversed() else niced
        return domain(aligned)
    }

    public fun ticks(count: Int = 10): List<Double> = ticks(domain.min, domain.max, count)
}
