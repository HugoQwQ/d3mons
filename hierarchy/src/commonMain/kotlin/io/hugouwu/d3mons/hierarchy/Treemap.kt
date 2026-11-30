package io.hugouwu.d3mons.hierarchy

import kotlin.math.max
import kotlin.math.sqrt

/** One squarify row: a run of siblings laid out in the same direction. */
internal class SquarifyRow(
    var value: Double,
    val dice: Boolean,
    val children: List<Hierarchy<*>>,
)

/** Places a node's children inside the node's inner rectangle. */
public fun interface TreemapTile {
    public fun tile(
        parent: Hierarchy<*>,
        x0: Double,
        y0: Double,
        x1: Double,
        y1: Double,
    )
}

/** The tiling strategies d3 ships that matter for charts. */
public object Tiles {
    public val dice: TreemapTile = TreemapTile { parent, x0, y0, x1, y1 ->
        layDice(parent.children, parent.value, x0, y0, x1, y1)
    }

    public val slice: TreemapTile = TreemapTile { parent, x0, y0, x1, y1 ->
        laySlice(parent.children, parent.value, x0, y0, x1, y1)
    }

    private const val PHI = 1.618033988749895

    /** Squarified tiling; the default. */
    public val squarify: TreemapTile = squarify(PHI)

    public fun squarify(ratio: Double): TreemapTile = TreemapTile { parent, x0, y0, x1, y1 ->
        squarifyRatio(max(1.0, ratio), parent, x0, y0, x1, y1)
    }

    /**
     * Squarify that reuses the previous row structure, so an animated treemap keeps its orientation
     * while the totals change.
     */
    public val resquarify: TreemapTile = resquarify(PHI)

    public fun resquarify(ratio: Double): TreemapTile {
        val effective = max(1.0, ratio)
        return TreemapTile { parent, x0, y0, x1, y1 ->
            val stored = parent.squarifyRows
            if (stored != null && parent.squarifyRatio == effective) {
                replay(parent, stored, x0, y0, x1, y1)
            } else {
                parent.squarifyRows = squarifyRatio(effective, parent, x0, y0, x1, y1)
                parent.squarifyRatio = effective
            }
        }
    }
}

private fun layDice(
    nodes: List<Hierarchy<*>>,
    value: Double,
    x0: Double,
    y0: Double,
    x1: Double,
    y1: Double,
) {
    val scale = if (value != 0.0) (x1 - x0) / value else 0.0
    var cursor = x0
    for (node in nodes) {
        node.y0 = y0
        node.y1 = y1
        node.x0 = cursor
        cursor += node.value * scale
        node.x1 = cursor
    }
}

private fun laySlice(
    nodes: List<Hierarchy<*>>,
    value: Double,
    x0: Double,
    y0: Double,
    x1: Double,
    y1: Double,
) {
    val scale = if (value != 0.0) (y1 - y0) / value else 0.0
    var cursor = y0
    for (node in nodes) {
        node.x0 = x0
        node.x1 = x1
        node.y0 = cursor
        cursor += node.value * scale
        node.y1 = cursor
    }
}

private fun squarifyRatio(
    ratio: Double,
    parent: Hierarchy<*>,
    x0: Double,
    y0: Double,
    x1: Double,
    y1: Double,
): List<SquarifyRow> {
    val nodes = parent.children
    val n = nodes.size
    val rows = mutableListOf<SquarifyRow>()

    var left = x0
    var top = y0
    var right = x1
    var bottom = y1
    var value = parent.value
    var i0 = 0
    var i1 = 0

    while (i0 < n) {
        val dx = right - left
        val dy = bottom - top

        // Find the next non-empty node.
        var sumValue: Double
        do {
            sumValue = nodes[i1].value
            i1++
        } while (sumValue == 0.0 && i1 < n)

        var minValue = sumValue
        var maxValue = sumValue
        val alpha = max(dy / dx, dx / dy) / (value * ratio)
        var beta = sumValue * sumValue * alpha
        var minRatio = max(maxValue / beta, beta / minValue)

        // Keep adding nodes while the aspect ratio maintains or improves.
        while (i1 < n) {
            val nodeValue = nodes[i1].value
            sumValue += nodeValue
            if (nodeValue < minValue) minValue = nodeValue
            if (nodeValue > maxValue) maxValue = nodeValue
            beta = sumValue * sumValue * alpha
            val newRatio = max(maxValue / beta, beta / minValue)
            if (newRatio > minRatio) {
                sumValue -= nodeValue
                break
            }
            minRatio = newRatio
            i1++
        }

        val row = SquarifyRow(sumValue, dx < dy, nodes.subList(i0, i1))
        rows += row
        if (row.dice) {
            val next = if (value != 0.0) top + dy * sumValue / value else bottom
            layDice(row.children, row.value, left, top, right, next)
            top = next
        } else {
            val next = if (value != 0.0) left + dx * sumValue / value else right
            laySlice(row.children, row.value, left, top, next, bottom)
            left = next
        }
        value -= sumValue
        i0 = i1
    }

    return rows
}

