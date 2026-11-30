package io.hugouwu.d3mons.shape

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** One arc of a [Pie]: its datum, its position in the sort order, and its angles in radians. */
public data class PieSlice<T>(
    public val data: T,
    public val index: Int,
    public val value: Double,
    public val startAngle: Double,
    public val endAngle: Double,
    public val padAngle: Double,
)

/**
 * A pie layout: d3's `pie`, producing angles rather than geometry, so slices can be drawn by [Arc]
 * or by anything else.
 *
 * Values are sorted descending by default, like d3.
 */
public class Pie<T>
internal constructor(
    private val data: List<T>,
    private val value: (T) -> Double,
    private val sortValues: Comparator<Double>?,
    private val startAngle: Double,
    private val endAngle: Double,
    private val padAngle: Double,
) {
    public fun value(accessor: (T) -> Double): Pie<T> =
        Pie(data, accessor, sortValues, startAngle, endAngle, padAngle)

    /** Pass `null` to keep the data order. */
    public fun sortValues(comparator: Comparator<Double>?): Pie<T> =
        Pie(data, value, comparator, startAngle, endAngle, padAngle)

    public fun startAngle(angle: Double): Pie<T> =
        Pie(data, value, sortValues, angle, endAngle, padAngle)

    public fun endAngle(angle: Double): Pie<T> =
        Pie(data, value, sortValues, startAngle, angle, padAngle)

    public fun padAngle(angle: Double): Pie<T> =
        Pie(data, value, sortValues, startAngle, endAngle, angle)

    public fun generate(): List<PieSlice<T>> {
        val n = data.size
        if (n == 0) return emptyList()

        val values = DoubleArray(n) { value(data[it]) }
        var sum = 0.0
        for (candidate in values) if (candidate > 0.0) sum += candidate

        val opening = startAngle
        val sweep = min(TAU, max(-TAU, endAngle - opening))
        val padding = min(abs(sweep) / n, padAngle)
        val signedPadding = if (sweep < 0.0) -padding else padding

        val order = (0 until n).toMutableList()
        val comparator = sortValues
        if (comparator != null) {
            order.sortWith(
                Comparator { left, right -> comparator.compare(values[left], values[right]) },
            )
        }

        val slices = arrayOfNulls<PieSlice<T>>(n)
        val scale = if (sum != 0.0) (sweep - n * signedPadding) / sum else 0.0
        var angle = opening
        for ((position, dataIndex) in order.withIndex()) {
            val sliceValue = values[dataIndex]
            val next = angle + (if (sliceValue > 0.0) sliceValue * scale else 0.0) + signedPadding
            slices[dataIndex] =
                PieSlice(
                    data = data[dataIndex],
                    index = position,
                    value = sliceValue,
                    startAngle = angle,
                    endAngle = next,
                    padAngle = padding,
                )
            angle = next
        }
        return slices.map { it!! }
    }
}

/** d3's default `sortValues`: descending. */
public val DescendingValues: Comparator<Double> = Comparator { left, right ->
    if (left < right) 1 else if (left > right) -1 else 0
}
