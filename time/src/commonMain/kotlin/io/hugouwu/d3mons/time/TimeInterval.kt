package io.hugouwu.d3mons.time

import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

private val UTC: TimeZone = TimeZone.UTC

private fun local(instant: Instant): LocalDateTime = instant.toLocalDateTime(UTC)

private fun instantOf(dateTime: LocalDateTime): Instant = dateTime.toInstant(UTC)

private fun midnightOf(
    year: Int,
    month: Month,
    day: Int,
): Instant = LocalDate(year, month, day).atStartOfDayIn(UTC)

private fun withTimeOf(
    date: LocalDate,
    time: LocalDateTime,
): Instant =
    LocalDateTime(
            year = date.year,
            month = date.month,
            day = date.day,
            hour = time.hour,
            minute = time.minute,
            second = time.second,
            nanosecond = time.nanosecond,
        )
        .toInstant(UTC)

private fun floorToMultiple(
    instant: Instant,
    unitMillis: Long,
): Instant = instant - instant.toEpochMilliseconds().mod(unitMillis).milliseconds

/**
 * A calendar interval: second, minute, hour, day, week, month or year.
 *
 * Intervals are UTC, so every operation is a pure value-to-value function and ticks are
 * reproducible. A zone-aware variant is a later seam, not a hidden global.
 */
public class TimeInterval
internal constructor(
    private val floorFunction: (Instant) -> Instant,
    private val offsetFunction: (Instant, Long) -> Instant,
    private val countFunction: ((Instant, Instant) -> Long)? = null,
    private val fieldFunction: ((Instant) -> Long)? = null,
) {
    /** The start of the interval containing [instant]. */
    public fun floor(instant: Instant): Instant = floorFunction(instant)

    /** The end of the interval containing [instant], expressed as the start of the next one. */
    public fun ceil(instant: Instant): Instant =
        floorFunction(offsetFunction(floorFunction(instant - 1.milliseconds), 1))

    /** The nearest boundary to [instant]. */
    public fun round(instant: Instant): Instant {
        val start = floor(instant)
        val end = ceil(instant)
        return if (instant - start < end - instant) start else end
    }

    /** Moves [instant] by [step] intervals. */
    public fun offset(
        instant: Instant,
        step: Long = 1,
    ): Instant = offsetFunction(instant, step)

    /** Boundaries from the first one inside [start] up to [stop], exclusive. */
    public fun range(
        start: Instant,
        stop: Instant,
        step: Long = 1,
    ): List<Instant> {
        var current = ceil(start)
        if (current >= stop || step <= 0) return emptyList()

        val result = mutableListOf<Instant>()
        while (true) {
            val previous = current
            result += current
            current = floorFunction(offsetFunction(current, step))
            if (!(previous < current && current < stop)) break
        }
        return result
    }

    /** How many whole intervals separate [start] and [end]. */
    public fun count(
        start: Instant,
        end: Instant,
    ): Long {
        val count =
            countFunction ?: throw UnsupportedOperationException("this interval has no count")
        return count(floorFunction(start), floorFunction(end))
    }

    /** The interval's position inside its parent unit: second, minute, month index, year, … */
    public fun field(instant: Instant): Long {
        val field =
            fieldFunction ?: throw UnsupportedOperationException("this interval has no field")
        return field(floorFunction(instant))
    }

    /**
     * Every [step]th interval — d3's `interval.every`, used for tick steps such as 15 seconds or
     * three months.
     */
    public fun every(step: Long): TimeInterval {
        require(step > 0) { "step must be positive, was $step" }
        if (step == 1L) return this

        val matches: (Instant) -> Boolean =
            if (fieldFunction != null) {
                val field = fieldFunction
                { instant: Instant -> field(instant).mod(step) == 0L }
            } else if (countFunction != null) {
                val count = countFunction
                { instant: Instant ->
                    count(Instant.fromEpochMilliseconds(0), instant).mod(step) == 0L
                }
            } else {
                throw UnsupportedOperationException("this interval cannot be filtered")
            }

        val filteredFloor: (Instant) -> Instant = { instant ->
            var current = floorFunction(instant)
            while (!matches(current)) current = floorFunction(current - 1.milliseconds)
            current
        }

        val filteredOffset: (Instant, Long) -> Instant = { instant, distance ->
            var current = instant
            var remaining = distance
            if (distance < 0) {
                while (remaining < 0) {
                    do {
                        current = offsetFunction(current, -1)
                    } while (!matches(current))
                    remaining++
                }
            } else {
                while (remaining > 0) {
                    do {
                        current = offsetFunction(current, 1)
                    } while (!matches(current))
                    remaining--
                }
            }
            current
        }

        return TimeInterval(filteredFloor, filteredOffset, countFunction, fieldFunction)
    }
}

