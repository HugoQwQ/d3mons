package io.hugouwu.d3mons.interpolate

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** Generated from d3-interpolate (and culori for OKLab/OKLCH) by `tools/parity/generate.mjs`. */
class InterpolateParityTest {
    @Test
    fun matchesD3AndReferenceSpaces() {
        val failures = mutableListOf<String>()
        var cases = 0

        fixtureLines("parity/interpolate.tsv").forEach { line ->
            val parts = line.split('\t')
            if (parts.size < 5) return@forEach
            val kind = parts[0]
            val a = parts[1]
            val b = parts[2]
            val t = parts[3].toDouble()
            val expected = parts[4]
            cases++

            when (kind) {
                "number",
                "round" -> {
                    val actual =
                        if (kind == "number") {
                            Interpolators.number(a.toDouble(), b.toDouble())(t)
                        } else {
                            Interpolators.round(a.toDouble(), b.toDouble())(t)
                        }
                    val wanted = expected.toDouble()
                    if (abs(wanted - actual) > 1e-9) {
                        failures += "$kind($a, $b)($t): expected $wanted, was $actual"
                    }
                }
                "rgb",
                "hsl",
                "oklab",
                "oklch" -> {
                    val space =
                        when (kind) {
                            "rgb" -> ColorSpace.Rgb
                            "hsl" -> ColorSpace.Hsl
                            "oklab" -> ColorSpace.Oklab
                            else -> ColorSpace.Oklch
                        }
                    val actual = Interpolators.color(a, b, space)(t).toHex()
                    if (actual != expected) {
                        failures += "$kind($a, $b)($t): expected $expected, was $actual"
                    }
                }
                "string" -> {
                    val actual = Interpolators.string(a, b)(t)
                    if (actual != expected) {
                        failures +=
                            "string(\"$a\", \"$b\")($t): expected <$expected>, was <$actual>"
                    }
                }
                else -> error("unknown kind $kind")
            }
        }

        assertTrue(cases >= 100, "parity fixtures not found (cases=$cases)")
        assertTrue(
            failures.isEmpty(),
            "${failures.size} of $cases cases disagree:\n" + failures.take(25).joinToString("\n"),
        )
    }
}

private fun fixtureLines(name: String): List<String> {
    val stream =
        InterpolateParityTest::class.java.getResourceAsStream("/$name")
            ?: error("missing fixture: $name")
    return stream.bufferedReader(Charsets.UTF_8).readLines().filter {
        it.isNotBlank() && !it.startsWith("#")
    }
}
