package io.hugouwu.d3mons.force

import io.hugouwu.d3mons.random.RandomSource
import io.hugouwu.d3mons.random.Randoms
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A node the simulation can move. Extend it; `x`/`y` may start as `NaN` and are seeded on a spiral.
 *
 * `fx`/`fy` pin a node, the way d3's drag interaction does.
 */
public abstract class ForceNode(
    x: Double = Double.NaN,
    y: Double = Double.NaN,
) {
    public var x: Double = x
    public var y: Double = y
    public var vx: Double = 0.0
    public var vy: Double = 0.0
    public var fx: Double? = null
    public var fy: Double? = null

    /** Assigned by the simulation; stable for the lifetime of the node list. */
    public var index: Int = 0
}

/** A force applied to the whole node list for one tick. */
public fun interface Force<T : ForceNode> {
    public fun apply(alpha: Double)
}

/**
 * The mutable physical system, d3's `forceSimulation`.
 *
 * This is the one intentionally mutable public type in the library: [tick] advances the world. The
 * host owns the clock, so a frame-driven app calls `tick()` from its frame callback.
 */
public class ForceSimulation<T : ForceNode>
internal constructor(
    private var nodes: MutableList<T>,
) {
    private val forces: MutableMap<String, Force<T>> = LinkedHashMap()
    private var random: RandomSource = Randoms.lcg(42.0)

    public var alpha: Double = 1.0
        private set

    public var alphaMin: Double = 0.001
        private set

    public var alphaDecay: Double = 1.0 - alphaMin.pow(1.0 / 300.0)
        private set

    public var alphaTarget: Double = 0.0
        private set

    /** Fraction of velocity retained each tick. */
    public var velocityDecay: Double = 0.6
        private set

    public val isFinished: Boolean
        get() = alpha < alphaMin

    init {
        initializeNodes()
    }

    public fun nodes(nodes: List<T>): ForceSimulation<T> {
        this.nodes = nodes.toMutableList()
        initializeNodes()
        return this
    }

    public fun nodes(): List<T> = nodes

    public fun randomSource(source: RandomSource): ForceSimulation<T> {
        random = source
        return this
    }

    public fun force(
        name: String,
        force: Force<T>,
    ): ForceSimulation<T> {
        forces[name] = force
        return this
    }

    public fun force(name: String): Force<T>? = forces[name]

    public fun alpha(alpha: Double): ForceSimulation<T> {
        this.alpha = alpha
        return this
    }

    public fun alphaMin(min: Double): ForceSimulation<T> {
        alphaMin = min
        alphaDecay = 1.0 - min.pow(1.0 / 300.0)
        return this
    }

    public fun alphaDecay(decay: Double): ForceSimulation<T> {
        alphaDecay = decay
        return this
    }

    public fun alphaTarget(target: Double): ForceSimulation<T> {
        alphaTarget = target
        return this
    }

    /** d3 names this the opposite way round: here it is the retained fraction. */
    public fun velocityDecay(decay: Double): ForceSimulation<T> {
        velocityDecay = decay
        return this
    }

    /** Re-heats the simulation, as d3's `restart` does when the timer restarts. */
    public fun restart(): ForceSimulation<T> {
        alpha = if (alphaTarget > alpha) alphaTarget else 1.0
        return this
    }

    public fun tick(iterations: Int = 1): ForceSimulation<T> {
        repeat(iterations) {
            alpha += (alphaTarget - alpha) * alphaDecay
            for (force in forces.values) force.apply(alpha)
            for (node in nodes) {
                val fx = node.fx
                val fy = node.fy
                if (fx == null) {
                    node.vx *= velocityDecay
                    node.x += node.vx
                } else {
                    node.x = fx
                    node.vx = 0.0
                }
                if (fy == null) {
                    node.vy *= velocityDecay
                    node.y += node.vy
                } else {
                    node.y = fy
                    node.vy = 0.0
                }
            }
        }
        return this
    }

    /** The closest node to `(x, y)` within [radius], or null. */
    public fun find(
        x: Double,
        y: Double,
        radius: Double = Double.POSITIVE_INFINITY,
    ): T? {
        var best: T? = null
        var bestDistance = radius * radius
        for (node in nodes) {
            val dx = x - node.x
            val dy = y - node.y
            val distance = dx * dx + dy * dy
            if (distance < bestDistance) {
                best = node
                bestDistance = distance
            }
        }
        return best
    }

    private fun initializeNodes() {
        val initialRadius = 10.0
        val initialAngle = PI * (3.0 - sqrt(5.0))
        nodes.forEachIndexed { index, node ->
            node.index = index
            node.fx?.let { node.x = it }
            node.fy?.let { node.y = it }
            if (!node.x.isFinite() || !node.y.isFinite()) {
                val radius = initialRadius * sqrt(0.5 + index)
                val angle = index * initialAngle
                node.x = radius * cos(angle)
                node.y = radius * sin(angle)
            }
            if (!node.vx.isFinite()) node.vx = 0.0
            if (!node.vy.isFinite()) node.vy = 0.0
        }
    }

    internal fun jiggle(): Double = (random.nextDouble() - 0.5) * 1e-6
}

