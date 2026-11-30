package io.hugouwu.d3mons.color

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Reference values come from culori via `tools/parity/generate.mjs`; d3 has no OKLab support, so
 * the perceptual spaces are checked against the same CSS Color 4 formulas culori implements.
 */
class ColorSpaceParityTest {
    @Test
    fun matchesReferenceConversions() {
        val failures = mutableListOf<String>()
        var cases = 0

        fixtureLines("parity/color.tsv").forEach { line ->
            val parts = line.split('\t')
            if (parts.size < 5) return@forEach
            val space = parts[0]
            val color = Color.parse(parts[1]) ?: error("bad fixture colour ${parts[1]}")
            val actual =
                when (space) {
                    "oklab" -> color.toOklab().let { listOf(it.l, it.a, it.b) }
                    "oklch" -> color.toOklch().let { listOf(it.l, it.c, it.h) }
                    "hsl" -> color.toHsl().let { listOf(it.h, it.s, it.l) }
                    else -> error("unknown space $space")
                }
            cases++

            for (index in 0..2) {
                val expectedText = parts[2 + index]
                val actualValue = actual[index]
                val label = "${parts[0]}(${parts[1]})[$index]"

                if (expectedText.isEmpty()) {
                    if (!actualValue.isNaN()) failures += "$label: expected NaN, was $actualValue"
                    continue
                }
                val expected = expectedText.toDouble()
                // Hue is in degrees, so a 1e-6 tolerance there is a 1e-9 tolerance in a/b.
                val tolerance = if (index == 2) 1e-3 else 1e-6
                if (abs(expected - actualValue) > tolerance) {
                    failures += "$label: expected $expected, was $actualValue"
                }
            }
        }

        assertTrue(cases >= 20, "parity fixtures not found (cases=$cases)")
        assertTrue(
            failures.isEmpty(),
            "${failures.size} mismatches:\n" + failures.take(20).joinToString("\n"),
        )
    }
}

internal fun fixtureLines(name: String): List<String> {
    val stream =
        ColorSpaceParityTest::class.java.getResourceAsStream("/$name")
            ?: error("missing fixture: $name")
    return stream.bufferedReader(Charsets.UTF_8).readLines().filter {
        it.isNotBlank() && !it.startsWith("#")
    }
}