/** The UTC intervals. Local-time intervals arrive with the zone seam. */
internal fun LocalDateTime.isoWeekday(): Int = dayOfWeek.ordinal + 1

/**
 * Month arithmetic that overflows like JavaScript''s Date: February 29th plus a year lands on March
 * 1st, not February 28th.
 */
private fun shiftMonths(
    date: LocalDate,
    months: Int,
): LocalDate {
    val total = date.year.toLong() * 12 + date.month.ordinal + months
    val year = Math.floorDiv(total, 12L).toInt()
    val month = Month.entries[Math.floorMod(total, 12L).toInt()]
    val length = daysInMonth(year, month)
    val overflow = date.day - length
    val clamped = LocalDate(year, month, minOf(date.day, length))
    return if (overflow > 0) clamped.plus(overflow, DateTimeUnit.DAY) else clamped
}

private fun daysInMonth(
    year: Int,
    month: Month,
): Int = LocalDate(year, month, 1).plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY).day

/** The UTC intervals. Local-time intervals arrive with the zone seam. */
public object TimeIntervals {
    public val millisecond: TimeInterval =
        TimeInterval(
            floorFunction = { it },
            offsetFunction = { instant, step -> instant + step.milliseconds },
            countFunction = { start, end -> (end - start).inWholeMilliseconds },
            fieldFunction = { it.toEpochMilliseconds() },
        )

    public val second: TimeInterval =
        TimeInterval(
            floorFunction = { instant -> floorToMultiple(instant, 1_000L) },
            offsetFunction = { instant, step -> instant + (step * 1_000L).milliseconds },
            countFunction = { start, end -> (end - start).inWholeSeconds },
            fieldFunction = { local(it).second.toLong() },
        )

    public val minute: TimeInterval =
        TimeInterval(
            floorFunction = { instant -> floorToMultiple(instant, 60_000L) },
            offsetFunction = { instant, step -> instant + (step * 60_000L).milliseconds },
            countFunction = { start, end -> (end - start).inWholeMinutes },
            fieldFunction = { local(it).minute.toLong() },
        )

    public val hour: TimeInterval =
        TimeInterval(
            floorFunction = { instant -> floorToMultiple(instant, 3_600_000L) },
            offsetFunction = { instant, step -> instant + (step * 3_600_000L).milliseconds },
            countFunction = { start, end -> (end - start).inWholeHours },
            fieldFunction = { local(it).hour.toLong() },
        )

    public val day: TimeInterval =
        TimeInterval(
            floorFunction = { instant ->
                val dateTime = local(instant)
                midnightOf(dateTime.year, dateTime.month, dateTime.day)
            },
            offsetFunction = { instant, step -> instant + (step * 24L).hours },
            countFunction = { start, end -> local(start).date.daysUntil(local(end).date).toLong() },
            fieldFunction = { local(it).day.toLong() - 1 },
        )

    /** Weeks start on Sunday, like d3's `utcWeek`. */
    public val week: TimeInterval =
        TimeInterval(
            floorFunction = { instant ->
                val dateTime = local(instant)
                val back = dateTime.isoWeekday().mod(7)
                dateTime.date.minus(back, DateTimeUnit.DAY).atStartOfDayIn(UTC)
            },
            offsetFunction = { instant, step -> instant + (step * 7 * 24L).hours },
            countFunction = { start, end -> (end - start).inWholeDays / 7 },
        )

    public val month: TimeInterval =
        TimeInterval(
            floorFunction = { instant ->
                val dateTime = local(instant)
                midnightOf(dateTime.year, dateTime.month, 1)
            },
            offsetFunction = { instant, step ->
                val dateTime = local(instant)
                withTimeOf(shiftMonths(dateTime.date, step.toInt()), dateTime)
            },
            countFunction = { start, end ->
                val from = local(start)
                val to = local(end)
                (to.year.toLong() * 12 + to.month.ordinal) -
                    (from.year.toLong() * 12 + from.month.ordinal)
            },
            fieldFunction = { local(it).month.ordinal.toLong() },
        )

    public val year: TimeInterval =
        TimeInterval(
            floorFunction = { instant ->
                val dateTime = local(instant)
                midnightOf(dateTime.year, Month.JANUARY, 1)
            },
            offsetFunction = { instant, step ->
                val dateTime = local(instant)
                withTimeOf(shiftMonths(dateTime.date, step.toInt() * 12), dateTime)
            },
            countFunction = { start, end -> (local(end).year - local(start).year).toLong() },
            fieldFunction = { local(it).year.toLong() },
        )
}
