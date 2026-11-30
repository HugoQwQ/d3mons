package io.hugouwu.d3mons.shape

/** How series are stacked on top of each other. */
public enum class StackOrder {
    None,
    Reverse,
}

/** How the stack is normalised. */
public enum class StackOffset {
    None,
    Expand,
}

/** One datum's slot in one stacked series. */
public data class StackSpan(val y0: Double, val y1: Double)

/** One stacked series: its key, its position in the stack, and one span per input datum. */
public data class StackSeries<K, T>(
    public val key: K,
    public val index: Int,
    public val data: List<T>,
    public val spans: List<StackSpan>,
)

/**
 * A stack layout: d3's `stack`, producing `y0`/`y1` per datum rather than geometry.
 *
 * Values are read through a `(datum, key)` accessor, so no reflection and no `Map<String, Any>`.
 */
public class Stack<T, K>
internal constructor(
    private val keys: List<K>,
    private val value: (T, K) -> Double,
    private val order: StackOrder,
    private val offset: StackOffset,
) {
    public fun order(order: StackOrder): Stack<T, K> = Stack(keys, value, order, offset)

    public fun offset(offset: StackOffset): Stack<T, K> = Stack(keys, value, order, offset)

    public fun generate(data: List<T>): List<StackSeries<K, T>> {
        require(keys.isNotEmpty()) { "stack needs at least one key" }

        val spans: List<MutableList<StackSpan>> = keys.map { key ->
            data.map { datum -> StackSpan(0.0, value(datum, key)) }.toMutableList()
        }

        if (offset == StackOffset.Expand) {
            for (index in data.indices) {
                var sum = 0.0
                for (series in spans) {
                    val height = series[index].y1
                    if (!height.isNaN()) sum += height
                }
                if (sum != 0.0) {
                    for (series in spans) {
                        series[index] = StackSpan(0.0, series[index].y1 / sum)
                    }
                }
            }
        }

        val orderIndices =
            when (order) {
                StackOrder.None -> keys.indices.toList()
                StackOrder.Reverse -> keys.indices.reversed().toList()
            }

        for (position in 1 until orderIndices.size) {
            val previous = spans[orderIndices[position - 1]]
            val current = spans[orderIndices[position]]
            for (index in data.indices) {
                val base =
                    if (previous[index].y1.isNaN()) previous[index].y0 else previous[index].y1
                current[index] = StackSpan(base, current[index].y1 + base)
            }
        }

        val ranks = IntArray(keys.size)
        orderIndices.forEachIndexed { rank, keyIndex -> ranks[keyIndex] = rank }

        return keys.mapIndexed { keyIndex, key ->
            StackSeries(
                key = key,
                index = ranks[keyIndex],
                data = data,
                spans = spans[keyIndex],
            )
        }
    }
}
