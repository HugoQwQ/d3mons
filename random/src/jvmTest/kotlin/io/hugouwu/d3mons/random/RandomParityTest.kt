package io.hugouwu.d3mons.random

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** d3-random's LCG and distributions, compared draw for draw. */
class RandomParityTest {
    @Test
    fun matchesD3Streams() {
        val failures = mutableListOf<String>()
        var cases = 0

        fixtureLines("parity/random.tsv").forEach { line ->
            val parts = line.split('\t')
            val kind = parts[0]
            val seed = parts[1].toDouble()
            val params = parts[2].split(',').filter { it.isNotEmpty() }.map { it.toDouble() }
            val expected = parts[3].split(',').map { it.toDouble() }
            cases++

            val source = Randoms.lcg(seed)
            val draws: List<Double> =
                when (kind) {
                    "lcg" -> List(5) { source.nextDouble() }
                    "uniform" -> {
                        val next = Randoms.uniform(params[0], params[1], source)
                        List(5) { next() }
                    }
                    "int" -> {
                        val next = Randoms.int(params[0].toInt(), params[1].toInt(), source)
                        List(5) { next().toDouble() }
                    }
                    "normal" -> {
                        val next = Randoms.normal(params[0], params[1], source)
                        List(5) { next() }
                    }
                    "exponential" -> {
                        val next = Randoms.exponential(params[0], source)
                        List(5) { next() }
                    }
                    "bates" -> {
                        val next = Randoms.bates(params[0].toInt(), source)
                        List(5) { next() }
                    }
                    else -> error("unknown kind $kind")
                }

            for (index in expected.indices) {
                if (abs(expected[index] - draws[index]) > 1e-12) {
                    failures +=
                        "$kind(seed=$seed) draw $index: expected ${expected[index]}, was ${draws[index]}"
                }
            }
        }

        assertTrue(cases >= 20, "parity fixtures not found (cases=$cases)")
        assertTrue(
            failures.isEmpty(),
            "${failures.size} mismatches:\n" + failures.take(15).joinToString("\n"),
        )
    }

    @Test
    fun defaultSeedsAreReproducible() {
        val first = Randoms.lcg()
        val second = Randoms.lcg()
        assertEqualsDoubles(List(5) { first.nextDouble() }, List(5) { second.nextDouble() })
    }

    @Test
    fun uniformStaysInRange() {
        val next = Randoms.uniform(3.0, 7.0, Randoms.lcg(99.0))
        repeat(200) {
            val value = next()
            assertTrue(value >= 3.0 && value < 7.0, "out of range: $value")
        }
    }

    private fun assertEqualsDoubles(
        expected: List<Double>,
        actual: List<Double>,
    ) {
        for (index in expected.indices) {
            assertTrue(abs(expected[index] - actual[index]) < 1e-15, "draw $index differed")
        }
    }

    private fun fixtureLines(name: String): List<String> {
        val stream =
            RandomParityTest::class.java.getResourceAsStream("/$name")
                ?: error("missing fixture: $name")
        return stream.bufferedReader(Charsets.UTF_8).readLines().filter {
            it.isNotBlank() && !it.startsWith("#")
        }
    }
}