/** Creates a simulation over [nodes]; the list is copied so later list mutations are explicit. */
public fun <T : ForceNode> forceSimulation(nodes: List<T>): ForceSimulation<T> =
    ForceSimulation(nodes.toMutableList())

/** The forces d3 ships, built against an explicit node list. */
public object Forces {
    /** Pulls the mean position to `(x, y)`. */
    public fun <T : ForceNode> center(
        nodes: List<T>,
        x: Double = 0.0,
        y: Double = 0.0,
        strength: Double = 1.0,
    ): Force<T> = Force { _ ->
        if (nodes.isEmpty()) return@Force
        var sx = 0.0
        var sy = 0.0
        for (node in nodes) {
            sx += node.x
            sy += node.y
        }
        sx = (sx / nodes.size - x) * strength
        sy = (sy / nodes.size - y) * strength
        for (node in nodes) {
            node.x -= sx
            node.y -= sy
        }
    }

    /** Spring forces between linked nodes, d3's `forceLink`. */
    public fun <T : ForceNode, L> link(
        nodes: List<T>,
        links: List<L>,
        source: (L) -> T,
        target: (L) -> T,
        distance: Double = 30.0,
        strength: ((L) -> Double)? = null,
        iterations: Int = 1,
    ): Force<T> {
        val counts = IntArray(nodes.size)
        for (link in links) {
            counts[source(link).index]++
            counts[target(link).index]++
        }
        val biases = links.map { link ->
            val sourceCount = counts[source(link).index]
            val targetCount = counts[target(link).index]
            sourceCount.toDouble() / (sourceCount + targetCount)
        }
        val strengths = links.map { link ->
            strength?.invoke(link)
                ?: 1.0 / minOf(counts[source(link).index], counts[target(link).index]).toDouble()
        }

        return Force { alpha ->
            repeat(iterations) {
                links.forEachIndexed { index, link ->
                    val s = source(link)
                    val t = target(link)
                    var dx = t.x + t.vx - s.x - s.vx
                    var dy = t.y + t.vy - s.y - s.vy
                    if (dx == 0.0 && dy == 0.0) {
                        dx = (1e-6 * (0.5 - (index % 7) / 7.0))
                        dy = (1e-6 * (0.5 - (index % 5) / 5.0))
                    }
                    val length = sqrt(dx * dx + dy * dy)
                    val factor = (length - distance) / length * alpha * strengths[index]
                    dx *= factor
                    dy *= factor
                    val bias = biases[index]
                    t.vx -= dx * bias
                    t.vy -= dy * bias
                    s.vx += dx * (1.0 - bias)
                    s.vy += dy * (1.0 - bias)
                }
            }
        }
    }

