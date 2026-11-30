package io.hugouwu.d3mons.shape

import io.hugouwu.d3mons.geometry.PathSink
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** One curve family: d3-shape's interpolators, usable by [Line] and [Area]. */
public abstract class Curve internal constructor() {
    internal abstract fun output(sink: PathSink): CurveOutput
}

internal interface CurveOutput {
    fun areaStart()

    fun areaEnd()

    fun lineStart()

    fun lineEnd()

    fun point(
        x: Double,
        y: Double,
    )
}

/** JavaScript truthiness for the `_line` flag, which is 0, 1 or NaN. */
private fun truthy(value: Double): Boolean = value != 0.0 && !value.isNaN()

/** The curve families d3 ships, minus the closed and radial variants. */
public object Curves {
    public val linear: Curve = LinearCurve()

    public val step: Curve = StepCurve(0.5)

    public val stepBefore: Curve = StepCurve(0.0)

    public val stepAfter: Curve = StepCurve(1.0)

    public val basis: Curve = BasisCurve()

    public val natural: Curve = NaturalCurve()

    public val monotoneX: Curve = MonotoneXCurve(reflect = false)

    public val monotoneY: Curve = MonotoneXCurve(reflect = true)

    public val cardinal: Curve = CardinalCurve(0.0)

    public val catmullRom: Curve = CatmullRomCurve(0.5)

    /** Cardinal with the given tension, `0` giving Catmull-Rom's uniform case. */
    public fun cardinal(tension: Double): Curve = CardinalCurve(tension)

    /** Catmull-Rom with the given alpha (`0` uniform, `0.5` centripetal, `1` chordal). */
    public fun catmullRom(alpha: Double): Curve = CatmullRomCurve(alpha)
}

private class LinearCurve : Curve() {
    override fun output(sink: PathSink): CurveOutput = LinearOutput(sink)
}

private class LinearOutput(private val sink: PathSink) : CurveOutput {
    private var line: Double = Double.NaN
    private var point: Int = 0

    override fun areaStart() {
        line = 0.0
    }

    override fun areaEnd() {
        line = Double.NaN
    }

    override fun lineStart() {
        point = 0
    }

    override fun lineEnd() {
        if (truthy(line) || (line != 0.0 && point == 1)) sink.close()
        line = 1.0 - line
    }

    override fun point(
        x: Double,
        y: Double,
    ) {
        when (point) {
            0 -> {
                point = 1
                if (truthy(line)) sink.lineTo(x, y) else sink.moveTo(x, y)
            }
            else -> {
                point = 2
                sink.lineTo(x, y)
            }
        }
    }
}

private class StepCurve(private val t: Double) : Curve() {
    override fun output(sink: PathSink): CurveOutput = StepOutput(sink, t)
}

private class StepOutput(
    private val sink: PathSink,
    private var t: Double,
) : CurveOutput {
    private var line: Double = Double.NaN
    private var point: Int = 0
    private var x: Double = Double.NaN
    private var y: Double = Double.NaN

    override fun areaStart() {
        line = 0.0
    }

    override fun areaEnd() {
        line = Double.NaN
    }

    override fun lineStart() {
        x = Double.NaN
        y = Double.NaN
        point = 0
    }

    override fun lineEnd() {
        if (t > 0.0 && t < 1.0 && point == 2) sink.lineTo(x, y)
        if (truthy(line) || (line != 0.0 && point == 1)) sink.close()
        if (line >= 0.0) {
            t = 1.0 - t
            line = 1.0 - line
        }
    }

    override fun point(
        x: Double,
        y: Double,
    ) {
        when (point) {
            0 -> {
                point = 1
                if (truthy(line)) sink.lineTo(x, y) else sink.moveTo(x, y)
            }
            1 -> {
                point = 2
                if (t <= 0.0) {
                    sink.lineTo(this.x, y)
                    sink.lineTo(x, y)
                } else {
                    val x1 = this.x * (1.0 - t) + x * t
                    sink.lineTo(x1, this.y)
                    sink.lineTo(x1, y)
                }
            }
            else -> {
                if (t <= 0.0) {
                    sink.lineTo(this.x, y)
                    sink.lineTo(x, y)
                } else {
                    val x1 = this.x * (1.0 - t) + x * t
                    sink.lineTo(x1, this.y)
                    sink.lineTo(x1, y)
                }
            }
        }
        this.x = x
        this.y = y
    }
}

