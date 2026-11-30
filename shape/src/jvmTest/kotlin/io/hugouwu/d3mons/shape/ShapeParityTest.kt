package io.hugouwu.d3mons.shape

import io.hugouwu.d3mons.geometry.PathSink
import io.hugouwu.d3mons.geometry.Point
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Generated from d3-shape by `tools/parity/generate.mjs`: line and area command streams for every
 * curve family, and stack spans. Vertices are compared with a Float-storage tolerance.
 */
class ShapeParityTest {
    private class Command(val op: Char, val values: List<Double>)

    private class Recorder : PathSink {
        val commands = mutableListOf<Command>()

        override fun moveTo(
            x: Double,
            y: Double,
        ) {
            commands += Command('M', listOf(x, y))
        }

        override fun lineTo(
            x: Double,
            y: Double,
        ) {
            commands += Command('L', listOf(x, y))
        }

        override fun quadTo(
            cx: Double,
            cy: Double,
            x: Double,
            y: Double,
        ) {
            commands += Command('Q', listOf(cx, cy, x, y))
        }

        override fun cubicTo(
            c1x: Double,
            c1y: Double,
            c2x: Double,
            c2y: Double,
            x: Double,
            y: Double,
        ) {
            commands += Command('C', listOf(c1x, c1y, c2x, c2y, x, y))
        }

        override fun close() {
            commands += Command('Z', emptyList())
        }
    }

    @Test
    fun linesAndAreasMatchD3() {
        val failures = mutableListOf<String>()
        var cases = 0

        fixtureLines("parity/shape.tsv").forEach { line ->
            val parts = line.split('\t')
            when (parts[0]) {
                "line" -> {
                    cases++
                    val expected = parseCommands(parts[3])
                    val recorder = Recorder()
                    lineGenerator(parts[1], parts[2]).generate(recorder)
                    compare(recorder.commands, expected, "line ${parts[1]} ${parts[2]}", failures)
                }
                "area" -> {
                    cases++
                    val baseline = parts[3].toDouble()
                    val expected = parseCommands(parts[4])
                    val recorder = Recorder()
                    val data = datasets.getValue(parts[2])
                    Shapes.area(data)
                        .x0 { it?.x ?: 0.0 }
                        .x1 { it?.x ?: 0.0 }
                        .y0 { baseline }
                        .y1 { it?.y ?: 0.0 }
                        .defined { it != null }
                        .curve(curveNamed(parts[1]))
                        .generate(recorder)
                    compare(recorder.commands, expected, "area ${parts[1]} ${parts[2]}", failures)
                }
                "stack" -> {
                    cases++
                    val order = if (parts[1] == "reverse") StackOrder.Reverse else StackOrder.None
                    val offset = if (parts[2] == "expand") StackOffset.Expand else StackOffset.None
                    val expected =
                        parts[3].split('|').map { series ->
                            series.split(';').map { parseSpan(it) }
                        }
                    val actual =
                        Shapes.stack(KEYS) { datum: Map<String, Double>, key: String ->
                                datum.getValue(key)
                            }
                            .order(order)
                            .offset(offset)
                            .generate(STACK_DATA)
                    if (actual.size != expected.size) {
                        failures +=
                            "stack ${parts[1]} ${parts[2]}: series count ${actual.size} != ${expected.size}"
                    } else {
                        for (index in expected.indices) {
                            for (datum in expected[index].indices) {
                                val (y0, y1) = expected[index][datum]
                                val span = actual[index].spans[datum]
                                if (abs(span.y0 - y0) > 1e-12 || abs(span.y1 - y1) > 1e-12) {
                                    failures +=
                                        "stack ${parts[1]} ${parts[2]} series $index datum $datum: expected ($y0, $y1), was (${span.y0}, ${span.y1})"
                                }
                            }
                        }
                    }
                }
            }
        }

        assertTrue(cases >= 60, "parity fixtures not found (cases=$cases)")
        assertTrue(
            failures.isEmpty(),
            "${failures.size} of $cases cases disagree with d3:\n" +
                failures.take(25).joinToString("\n"),
        )
    }

    private fun lineGenerator(
        curve: String,
        dataset: String,
    ): Line<Point?> =
        Shapes.line(datasets.getValue(dataset))
            .x { it?.x ?: 0.0 }
            .y { it?.y ?: 0.0 }
            .defined { it != null }
            .curve(curveNamed(curve))

    private fun compare(
        actual: List<Command>,
        expected: List<Command>,
        label: String,
        failures: MutableList<String>,
    ) {
        if (actual.size != expected.size) {
            failures += "$label: expected ${expected.size} commands, was ${actual.size}"
            return
        }
        for (index in expected.indices) {
            val want = expected[index]
            val got = actual[index]
            if (want.op != got.op) {
                failures += "$label: command $index expected ${want.op}, was ${got.op}"
                return
            }
            for (value in want.values.indices) {
                if (abs(want.values[value] - got.values[value]) > 1e-4) {
                    failures += "$label: command $index expected ${want.values}, was ${got.values}"
                    return
                }
            }
        }
    }

    private fun parseCommands(text: String): List<Command> =
        if (text.isBlank()) {
            emptyList()
        } else {
            text.split('|').map { piece ->
                val tokens = piece.trim().split(' ')
                Command(tokens[0][0], tokens.drop(1).map { it.toDouble() })
            }
        }

    private fun parseSpan(text: String): Pair<Double, Double> {
        val (y0, y1) = text.split(',')
        return y0.toDouble() to y1.toDouble()
    }

    private fun curveNamed(name: String): Curve =
        when (name) {
            "linear" -> Curves.linear
            "step" -> Curves.step
            "stepBefore" -> Curves.stepBefore
            "stepAfter" -> Curves.stepAfter
            "basis" -> Curves.basis
            "cardinal" -> Curves.cardinal
            "catmullRom" -> Curves.catmullRom
            "monotoneX" -> Curves.monotoneX
            "monotoneY" -> Curves.monotoneY
            "natural" -> Curves.natural
            else -> error("unknown curve $name")
        }

    private fun fixtureLines(name: String): List<String> {
        val stream =
            ShapeParityTest::class.java.getResourceAsStream("/$name")
                ?: error("missing fixture: $name")
        return stream.bufferedReader(Charsets.UTF_8).readLines().filter {
            it.isNotBlank() && !it.startsWith("#")
        }
    }

    private companion object {
        val datasets: Map<String, List<Point?>> =
            mapOf(
                "plain" to
                    listOf(
                        Point(0.0, 0.0),
                        Point(10.0, 20.0),
                        Point(20.0, 10.0),
                        Point(30.0, 40.0),
                        Point(40.0, 15.0),
                        Point(50.0, 30.0),
                    ),
                "gap" to
                    listOf(
                        Point(0.0, 0.0),
                        Point(10.0, 20.0),
                        null,
                        Point(30.0, 40.0),
                        Point(40.0, 15.0),
                        Point(50.0, 30.0),
                    ),
                "two" to listOf(Point(0.0, 0.0), Point(10.0, 20.0)),
                "flat" to
                    listOf(
                        Point(0.0, 5.0),
                        Point(10.0, 5.0),
                        Point(20.0, 5.0),
                        Point(30.0, 5.0),
                    ),
            )

        val KEYS = listOf("a", "b", "c")

        val STACK_DATA: List<Map<String, Double>> =
            listOf(
                mapOf("a" to 1.0, "b" to 2.0, "c" to 3.0),
                mapOf("a" to 2.0, "b" to 1.0, "c" to 1.0),
                mapOf("a" to 3.0, "b" to 3.0, "c" to 0.0),
            )
    }
}
