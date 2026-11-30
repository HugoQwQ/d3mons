package io.hugouwu.d3mons.format

import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Every case here was produced by d3-format itself; see `tools/parity/generate.mjs`. A failure
 * means this port and the real d3 disagree, and the diff below names the specifier and value.
 */
class FormatParityTest {
    @Test
    fun matchesD3Format() {
        val failures = mutableListOf<String>()
        var cases = 0

        fixtureLines("parity/format.tsv").forEach { line ->
            val parts = line.split('\t')
            if (parts.size < 3) return@forEach
            val specifier = parts[0]
            val value = parts[1]
            val expected = parts[2]
            cases++

            val actual =
                try {
                    Formats.number(specifier)(value.toDouble())
                } catch (error: RuntimeException) {
                    "EXCEPTION ${error.message}"
                }
            if (actual != expected) {
                failures += "format(\"$specifier\")($value): expected <$expected> but was <$actual>"
            }
        }

        assertTrue(cases >= 100, "parity fixtures not found or truncated (cases=$cases)")
        assertTrue(
            failures.isEmpty(),
            "${failures.size} of $cases cases disagree with d3:\n" +
                failures.take(30).joinToString("\n"),
        )
    }
}

internal fun fixtureLines(name: String): List<String> {
    val stream =
        FormatParityTest::class.java.getResourceAsStream("/$name")
            ?: error("missing fixture: $name")
    return stream.bufferedReader(Charsets.UTF_8).readLines().filter {
        it.isNotBlank() && !it.startsWith("#")
    }
}