private class BasisCurve : Curve() {
    override fun output(sink: PathSink): CurveOutput = BasisOutput(sink)
}

private class BasisOutput(private val sink: PathSink) : CurveOutput {
    private var line: Double = Double.NaN
    private var point: Int = 0
    private var x0: Double = Double.NaN
    private var x1: Double = Double.NaN
    private var y0: Double = Double.NaN
    private var y1: Double = Double.NaN

    override fun areaStart() {
        line = 0.0
    }

    override fun areaEnd() {
        line = Double.NaN
    }

    override fun lineStart() {
        x0 = Double.NaN
        x1 = Double.NaN
        y0 = Double.NaN
        y1 = Double.NaN
        point = 0
    }

    override fun lineEnd() {
        when (point) {
            3 -> {
                basisPoint(this, x1, y1)
                sink.lineTo(x1, y1)
            }
            2 -> sink.lineTo(x1, y1)
        }
        if (truthy(line) || (line != 0.0 && point == 1)) sink.close()
        line = 1.0 - line
    }

    override fun point(
        x: Double,
        y: Double,
    ) {
        when (point) {
            0 -> {
                point = 1
                if (truthy(line)) sink.lineTo(x, y) else sink.moveTo(x, y)
            }
            1 -> point = 2
            2 -> {
                point = 3
                sink.lineTo((5.0 * x0 + x1) / 6.0, (5.0 * y0 + y1) / 6.0)
                basisPoint(this, x, y)
            }
            else -> basisPoint(this, x, y)
        }
        x0 = x1
        x1 = x
        y0 = y1
        y1 = y
    }

    private fun basisPoint(
        state: BasisOutput,
        x: Double,
        y: Double,
    ) {
        state.sink.cubicTo(
            (2.0 * state.x0 + state.x1) / 3.0,
            (2.0 * state.y0 + state.y1) / 3.0,
            (state.x0 + 2.0 * state.x1) / 3.0,
            (state.y0 + 2.0 * state.y1) / 3.0,
            (state.x0 + 4.0 * state.x1 + x) / 6.0,
            (state.y0 + 4.0 * state.y1 + y) / 6.0,
        )
    }
}

private class CardinalCurve(private val tension: Double) : Curve() {
    override fun output(sink: PathSink): CurveOutput = CardinalOutput(sink, (1.0 - tension) / 6.0)
}

private class CardinalOutput(
    private val sink: PathSink,
    private val k: Double,
) : CurveOutput {
    private var line: Double = Double.NaN
    private var point: Int = 0
    private var x0: Double = Double.NaN
    private var x1: Double = Double.NaN
    private var x2: Double = Double.NaN
    private var y0: Double = Double.NaN
    private var y1: Double = Double.NaN
    private var y2: Double = Double.NaN

    override fun areaStart() {
        line = 0.0
    }

    override fun areaEnd() {
        line = Double.NaN
    }

    override fun lineStart() {
        x0 = Double.NaN
        x1 = Double.NaN
        x2 = Double.NaN
        y0 = Double.NaN
        y1 = Double.NaN
        y2 = Double.NaN
        point = 0
    }

    override fun lineEnd() {
        when (point) {
            2 -> sink.lineTo(x2, y2)
            3 -> cardinalPoint(this, x1, y1)
        }
        if (truthy(line) || (line != 0.0 && point == 1)) sink.close()
        line = 1.0 - line
    }

    override fun point(
        x: Double,
        y: Double,
    ) {
        when (point) {
            0 -> {
                point = 1
                if (truthy(line)) sink.lineTo(x, y) else sink.moveTo(x, y)
            }
            1 -> {
                point = 2
                x1 = x
                y1 = y
            }
            2 -> {
                point = 3
                cardinalPoint(this, x, y)
            }
            else -> cardinalPoint(this, x, y)
        }
        x0 = x1
        x1 = x2
        x2 = x
        y0 = y1
        y1 = y2
        y2 = y
    }

    private fun cardinalPoint(
        state: CardinalOutput,
        x: Double,
        y: Double,
    ) {
        state.sink.cubicTo(
            state.x1 + state.k * (state.x2 - state.x0),
            state.y1 + state.k * (state.y2 - state.y0),
            state.x2 + state.k * (state.x1 - x),
            state.y2 + state.k * (state.y1 - y),
            state.x2,
            state.y2,
        )
    }
}

