package io.hugouwu.d3mons.shape

import io.hugouwu.d3mons.geometry.Path
import io.hugouwu.d3mons.geometry.PathBuilder
import io.hugouwu.d3mons.geometry.PathSink

/**
 * A line generator over one series: d3's `line`, with `defined` breaks and a configurable [Curve].
 *
 * Immutable; every configuration method returns a copy.
 */
public class Line<T>
internal constructor(
    private val data: List<T>,
    private val x: ((T) -> Double)?,
    private val y: ((T) -> Double)?,
    private val defined: ((T) -> Boolean)?,
    private val curve: Curve,
) {
    public fun x(accessor: (T) -> Double): Line<T> = Line(data, accessor, y, defined, curve)

    public fun y(accessor: (T) -> Double): Line<T> = Line(data, x, accessor, defined, curve)

    /** Points failing [predicate] break the line instead of being drawn. */
    public fun defined(predicate: (T) -> Boolean): Line<T> = Line(data, x, y, predicate, curve)

    public fun curve(curve: Curve): Line<T> = Line(data, x, y, defined, curve)

    public fun generate(sink: PathSink) {
        val xAccessor = x ?: error("line has no x accessor; call .x { }")
        val yAccessor = y ?: error("line has no y accessor; call .y { }")
        val output = curve.output(sink)

        var inside = false
        var index = 0
        while (index <= data.size) {
            val isDefined = index < data.size && (defined?.invoke(data[index]) ?: true)
            if (isDefined != inside) {
                inside = isDefined
                if (inside) output.lineStart() else output.lineEnd()
            }
            if (inside) {
                val datum = data[index]
                output.point(xAccessor(datum), yAccessor(datum))
            }
            index++
        }
    }

    public fun toPath(): Path {
        val builder = PathBuilder()
        generate(builder)
        return builder.build()
    }
}

/**
 * An area generator: a top line from [y1], a baseline from [y0], joined and closed.
 *
 * Immutable; every configuration method returns a copy.
 */
public class Area<T>
internal constructor(
    private val data: List<T>,
    private val x0: ((T) -> Double)?,
    private val x1: ((T) -> Double)?,
    private val y0: ((T) -> Double)?,
    private val y1: ((T) -> Double)?,
    private val defined: ((T) -> Boolean)?,
    private val curve: Curve,
) {
    /** Sets [x0] and clears [x1], so both edges follow it. */
    public fun x(accessor: (T) -> Double): Area<T> =
        Area(data, accessor, null, y0, y1, defined, curve)

    public fun x0(accessor: (T) -> Double): Area<T> =
        Area(data, accessor, x1, y0, y1, defined, curve)

    public fun x1(accessor: (T) -> Double): Area<T> =
        Area(data, x0, accessor, y0, y1, defined, curve)

    public fun y0(accessor: (T) -> Double): Area<T> =
        Area(data, x0, x1, accessor, y1, defined, curve)

    public fun y1(accessor: (T) -> Double): Area<T> =
        Area(data, x0, x1, y0, accessor, defined, curve)

    public fun defined(predicate: (T) -> Boolean): Area<T> =
        Area(data, x0, x1, y0, y1, predicate, curve)

    public fun curve(curve: Curve): Area<T> = Area(data, x0, x1, y0, y1, defined, curve)

    public fun generate(sink: PathSink) {
        val lowX = x0 ?: error("area has no x0 accessor; call .x { } or .x0 { }")
        val highY = y1 ?: error("area has no y1 accessor; call .y1 { }")
        val output = curve.output(sink)

        val n = data.size
        val xs = DoubleArray(n)
        val ys = DoubleArray(n)
        var inside = false
        var start = 0
        var index = 0
        while (index <= n) {
            val isDefined = index < n && (defined?.invoke(data[index]) ?: true)
            if (isDefined != inside) {
                inside = isDefined
                if (inside) {
                    start = index
                    output.areaStart()
                    output.lineStart()
                } else {
                    output.lineEnd()
                    output.lineStart()
                    for (back in index - 1 downTo start) output.point(xs[back], ys[back])
                    output.lineEnd()
                    output.areaEnd()
                }
            }
            if (inside) {
                val datum = data[index]
                xs[index] = lowX(datum)
                ys[index] = y0?.invoke(datum) ?: 0.0
                output.point(x1?.invoke(datum) ?: xs[index], highY(datum))
            }
            index++
        }
    }

    public fun toPath(): Path {
        val builder = PathBuilder()
        generate(builder)
        return builder.build()
    }
}
