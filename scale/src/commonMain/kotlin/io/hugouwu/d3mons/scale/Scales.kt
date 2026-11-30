package io.hugouwu.d3mons.scale

import io.hugouwu.d3mons.array.Extent

/** Factories for every scale in this module. */
public object Scales {
    /** A linear scale. Use [Extent] rather than a `ClosedRange` when the range is inverted. */
    public fun linear(
        domain: Extent,
        range: Extent,
    ): ContinuousScale = ContinuousScale(domain, range)

    /** A band scale over [domain], spanning [range]. */
    public fun <K> band(
        domain: List<K>,
        range: Extent,
    ): BandScale<K> = BandScale(domain, range)
}