private class CatmullRomCurve(private val alpha: Double) : Curve() {
    override fun output(sink: PathSink): CurveOutput =
        if (alpha == 0.0) CardinalOutput(sink, 1.0 / 6.0) else CatmullRomOutput(sink, alpha)
}

private class CatmullRomOutput(
    private val sink: PathSink,
    private val alpha: Double,
) : CurveOutput {
    private var line: Double = Double.NaN
    private var point: Int = 0
    private var x0: Double = Double.NaN
    private var x1: Double = Double.NaN
    private var x2: Double = Double.NaN
    private var y0: Double = Double.NaN
    private var y1: Double = Double.NaN
    private var y2: Double = Double.NaN
    private var l01a: Double = 0.0
    private var l12a: Double = 0.0
    private var l23a: Double = 0.0
    private var l012a: Double = 0.0
    private var l122a: Double = 0.0
    private var l232a: Double = 0.0

    override fun areaStart() {
        line = 0.0
    }

    override fun areaEnd() {
        line = Double.NaN
    }

    override fun lineStart() {
        x0 = Double.NaN
        x1 = Double.NaN
        x2 = Double.NaN
        y0 = Double.NaN
        y1 = Double.NaN
        y2 = Double.NaN
        l01a = 0.0
        l12a = 0.0
        l23a = 0.0
        l012a = 0.0
        l122a = 0.0
        l232a = 0.0
        point = 0
    }

    override fun lineEnd() {
        when (point) {
            2 -> sink.lineTo(x2, y2)
            3 -> point(x2, y2)
        }
        if (truthy(line) || (line != 0.0 && point == 1)) sink.close()
        line = 1.0 - line
    }

    override fun point(
        x: Double,
        y: Double,
    ) {
        if (point != 0) {
            val x23 = x2 - x
            val y23 = y2 - y
            l232a = (x23 * x23 + y23 * y23).pow(alpha)
            l23a = sqrt(l232a)
        }

        when (point) {
            0 -> {
                point = 1
                if (truthy(line)) sink.lineTo(x, y) else sink.moveTo(x, y)
            }
            1 -> point = 2
            2 -> {
                point = 3
                catmullPoint(this, x, y)
            }
            else -> catmullPoint(this, x, y)
        }

        l01a = l12a
        l12a = l23a
        l012a = l122a
        l122a = l232a
        x0 = x1
        x1 = x2
        x2 = x
        y0 = y1
        y1 = y2
        y2 = y
    }

    private fun catmullPoint(
        state: CatmullRomOutput,
        x: Double,
        y: Double,
    ) {
        var px1 = state.x1
        var py1 = state.y1
        var px2 = state.x2
        var py2 = state.y2
        val epsilon = 1e-12

        if (state.l01a > epsilon) {
            val a = 2.0 * state.l012a + 3.0 * state.l01a * state.l12a + state.l122a
            val n = 3.0 * state.l01a * (state.l01a + state.l12a)
            px1 = (px1 * a - state.x0 * state.l122a + state.x2 * state.l012a) / n
            py1 = (py1 * a - state.y0 * state.l122a + state.y2 * state.l012a) / n
        }
        if (state.l23a > epsilon) {
            val b = 2.0 * state.l232a + 3.0 * state.l23a * state.l12a + state.l122a
            val m = 3.0 * state.l23a * (state.l23a + state.l12a)
            px2 = (px2 * b + state.x1 * state.l232a - x * state.l122a) / m
            py2 = (py2 * b + state.y1 * state.l232a - y * state.l122a) / m
        }

        state.sink.cubicTo(px1, py1, px2, py2, state.x2, state.y2)
    }
}

