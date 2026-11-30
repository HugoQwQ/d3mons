package io.hugouwu.d3mons.motion

import io.hugouwu.d3mons.interpolate.Interpolators
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EasingParityTest {
    private val easings: Map<String, Easing> =
        mapOf(
            "linear" to Easings.linear,
            "quadIn" to Easings.quadIn,
            "quadOut" to Easings.quadOut,
            "quadInOut" to Easings.quadInOut,
            "cubicIn" to Easings.cubicIn,
            "cubicOut" to Easings.cubicOut,
            "cubicInOut" to Easings.cubicInOut,
            "sinIn" to Easings.sinIn,
            "sinOut" to Easings.sinOut,
            "sinInOut" to Easings.sinInOut,
            "expIn" to Easings.expIn,
            "expOut" to Easings.expOut,
            "expInOut" to Easings.expInOut,
            "circleIn" to Easings.circleIn,
            "circleOut" to Easings.circleOut,
            "circleInOut" to Easings.circleInOut,
            "bounceIn" to Easings.bounceIn,
            "bounceOut" to Easings.bounceOut,
            "bounceInOut" to Easings.bounceInOut,
            "backIn" to Easings.backIn(),
            "backOut" to Easings.backOut(),
            "backInOut" to Easings.backInOut(),
            "elasticIn" to Easings.elasticIn(),
            "elasticOut" to Easings.elasticOut(),
            "elasticInOut" to Easings.elasticInOut(),
        )

    @Test
    fun matchesD3Ease() {
        val failures = mutableListOf<String>()
        var cases = 0

        fixtureLines("parity/ease.tsv").forEach { line ->
            val parts = line.split('\t')
            val easing = easings[parts[0]] ?: error("unknown easing ${parts[0]}")
            val t = parts[1].toDouble()
            val expected = parts[2].toDouble()
            val actual = easing(t)
            cases++
            if (abs(expected - actual) > 1e-12) {
                failures += "${parts[0]}($t): expected $expected, was $actual"
            }
        }

        assertTrue(cases >= 100, "parity fixtures not found (cases=$cases)")
        assertTrue(
            failures.isEmpty(),
            "${failures.size} mismatches:\n" + failures.take(15).joinToString("\n"),
        )
    }

    @Test
    fun tweensClampAndEase() {
        val tween =
            Tweens.of(0.0, 10.0, duration = 2.0) { from, to -> Interpolators.number(from, to) }
        assertEquals(0.0, tween.at(-1.0), 1e-12)
        assertEquals(5.0, tween.at(1.0), 1e-12)
        assertEquals(10.0, tween.at(99.0), 1e-12)
    }

    @Test
    fun keyframesInterpolateSegments() {
        val track = keyframes(listOf(0.0, 10.0, 4.0)) { from, to -> Interpolators.number(from, to) }

        assertEquals(0.0, track.at(0.0), 1e-12)
        assertEquals(10.0, track.at(0.5), 1e-12)
        assertEquals(4.0, track.at(1.0), 1e-12)
        assertTrue(track.at(0.25) > 2.0)
    }

    private fun fixtureLines(name: String): List<String> {
        val stream =
            EasingParityTest::class.java.getResourceAsStream("/$name")
                ?: error("missing fixture: $name")
        return stream.bufferedReader(Charsets.UTF_8).readLines().filter {
            it.isNotBlank() && !it.startsWith("#")
        }
    }
}
