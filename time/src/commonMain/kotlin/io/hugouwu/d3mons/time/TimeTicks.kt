package io.hugouwu.d3mons.time

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

private const val SECOND_MS: Long = 1_000
private const val MINUTE_MS: Long = 60 * SECOND_MS
private const val HOUR_MS: Long = 60 * MINUTE_MS
private const val DAY_MS: Long = 24 * HOUR_MS
private const val WEEK_MS: Long = 7 * DAY_MS
private const val MONTH_MS: Long = 30 * DAY_MS
private const val YEAR_MS: Long = 365 * DAY_MS

private val E10 = sqrt(50.0)
private val E5 = sqrt(10.0)
private val E2 = sqrt(2.0)

private class TickInterval(
    val interval: TimeInterval,
    val step: Long,
    val duration: Long,
)

private val TICK_INTERVALS =
    listOf(
        TickInterval(TimeIntervals.second, 1, SECOND_MS),
        TickInterval(TimeIntervals.second, 5, 5 * SECOND_MS),
        TickInterval(TimeIntervals.second, 15, 15 * SECOND_MS),
        TickInterval(TimeIntervals.second, 30, 30 * SECOND_MS),
        TickInterval(TimeIntervals.minute, 1, MINUTE_MS),
        TickInterval(TimeIntervals.minute, 5, 5 * MINUTE_MS),
        TickInterval(TimeIntervals.minute, 15, 15 * MINUTE_MS),
        TickInterval(TimeIntervals.minute, 30, 30 * MINUTE_MS),
        TickInterval(TimeIntervals.hour, 1, HOUR_MS),
        TickInterval(TimeIntervals.hour, 3, 3 * HOUR_MS),
        TickInterval(TimeIntervals.hour, 6, 6 * HOUR_MS),
        TickInterval(TimeIntervals.hour, 12, 12 * HOUR_MS),
        TickInterval(TimeIntervals.day, 1, DAY_MS),
        TickInterval(TimeIntervals.day, 2, 2 * DAY_MS),
        TickInterval(TimeIntervals.week, 1, WEEK_MS),
        TickInterval(TimeIntervals.month, 1, MONTH_MS),
        TickInterval(TimeIntervals.month, 3, 3 * MONTH_MS),
        TickInterval(TimeIntervals.year, 1, YEAR_MS),
    )

/** Calendar tick generation: d3-time's `utcTicks` and `utcTickInterval`. */
public object TimeTicks {
    /** Roughly [count] round boundaries between [start] and [stop], inclusive of both ends. */
    public fun ticks(
        start: Instant,
        stop: Instant,
        count: Int,
    ): List<Instant> {
        require(count > 0) { "count must be positive, was $count" }
        val reverse = stop < start
        val from = if (reverse) stop else start
        val to = if (reverse) start else stop

        val interval = tickInterval(from, to, count)
        val boundaries = interval?.range(from, to + 1.milliseconds) ?: emptyList()
        return if (reverse) boundaries.reversed() else boundaries
    }

    /** The interval d3 would choose for this span and tick count. */
    public fun tickInterval(
        start: Instant,
        stop: Instant,
        count: Int,
    ): TimeInterval? =
        tickIntervalFor(
            (stop - start).inWholeMilliseconds,
            start.toEpochMilliseconds(),
            stop.toEpochMilliseconds(),
            count,
        )

    internal fun tickIntervalFor(
        spanMillis: Long,
        startMillis: Long,
        stopMillis: Long,
        count: Int,
    ): TimeInterval? {
        if (count <= 0) return null
        val target = abs(spanMillis.toDouble()) / count
        val index = TICK_INTERVALS.indexOfFirst { it.duration > target }

        if (index < 0) {
            val step =
                tickStep(startMillis / YEAR_MS.toDouble(), stopMillis / YEAR_MS.toDouble(), count)
            return TimeIntervals.year.every(maxOf(1L, step.toLong()))
        }
        if (index == 0) {
            val step = maxOf(1.0, tickStep(startMillis.toDouble(), stopMillis.toDouble(), count))
            return TimeIntervals.millisecond.every(step.toLong())
        }

        val previous = TICK_INTERVALS[index - 1]
        val current = TICK_INTERVALS[index]
        val chosen =
            if (target / previous.duration < current.duration / target) previous else current
        return chosen.interval.every(chosen.step)
    }
}

/** d3-array's `tickStep`: a 1, 2, 5 × 10ⁿ step covering the span in about [count] steps. */
internal fun tickStep(
    start: Double,
    stop: Double,
    count: Int,
): Double {
    val step0 = abs(stop - start) / maxOf(0, count)
    if (step0 == 0.0 || !step0.isFinite()) return 0.0
    val step1 = 10.0.pow(floor(log10(step0)))
    return when {
        step0 / step1 >= E10 -> step1 * 10.0
        step0 / step1 >= E5 -> step1 * 5.0
        step0 / step1 >= E2 -> step1 * 2.0
        else -> step1
    }
}