private class MonotoneXCurve(private val reflect: Boolean) : Curve() {
    override fun output(sink: PathSink): CurveOutput {
        if (!reflect) return MonotoneXOutput(sink)
        val inner = MonotoneXOutput(ReflectSink(sink))
        return object : CurveOutput {
            override fun areaStart() = inner.areaStart()

            override fun areaEnd() = inner.areaEnd()

            override fun lineStart() = inner.lineStart()

            override fun lineEnd() = inner.lineEnd()

            override fun point(
                x: Double,
                y: Double,
            ) = inner.point(y, x)
        }
    }
}

private class ReflectSink(private val sink: PathSink) : PathSink {
    override fun moveTo(
        x: Double,
        y: Double,
    ) = sink.moveTo(y, x)

    override fun lineTo(
        x: Double,
        y: Double,
    ) = sink.lineTo(y, x)

    override fun quadTo(
        cx: Double,
        cy: Double,
        x: Double,
        y: Double,
    ) = sink.quadTo(cy, cx, y, x)

    override fun cubicTo(
        c1x: Double,
        c1y: Double,
        c2x: Double,
        c2y: Double,
        x: Double,
        y: Double,
    ) = sink.cubicTo(c1y, c1x, c2y, c2x, y, x)

    override fun close() = sink.close()
}

private class MonotoneXOutput(val sink: PathSink) : CurveOutput {
    private var line: Double = Double.NaN
    private var point: Int = 0
    var x0: Double = Double.NaN
    var x1: Double = Double.NaN
    var y0: Double = Double.NaN
    var y1: Double = Double.NaN
    var t0: Double = Double.NaN

    override fun areaStart() {
        line = 0.0
    }

    override fun areaEnd() {
        line = Double.NaN
    }

    override fun lineStart() {
        x0 = Double.NaN
        x1 = Double.NaN
        y0 = Double.NaN
        y1 = Double.NaN
        t0 = Double.NaN
        point = 0
    }

    override fun lineEnd() {
        when (point) {
            2 -> sink.lineTo(x1, y1)
            3 -> {
                val t1 = slope2(this, t0)
                monotonePoint(this, t0, t1)
            }
        }
        if (truthy(line) || (line != 0.0 && point == 1)) sink.close()
        line = 1.0 - line
    }

    override fun point(
        x: Double,
        y: Double,
    ) {
        var t1 = Double.NaN
        if (x == x1 && y == y1) return
        when (point) {
            0 -> {
                point = 1
                if (truthy(line)) sink.lineTo(x, y) else sink.moveTo(x, y)
            }
            1 -> point = 2
            2 -> {
                point = 3
                t1 = slope3(this, x, y)
                monotonePoint(this, slope2(this, t1), t1)
            }
            else -> {
                t1 = slope3(this, x, y)
                monotonePoint(this, t0, t1)
            }
        }
        x0 = x1
        x1 = x
        y0 = y1
        y1 = y
        t0 = t1
    }
}

private fun sign(value: Double): Int = if (value < 0.0) -1 else 1

