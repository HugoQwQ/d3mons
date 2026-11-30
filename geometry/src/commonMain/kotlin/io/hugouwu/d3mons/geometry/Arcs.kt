package io.hugouwu.d3mons.geometry

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

private const val TAU: Double = PI * 2.0

/**
 * Appends a circular arc as cubic segments.
 *
 * SVG's `A` verb is deliberately absent from [PathSink], so arcs are approximated the standard way:
 * one cubic per quarter turn or less, with a worst-case radial error under 0.03 %. Every backend —
 * Skia, Compose, SVG — therefore draws identical geometry.
 */
public fun PathSink.arc(
    cx: Double,
    cy: Double,
    radius: Double,
    startAngle: Double,
    endAngle: Double,
    anticlockwise: Boolean = false,
) {
    if (!(radius > 0.0)) return
    var sweep = endAngle - startAngle
    if (anticlockwise) {
        if (sweep > 0.0) sweep -= TAU
    } else {
        if (sweep < 0.0) sweep += TAU
    }
    if (sweep == 0.0) return

    val segments = ceil(abs(sweep) / (PI / 2.0)).toInt().coerceAtLeast(1)
    val step = sweep / segments
    val handle = 4.0 / 3.0 * tan(step / 4.0)
    var angle = startAngle
    repeat(segments) {
        val next = angle + step
        val x0 = cx + radius * cos(angle)
        val y0 = cy + radius * sin(angle)
        val x1 = cx + radius * cos(next)
        val y1 = cy + radius * sin(next)
        cubicTo(
            x0 - handle * radius * sin(angle),
            y0 + handle * radius * cos(angle),
            x1 + handle * radius * sin(next),
            y1 - handle * radius * cos(next),
            x1,
            y1,
        )
        angle = next
    }
}

/** Appends an axis-aligned rectangle as a closed subpath. */
public fun PathSink.rect(
    left: Double,
    top: Double,
    width: Double,
    height: Double,
) {
    moveTo(left, top)
    lineTo(left + width, top)
    lineTo(left + width, top + height)
    lineTo(left, top + height)
    close()
}
