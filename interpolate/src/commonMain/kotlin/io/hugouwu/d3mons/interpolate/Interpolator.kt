package io.hugouwu.d3mons.interpolate

/** A function of normalized time `t`, in `[0, 1]`, producing a value. */
public fun interface Interpolator<out T> : (Double) -> T