private fun slope3(
    state: MonotoneXOutput,
    x2: Double,
    y2: Double,
): Double {
    val h0 = state.x1 - state.x0
    val h1 = x2 - state.x1
    val s0 = (state.y1 - state.y0) / if (h0 != 0.0) h0 else if (h1 < 0.0) -0.0 else 0.0
    val s1 = (y2 - state.y1) / if (h1 != 0.0) h1 else if (h0 < 0.0) -0.0 else 0.0
    val p = (s0 * h1 + s1 * h0) / (h0 + h1)
    val value = (sign(s0) + sign(s1)) * min(abs(s0), min(abs(s1), 0.5 * abs(p)))
    return if (value.isNaN() || value == 0.0) 0.0 else value
}

private fun slope2(
    state: MonotoneXOutput,
    t: Double,
): Double {
    val h = state.x1 - state.x0
    return if (h != 0.0) (3.0 * (state.y1 - state.y0) / h - t) / 2.0 else t
}

private fun monotonePoint(
    state: MonotoneXOutput,
    t0: Double,
    t1: Double,
) {
    val x0 = state.x0
    val y0 = state.y0
    val x1 = state.x1
    val y1 = state.y1
    val dx = (x1 - x0) / 3.0
    state.sink.cubicTo(x0 + dx, y0 + dx * t0, x1 - dx, y1 - dx * t1, x1, y1)
}

private class NaturalCurve : Curve() {
    override fun output(sink: PathSink): CurveOutput = NaturalOutput(sink)
}

private class NaturalOutput(private val sink: PathSink) : CurveOutput {
    private var line: Double = Double.NaN
    private var xs: MutableList<Double> = mutableListOf()
    private var ys: MutableList<Double> = mutableListOf()

    override fun areaStart() {
        line = 0.0
    }

    override fun areaEnd() {
        line = Double.NaN
    }

    override fun lineStart() {
        xs = mutableListOf()
        ys = mutableListOf()
    }

    override fun lineEnd() {
        val x = xs
        val y = ys
        val n = x.size
        if (n > 0) {
            if (truthy(line)) sink.lineTo(x[0], y[0]) else sink.moveTo(x[0], y[0])
            if (n == 2) {
                sink.lineTo(x[1], y[1])
            } else {
                val (firstX, secondX) = controlPoints(x)
                val (firstY, secondY) = controlPoints(y)
                for (index in 0 until n - 1) {
                    sink.cubicTo(
                        firstX[index],
                        firstY[index],
                        secondX[index],
                        secondY[index],
                        x[index + 1],
                        y[index + 1],
                    )
                }
            }
        }
        if (truthy(line) || (line != 0.0 && n == 1)) sink.close()
        line = 1.0 - line
    }

    override fun point(
        x: Double,
        y: Double,
    ) {
        xs.add(x)
        ys.add(y)
    }
}

/** See https://www.particleincell.com/2012/bezier-splines/ for the derivation. */
private fun controlPoints(values: List<Double>): Pair<DoubleArray, DoubleArray> {
    val n = values.size - 1
    val a = DoubleArray(n)
    val b = DoubleArray(n)
    val r = DoubleArray(n)
    a[0] = 0.0
    b[0] = 2.0
    r[0] = values[0] + 2.0 * values[1]
    for (index in 1 until n - 1) {
        a[index] = 1.0
        b[index] = 4.0
        r[index] = 4.0 * values[index] + 2.0 * values[index + 1]
    }
    a[n - 1] = 2.0
    b[n - 1] = 7.0
    r[n - 1] = 8.0 * values[n - 1] + values[n]
    for (index in 1 until n) {
        val m = a[index] / b[index - 1]
        b[index] -= m
        r[index] -= m * r[index - 1]
    }
    a[n - 1] = r[n - 1] / b[n - 1]
    for (index in n - 2 downTo 0) a[index] = (r[index] - a[index + 1]) / b[index]
    b[n - 1] = (values[n] + a[n - 1]) / 2.0
    for (index in 0 until n - 1) b[index] = 2.0 * values[index + 1] - a[index + 1]
    return a to b
}
