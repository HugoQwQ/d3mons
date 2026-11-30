package io.hugouwu.d3mons.time

import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Generated from d3-time and d3-time-format by `tools/parity/generate.mjs`. All fixtures are UTC,
 * which is the only calendar this module implements today.
 */
class TimeParityTest {
    @Test
    fun matchesD3TicksFormatAndIntervals() {
        val failures = mutableListOf<String>()
        var cases = 0

        fixtureLines("parity/time.tsv").forEach { line ->
            val parts = line.split('\t')
            val kind = parts[0]
            cases++

            when {
                kind == "ticks" -> {
                    val start = Instant.fromEpochMilliseconds(parts[1].toLong())
                    val stop = Instant.fromEpochMilliseconds(parts[2].toLong())
                    val count = parts[3].toInt()
                    val expected =
                        parts[4].split(',').filter { it.isNotBlank() }.map { it.toLong() }
                    val actual =
                        TimeTicks.ticks(start, stop, count).map { it.toEpochMilliseconds() }
                    if (actual != expected) {
                        failures +=
                            "ticks(${parts[1]}, ${parts[2]}, $count): expected $expected, was $actual"
                    }
                }
                kind == "format" -> {
                    val pattern = parts[1]
                    val instant = Instant.fromEpochMilliseconds(parts[2].toLong())
                    val expected = parts[3]
                    val actual = TimeFormat.of(pattern)(instant)
                    if (actual != expected) {
                        failures +=
                            "format(\"$pattern\")(${parts[2]}): expected <$expected>, was <$actual>"
                    }
                }
                else -> {
                    val (operation, name) = kind.split(':', limit = 2)
                    val interval = intervalNamed(name)
                    val instant = Instant.fromEpochMilliseconds(parts[1].toLong())
                    val expected = parts[2].toLong()
                    val actual =
                        when (operation) {
                            "floor" -> interval.floor(instant)
                            "ceil" -> interval.ceil(instant)
                            "offset" -> interval.offset(instant, 2)
                            else -> error("unknown operation $operation")
                        }.toEpochMilliseconds()
                    if (actual != expected) {
                        failures += "$kind(${parts[1]}): expected $expected, was $actual"
                    }
                }
            }
        }

        assertTrue(cases >= 50, "parity fixtures not found (cases=$cases)")
        assertTrue(
            failures.isEmpty(),
            "${failures.size} of $cases cases disagree with d3:\n" +
                failures.take(25).joinToString("\n"),
        )
    }
}

private fun intervalNamed(name: String): TimeInterval =
    when (name) {
        "second" -> TimeIntervals.second
        "minute" -> TimeIntervals.minute
        "hour" -> TimeIntervals.hour
        "day" -> TimeIntervals.day
        "week" -> TimeIntervals.week
        "month" -> TimeIntervals.month
        "year" -> TimeIntervals.year
        else -> error("unknown interval $name")
    }

private fun fixtureLines(name: String): List<String> {
    val stream =
        TimeParityTest::class.java.getResourceAsStream("/$name") ?: error("missing fixture: $name")
    return stream.bufferedReader(Charsets.UTF_8).readLines().filter {
        it.isNotBlank() && !it.startsWith("#")
    }
}