    /**
     * Repulsion between every pair, d3's `forceManyBody`.
     *
     * Exact pairwise evaluation rather than Barnes–Hut: the force law and the sign convention are
     * identical, so layouts match; the cost grows quadratically, so this suits hundreds of nodes,
     * not tens of thousands.
     */
    public fun <T : ForceNode> manyBody(
        nodes: List<T>,
        strength: Double = -30.0,
        distanceMin: Double = 1.0,
        distanceMax: Double = Double.POSITIVE_INFINITY,
    ): Force<T> {
        val minSquared = distanceMin * distanceMin
        val maxSquared = distanceMax * distanceMax
        return Force { alpha ->
            for (i in nodes.indices) {
                val node = nodes[i]
                for (j in nodes.indices) {
                    if (i == j) continue
                    val other = nodes[j]
                    var dx = other.x - node.x
                    var dy = other.y - node.y
                    var squared = dx * dx + dy * dy
                    if (squared == 0.0) {
                        dx = 1e-6 * (0.5 - (i % 7) / 7.0)
                        dy = 1e-6 * (0.5 - (j % 5) / 5.0)
                        squared = dx * dx + dy * dy
                    }
                    if (squared > maxSquared) continue
                    if (squared < minSquared) squared = sqrt(minSquared * squared)
                    val weight = strength * alpha / squared
                    node.vx += dx * weight
                    node.vy += dy * weight
                }
            }
        }
    }

    /** Prevents circle overlap; exact pairwise, no quadtree. */
    public fun <T : ForceNode> collide(
        nodes: List<T>,
        radius: (T) -> Double = { 1.0 },
        strength: Double = 1.0,
        iterations: Int = 1,
    ): Force<T> {
        val radii = nodes.map(radius)
        return Force {
            repeat(iterations) {
                for (i in nodes.indices) {
                    val node = nodes[i]
                    val ri = radii[i]
                    for (j in i + 1 until nodes.size) {
                        val other = nodes[j]
                        val r = ri + radii[j]
                        var dx = node.x + node.vx - other.x - other.vx
                        var dy = node.y + node.vy - other.y - other.vy
                        var squared = dx * dx + dy * dy
                        if (squared >= r * r) continue
                        if (dx == 0.0) {
                            dx = 1e-6 * (0.5 - (i % 7) / 7.0)
                            squared += dx * dx
                        }
                        if (dy == 0.0) {
                            dy = 1e-6 * (0.5 - (j % 5) / 5.0)
                            squared += dy * dy
                        }
                        val length = sqrt(squared)
                        val factor = (r - length) / length * strength
                        dx *= factor
                        dy *= factor
                        val share = radii[j] * radii[j] / (ri * ri + radii[j] * radii[j])
                        node.vx += dx * share
                        node.vy += dy * share
                        other.vx -= dx * (1.0 - share)
                        other.vy -= dy * (1.0 - share)
                    }
                }
            }
        }
    }

    /** Pushes nodes toward a fixed x coordinate. */
    public fun <T : ForceNode> x(
        nodes: List<T>,
        x: Double = 0.0,
        strength: Double = 0.1,
    ): Force<T> = Force { alpha -> for (node in nodes) node.vx += (x - node.x) * strength * alpha }

    /** Pushes nodes toward a fixed y coordinate. */
    public fun <T : ForceNode> y(
        nodes: List<T>,
        y: Double = 0.0,
        strength: Double = 0.1,
    ): Force<T> = Force { alpha -> for (node in nodes) node.vy += (y - node.y) * strength * alpha }

    /** Pulls nodes toward a circle of the given radius around `(x, y)`. */
    public fun <T : ForceNode> radial(
        nodes: List<T>,
        radius: (T) -> Double,
        strength: Double = 0.1,
        x: Double = 0.0,
        y: Double = 0.0,
    ): Force<T> {
        val radii = nodes.map(radius)
        return Force { alpha ->
            nodes.forEachIndexed { index, node ->
                var dx = node.x - x
                var dy = node.y - y
                if (dx == 0.0) dx = 1e-6
                if (dy == 0.0) dy = 1e-6
                val r = sqrt(dx * dx + dy * dy)
                val k = (radii[index] - r) * strength * alpha / r
                node.vx += dx * k
                node.vy += dy * k
            }
        }
    }
}
