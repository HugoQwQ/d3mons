package io.hugouwu.d3mons.shape

import io.hugouwu.d3mons.geometry.Path
import io.hugouwu.d3mons.geometry.PathBuilder
import io.hugouwu.d3mons.geometry.PathSink
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.geometry.arc
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal const val TAU: Double = PI * 2.0
private const val EPSILON = 1e-12

/**
 * An arc generator: a circular or annular sector, d3's `arc` without rounded corners.
 *
 * Angles are in radians, measured clockwise from twelve o'clock, matching d3 and [Pie].
 */
public class Arc
internal constructor(
    public val innerRadius: Double = 0.0,
    public val outerRadius: Double = 1.0,
    public val startAngle: Double = 0.0,
    public val endAngle: Double = TAU,
    public val padAngle: Double = 0.0,
    public val padRadius: Double? = null,
) {
    public fun innerRadius(value: Double): Arc =
        Arc(value, outerRadius, startAngle, endAngle, padAngle, padRadius)

    public fun outerRadius(value: Double): Arc =
        Arc(innerRadius, value, startAngle, endAngle, padAngle, padRadius)

    public fun startAngle(value: Double): Arc =
        Arc(innerRadius, outerRadius, value, endAngle, padAngle, padRadius)

    public fun endAngle(value: Double): Arc =
        Arc(innerRadius, outerRadius, startAngle, value, padAngle, padRadius)

    public fun padAngle(value: Double): Arc =
        Arc(innerRadius, outerRadius, startAngle, endAngle, value, padRadius)

    public fun padRadius(value: Double?): Arc =
        Arc(innerRadius, outerRadius, startAngle, endAngle, padAngle, value)

    /** The midpoint of the arc, in the arc's own coordinate system. */
    public fun centroid(): Point {
        val radius = (innerRadius + outerRadius) / 2.0
        val angle = (startAngle + endAngle) / 2.0 - PI / 2.0
        return Point(cos(angle) * radius, sin(angle) * radius)
    }

    public fun generate(sink: PathSink) {
        var r0 = innerRadius
        var r1 = outerRadius
        if (r1 < r0) {
            val swap = r1
            r1 = r0
            r0 = swap
        }

        val a0 = startAngle - PI / 2.0
        val a1 = endAngle - PI / 2.0
        val da = abs(a1 - a0)
        val clockwise = a1 > a0

        when {
            !(r1 > EPSILON) -> sink.moveTo(0.0, 0.0)
            da > TAU - EPSILON -> {
                sink.moveTo(r1 * cos(a0), r1 * sin(a0))
                sink.arc(0.0, 0.0, r1, a0, a1, anticlockwise = !clockwise)
                if (r0 > EPSILON) {
                    sink.moveTo(r0 * cos(a1), r0 * sin(a1))
                    sink.arc(0.0, 0.0, r0, a1, a0, anticlockwise = clockwise)
                }
            }
            else -> {
                var outerStart = a0
                var outerEnd = a1
                var innerStart = a0
                var innerEnd = a1
                var innerDelta = da
                var outerDelta = da
                var innerPad = 0.0
                var outerPad = 0.0

                val halfPad = padAngle / 2.0
                if (halfPad > EPSILON) {
                    val radius = padRadius ?: sqrt(r0 * r0 + r1 * r1)
                    innerPad = asin(radius / r0 * sin(halfPad))
                    outerPad = asin(radius / r1 * sin(halfPad))

                    if (innerDelta - innerPad * 2.0 > EPSILON) {
                        val signed = if (clockwise) innerPad else -innerPad
                        innerStart += signed
                        innerEnd -= signed
                        innerDelta -= innerPad * 2.0
                    } else {
                        innerDelta = 0.0
                        innerStart = (a0 + a1) / 2.0
                        innerEnd = innerStart
                    }

                    if (outerDelta - outerPad * 2.0 > EPSILON) {
                        val signed = if (clockwise) outerPad else -outerPad
                        outerStart += signed
                        outerEnd -= signed
                        outerDelta -= outerPad * 2.0
                    } else {
                        outerDelta = 0.0
                        outerStart = (a0 + a1) / 2.0
                        outerEnd = outerStart
                    }
                }

                val x01 = r1 * cos(outerStart)
                val y01 = r1 * sin(outerStart)
                val x10 = r0 * cos(innerEnd)
                val y10 = r0 * sin(innerEnd)

                sink.moveTo(x01, y01)
                if (outerDelta > EPSILON) {
                    sink.arc(0.0, 0.0, r1, outerStart, outerEnd, anticlockwise = !clockwise)
                }

                // The outer arc left the pen at the outer radius; step in to the inner circle
                // before drawing it, exactly as d3's path context inserts a lineTo here.
                sink.lineTo(x10, y10)
                if (r0 > EPSILON && innerDelta > EPSILON) {
                    sink.arc(0.0, 0.0, r0, innerEnd, innerStart, anticlockwise = clockwise)
                }
                sink.close()
            }
        }
    }

    public fun toPath(): Path {
        val builder = PathBuilder()
        generate(builder)
        return builder.build()
    }
}