private fun replay(
    parent: Hierarchy<*>,
    rows: List<SquarifyRow>,
    x0: Double,
    y0: Double,
    x1: Double,
    y1: Double,
) {
    var left = x0
    var top = y0
    var right = x1
    var bottom = y1
    var value = parent.value

    for (row in rows) {
        var sum = 0.0
        for (child in row.children) sum += child.value
        row.value = sum
        if (row.dice) {
            val next = if (value != 0.0) top + (bottom - top) * sum / value else bottom
            layDice(row.children, row.value, left, top, right, next)
            top = next
        } else {
            val next = if (value != 0.0) left + (right - left) * sum / value else right
            laySlice(row.children, row.value, left, top, next, bottom)
            left = next
        }
        value -= sum
    }
}

/**
 * The treemap layout: d3's `treemap`, with a pluggable [Tiles] strategy and per-node padding.
 *
 * The layout mutates rectangles on the tree; call it per frame when values change. With
 * [Tiles.resquarify] the row structure is reused, so animation keeps its orientation.
 */
public class Treemap<T>
internal constructor(
    public val width: Double,
    public val height: Double,
    public val tile: TreemapTile,
    public val padding: (Hierarchy<T>) -> Double,
    public val round: Boolean,
) {
    public fun size(
        width: Double,
        height: Double,
    ): Treemap<T> = Treemap(width, height, tile, padding, round)

    public fun tile(tile: TreemapTile): Treemap<T> = Treemap(width, height, tile, padding, round)

    public fun padding(padding: (Hierarchy<T>) -> Double): Treemap<T> =
        Treemap(width, height, tile, padding, round)

    public fun round(round: Boolean): Treemap<T> = Treemap(width, height, tile, padding, round)

    public fun layout(root: Hierarchy<T>): Hierarchy<T> {
        root.x0 = 0.0
        root.y0 = 0.0
        root.x1 = width
        root.y1 = height

        val stack = mutableListOf(0.0)
        root.eachBefore { node ->
            while (stack.size <= node.depth + 1) stack += 0.0
            val inherited = stack[node.depth]
            var left = node.x0 + inherited
            var top = node.y0 + inherited
            var right = node.x1 - inherited
            var bottom = node.y1 - inherited
            if (right < left) {
                val middle = (left + right) / 2.0
                left = middle
                right = middle
            }
            if (bottom < top) {
                val middle = (top + bottom) / 2.0
                top = middle
                bottom = middle
            }
            node.x0 = left
            node.y0 = top
            node.x1 = right
            node.y1 = bottom

            if (node.children.isNotEmpty()) {
                val inner = padding(node) / 2.0
                stack[node.depth + 1] = inner
                left += padding(node) - inner
                top += padding(node) - inner
                right -= padding(node) - inner
                bottom -= padding(node) - inner
                if (right < left) {
                    val middle = (left + right) / 2.0
                    left = middle
                    right = middle
                }
                if (bottom < top) {
                    val middle = (top + bottom) / 2.0
                    top = middle
                    bottom = middle
                }
                tile.tile(node, left, top, right, bottom)
            }
        }

        if (round) {
            root.eachBefore { node ->
                node.x0 = roundHalfUp(node.x0)
                node.y0 = roundHalfUp(node.y0)
                node.x1 = roundHalfUp(node.x1)
                node.y1 = roundHalfUp(node.y1)
            }
        }
        return root
    }
}

/** d3's default: squarified, unrounded, no padding. */
public fun <T> treemap(): Treemap<T> = Treemap(1.0, 1.0, Tiles.squarify, { 0.0 }, false)

private fun roundHalfUp(value: Double): Double = kotlin.math.floor(value + 0.5)

@Suppress("unused")
private fun diagonal(parent: Hierarchy<*>, size: Double): Double = sqrt(parent.value * size)
