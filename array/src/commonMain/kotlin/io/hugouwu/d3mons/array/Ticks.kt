package io.hugouwu.d3mons.array

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sqrt

private val E10: Double = sqrt(50.0)
private val E5: Double = sqrt(10.0)
private val E2: Double = sqrt(2.0)

private class TickSpec(val i1: Double, val i2: Double, val increment: Double)

/**
 * d3's tick search: choose a step from 1, 2, 5 × 10ⁿ so that roughly `count` ticks land inside the
 * extent, then align the first and last tick inward.
 */
private fun tickSpec(
    start: Double,
    stop: Double,
    count: Double,
): TickSpec {
    val step = (stop - start) / maxOf(0.0, count)
    val power = floor(log10(step))
    val error = step / 10.0.pow(power)
    val factor =
        when {
            error >= E10 -> 10.0
            error >= E5 -> 5.0
            error >= E2 -> 2.0
            else -> 1.0
        }

    var i1: Double
    var i2: Double
    var increment: Double

    if (power < 0) {
        increment = 10.0.pow(-power) / factor
        i1 = round(start * increment)
        i2 = round(stop * increment)
        if (i1 / increment < start) i1 += 1.0
        if (i2 / increment > stop) i2 -= 1.0
        increment = -increment
    } else {
        increment = 10.0.pow(power) * factor
        i1 = round(start / increment)
        i2 = round(stop / increment)
        if (i1 * increment < start) i1 += 1.0
        if (i2 * increment > stop) i2 -= 1.0
    }

    if (i2 < i1 && count >= 0.5 && count < 2.0) return tickSpec(start, stop, count * 2.0)
    return TickSpec(i1, i2, increment)
}

/** Representative values inside `start until stop`, approximately `count` of them. */
public fun ticks(start: Double, stop: Double, count: Int = 10): List<Double> =
    ticks(start, stop, count.toDouble())

/** Representative values inside `start until stop`, approximately `count` of them. */
public fun ticks(start: Double, stop: Double, count: Double): List<Double> {
    if (!(count > 0.0) || !start.isFinite() || !stop.isFinite()) return emptyList()
    if (start == stop) return listOf(start)

    val reverse = stop < start
    val spec = if (reverse) tickSpec(stop, start, count) else tickSpec(start, stop, count)
    val n = spec.i2 - spec.i1 + 1.0
    if (n < 1.0) return emptyList()

    val result = ArrayList<Double>(n.toInt())
    var index = 0.0
    while (index < n) {
        val value =
            when {
                reverse && spec.increment < 0.0 -> (spec.i2 - index) / -spec.increment
                reverse -> (spec.i2 - index) * spec.increment
                spec.increment < 0.0 -> (spec.i1 + index) / -spec.increment
                else -> (spec.i1 + index) * spec.increment
            }
        result.add(value)
        index += 1.0
    }
    return result
}

/** The step between ticks: positive, or negative for sub-unit steps, or `0` when no step exists. */
public fun tickIncrement(start: Double, stop: Double, count: Int = 10): Double {
    if (!(count > 0) || !start.isFinite() || !stop.isFinite()) return 0.0
    return tickSpec(start, stop, count.toDouble()).increment
}

/** [extent] widened outward to tick boundaries, iterating until the step is stable. */
public fun nice(start: Double, stop: Double, count: Int = 10): Extent {
    var lower = start
    var upper = stop
    var previous = Double.NaN
    while (true) {
        val step = tickIncrement(lower, upper, count)
        if (step == previous || step == 0.0 || !step.isFinite()) return Extent(lower, upper)
        if (step > 0.0) {
            lower = floor(lower / step) * step
            upper = ceil(upper / step) * step
        } else {
            lower = ceil(lower * step) / step
            upper = floor(upper * step) / step
        }
        previous = step
    }
}
