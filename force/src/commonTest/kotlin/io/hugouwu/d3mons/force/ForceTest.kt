package io.hugouwu.d3mons.force

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ForceTest {
    private class Node(
        val name: String,
        x: Double = Double.NaN,
        y: Double = Double.NaN,
    ) : ForceNode(x, y)

    @Test
    fun linkSettlesAtItsDistance() {
        val a = Node("a", 0.0, 0.0)
        val b = Node("b", 100.0, 0.0)
        val nodes = listOf(a, b)
        val sim = forceSimulation(nodes)
        sim.force("link", Forces.link(nodes, listOf(Unit), { a }, { b }, distance = 30.0))
        sim.force("center", Forces.center(nodes, 50.0, 50.0))

        repeat(300) { sim.tick() }

        val distance = hypot(b.x - a.x, b.y - a.y)
        assertTrue(abs(distance - 30.0) < 5.0, "link length was $distance")
    }

    @Test
    fun centerMovesTheMeanToTheTarget() {
        val nodes = listOf(Node("a", 10.0, 10.0), Node("b", 30.0, 20.0))
        val sim = forceSimulation(nodes)
        sim.force("center", Forces.center(nodes, 100.0, 100.0))

        sim.tick()

        assertEquals(100.0, (nodes[0].x + nodes[1].x) / 2.0, 1e-9)
        assertEquals(100.0, (nodes[0].y + nodes[1].y) / 2.0, 1e-9)
    }

    @Test
    fun collideSeparatesOverlappingNodes() {
        val nodes = listOf(Node("a", 0.0, 0.0), Node("b", 1.0, 0.0))
        val sim = forceSimulation(nodes)
        sim.force(
            "collide",
            Forces.collide(nodes, radius = { 5.0 }, strength = 1.0, iterations = 4),
        )

        repeat(10) { sim.tick() }

        val distance = hypot(nodes[1].x - nodes[0].x, nodes[1].y - nodes[0].y)
        assertTrue(distance >= 9.9, "nodes overlap at $distance")
    }

    @Test
    fun manyBodyRepels() {
        val nodes = listOf(Node("a", 0.0, 0.0), Node("b", 10.0, 0.0))
        val sim = forceSimulation(nodes)
        sim.force("charge", Forces.manyBody(nodes, strength = -100.0))

        repeat(20) { sim.tick() }

        assertTrue(hypot(nodes[1].x - nodes[0].x, nodes[1].y - nodes[0].y) > 10.0)
    }

    @Test
    fun pinnedNodesStayPut() {
        val pinned =
            Node("p", 5.0, 5.0).apply {
                fx = 50.0
                fy = 60.0
            }
        val free = Node("f", 0.0, 0.0)
        val sim = forceSimulation(listOf(pinned, free))
        sim.force("charge", Forces.manyBody(listOf(pinned, free)))

        repeat(10) { sim.tick() }

        assertEquals(50.0, pinned.x, 1e-12)
        assertEquals(60.0, pinned.y, 1e-12)
    }

    @Test
    fun simulationsAreReproducible() {
        fun run(): List<Double> {
            val nodes = (0 until 12).map { Node("n$it") }
            val sim = forceSimulation(nodes)
            sim.force("charge", Forces.manyBody(nodes))
            sim.force("center", Forces.center(nodes))
            sim.force(
                "link",
                Forces.link(
                    nodes = nodes,
                    links = listOf(0 to 1, 2 to 3, 4 to 5),
                    source = { nodes[it.first] },
                    target = { nodes[it.second] },
                ),
            )
            repeat(40) { sim.tick() }
            return nodes.flatMap { listOf(it.x, it.y) }
        }

        val first = run()
        val second = run()
        for (index in first.indices) {
            assertTrue(
                abs(first[index] - second[index]) < 1e-12,
                "draw $index differed: ${first[index]} vs ${second[index]}",
            )
        }
    }

    @Test
    fun alphaCoolsDownAndStops() {
        val nodes = listOf(Node("a", 0.0, 0.0), Node("b", 10.0, 0.0))
        val sim = forceSimulation(nodes)

        repeat(400) { sim.tick() }

        assertTrue(sim.isFinished, "alpha was ${sim.alpha}")
    }
}
