package io.hugouwu.d3mons.time

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class TimeIntervalTest {
    private fun at(iso: String): Instant = Instant.parse(iso)

    @Test
    fun roundPicksTheNearestBoundary() {
        assertEquals(
            at("2024-07-04T13:00:00Z"),
            TimeIntervals.hour.round(at("2024-07-04T13:05:09Z")),
        )
        assertEquals(
            at("2024-07-04T14:00:00Z"),
            TimeIntervals.hour.round(at("2024-07-04T13:45:09Z")),
        )
    }

    @Test
    fun monthOffsetOverflowsLikeJavascript() {
        // JavaScript's Date normalises February 31st into March; d3 inherits that.
        assertEquals(
            at("2024-03-02T00:00:00Z"),
            TimeIntervals.month.offset(at("2024-01-31T00:00:00Z"), 1),
        )
    }

    @Test
    fun weekStartsOnSunday() {
        assertEquals(
            at("2024-06-30T00:00:00Z"),
            TimeIntervals.week.floor(at("2024-07-04T13:05:09Z")),
        )
    }

    @Test
    fun rangeExcludesTheStopAndRespectsSteps() {
        val days = TimeIntervals.day.range(at("2024-01-30T00:00:00Z"), at("2024-02-03T00:00:00Z"))

        assertEquals(
            listOf(
                at("2024-01-30T00:00:00Z"),
                at("2024-01-31T00:00:00Z"),
                at("2024-02-01T00:00:00Z"),
                at("2024-02-02T00:00:00Z"),
            ),
            days,
        )
    }

    @Test
    fun countAndField() {
        assertEquals(
            31,
            TimeIntervals.day.count(at("2024-01-01T00:00:00Z"), at("2024-02-01T00:00:00Z")),
        )
        assertEquals(13, TimeIntervals.hour.field(at("2024-07-04T13:05:09Z")))
        assertEquals(0, TimeIntervals.month.field(at("2024-01-31T00:00:00Z")))
    }

    @Test
    fun everyFiltersToMatchingBoundaries() {
        val everyFifteen = TimeIntervals.minute.every(15)
        val ticks = everyFifteen.range(at("2024-01-01T00:00:00Z"), at("2024-01-01T01:00:00Z"))

        assertEquals(4, ticks.size)
        assertEquals(at("2024-01-01T00:45:00Z"), ticks.last())
    }

    @Test
    fun ticksSnapToNiceCalendars() {
        val ticks = TimeTicks.ticks(at("2024-01-01T00:00:00Z"), at("2024-01-02T00:00:00Z"), 4)

        assertEquals(5, ticks.size)
        assertEquals(at("2024-01-01T00:00:00Z"), ticks.first())
        assertEquals(at("2024-01-02T00:00:00Z"), ticks.last())
    }
}
