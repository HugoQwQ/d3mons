package io.hugouwu.d3mons.scale

/**
 * A function from a domain to a range.
 *
 * Scales are callable (`x(value)`), immutable, and carry everything needed to label an axis — tick
 * generation belongs to the scale, not to the axis.
 */
public interface Scale<in D, out R> {
    public operator fun invoke(value: D): R
}
