package io.hugouwu.d3mons.hierarchy

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Generated from d3-hierarchy: aggregated values, leaf enumeration, and treemap rectangles for
 * squarify, padded/rounded squarify, and three resquarify passes over the same tree.
 */
class HierarchyParityTest {
    private data class Item(
        val name: String,
        val value: Double = 0.0,
        val children: List<Item> = emptyList(),
    )

    private val data =
        Item(
            name = "root",
            children =
                listOf(
                    Item("A", children = listOf(Item("A1", 4.0), Item("A2", 2.0), Item("A3", 1.0))),
                    Item("B", children = listOf(Item("B1", 3.0), Item("B2", 2.0), Item("B3", 3.0))),
                    Item("C", children = listOf(Item("C1", 5.0), Item("C2", 1.0), Item("C3", 2.0))),
                ),
        )

    private fun tree(): Hierarchy<Item> =
        hierarchy(data) { it.children.ifEmpty { null } }
            .sum { it.value }
            .sort(compareByDescending { it.value })

    private fun pathOf(node: Hierarchy<Item>): String {
        val parts = mutableListOf<String>()
        var current: Hierarchy<Item>? = node
        while (current?.parent != null) {
            parts.add(0, current.data.name)
            current = current.parent
        }
        return parts.joinToString("/")
    }

    @Test
    fun matchesD3ValuesAndTreemapRects() {
        val failures = mutableListOf<String>()
        var cases = 0

        val layouts = mutableMapOf<String, Pair<Hierarchy<Item>, Treemap<Item>>>()
        fun layoutFor(label: String): Pair<Hierarchy<Item>, Treemap<Item>> =
            layouts.getOrPut(label) {
                val root = tree()
                val treemap =
                    when (label) {
                        "squarify-plain" -> treemap<Item>().tile(Tiles.squarify)
                        "squarify-padded" ->
                            treemap<Item>()
                                .tile(Tiles.squarify)
                                .padding { if (it.height == 1) 1.0 else 0.0 }
                                .round(true)
                        else ->
                            treemap<Item>()
                                .tile(Tiles.resquarify)
                                .padding { if (it.height == 1) 1.0 else 0.0 }
                                .round(true)
                    }
                root to treemap
            }

        fixtureLines("parity/hierarchy.tsv").forEach { line ->
            val parts = line.split('\t')
            when (parts[0]) {
                "node" -> {
                    cases++
                    val node = tree().descendants().first { pathOf(it) == parts[1] }
                    if (
                        abs(node.value - parts[2].toDouble()) > 1e-9 ||
                            node.depth != parts[3].toInt() ||
                            node.height != parts[4].toInt()
                    ) {
                        failures +=
                            "node ${parts[1]}: expected (${parts[2]}, d${parts[3]}, h${parts[4]}), " +
                                "was (${node.value}, d${node.depth}, h${node.height})"
                    }
                }
                "leaf" -> {
                    cases++
                    val leaves = tree().leaves().map { pathOf(it) to it.value }
                    val expected = parts[1] to parts[2].toDouble()
                    if (expected !in leaves)
                        failures += "leaf ${parts[1]}: expected $expected in $leaves"
                }
                "rect" -> {
                    cases++
                    val (root, treemap) = layoutFor(parts[1])
                    val pass = parts[2].toInt()
                    val sizes =
                        when (parts[1]) {
                            "squarify-plain" -> listOf(100.0 to 100.0)
                            "squarify-padded" -> listOf(300.0 to 200.0)
                            else -> listOf(300.0 to 200.0, 150.0 to 100.0, 90.0 to 60.0)
                        }
                    treemap.size(sizes[pass].first, sizes[pass].second).layout(root)
                    val node = root.descendants().first { pathOf(it) == parts[3] }
                    val expected = parts[4].split(',').map { it.toDouble() }
                    val actual = listOf(node.x0, node.y0, node.x1, node.y1)
                    for (index in 0..3) {
                        if (abs(expected[index] - actual[index]) > 1e-6) {
                            failures +=
                                "rect ${parts[1]} pass $pass ${parts[3]}: expected $expected, was $actual"
                            break
                        }
                    }
                }
            }
        }

        assertTrue(cases >= 60, "parity fixtures not found (cases=$cases)")
        assertTrue(
            failures.isEmpty(),
            "${failures.size} of $cases cases disagree with d3:\n" +
                failures.take(20).joinToString("\n"),
        )
    }

    private fun fixtureLines(name: String): List<String> {
        val stream =
            HierarchyParityTest::class.java.getResourceAsStream("/$name")
                ?: error("missing fixture: $name")
        return stream.bufferedReader(Charsets.UTF_8).readLines().filter {
            it.isNotBlank() && !it.startsWith("#")
        }
    }
}
