package io.hugouwu.d3mons.interpolate

import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.color.hsl
import io.hugouwu.d3mons.color.normalizeHue
import io.hugouwu.d3mons.color.oklab
import io.hugouwu.d3mons.color.oklch
import io.hugouwu.d3mons.color.rgb
import io.hugouwu.d3mons.color.toHsl
import io.hugouwu.d3mons.color.toOklab
import io.hugouwu.d3mons.color.toOklch
import kotlin.math.floor
import kotlin.math.round

/** The colour space a colour interpolation runs in. */
public enum class ColorSpace {
    Rgb,
    Hsl,
    Oklab,
    Oklch,
}

private val NUMBER_TOKEN = Regex("""[-+]?(?:\d+\.?\d*|\.?\d+)(?:[eE][-+]?\d+)?""")

/** Factories for the interpolators d3 exposes. */
public object Interpolators {
    /** Linear interpolation between two numbers. */
    public fun number(
        start: Double,
        end: Double,
    ): Interpolator<Double> = Interpolator { t -> start * (1.0 - t) + end * t }

    /** Like [number], rounded to the nearest integer — d3's `interpolateRound`. */
    public fun round(
        start: Double,
        end: Double,
    ): Interpolator<Double> {
        val delta = end - start
        return Interpolator { t -> roundToJs(start + delta * t) }
    }

    /** Interpolates two colours in [space], including their alpha. */
    public fun color(
        start: Color,
        end: Color,
        space: ColorSpace = ColorSpace.Oklab,
    ): Interpolator<Color> {
        val alpha = channel(start.opacity, end.opacity)
        return when (space) {
            ColorSpace.Rgb -> {
                val r = channel(start.red.toDouble(), end.red.toDouble())
                val g = channel(start.green.toDouble(), end.green.toDouble())
                val b = channel(start.blue.toDouble(), end.blue.toDouble())
                Interpolator { t -> rgb(r(t) / 255.0, g(t) / 255.0, b(t) / 255.0, alpha(t)) }
            }
            ColorSpace.Hsl -> {
                val from = start.toHsl()
                val to = end.toHsl()
                val h = hue(from.h, to.h)
                val s = channel(from.s, to.s)
                val l = channel(from.l, to.l)
                Interpolator { t -> hsl(h(t), s(t), l(t), alpha(t)) }
            }
            ColorSpace.Oklab -> {
                val from = start.toOklab()
                val to = end.toOklab()
                val l = channel(from.l, to.l)
                val a = channel(from.a, to.a)
                val b = channel(from.b, to.b)
                Interpolator { t -> oklab(l(t), a(t), b(t), alpha(t)) }
            }
            ColorSpace.Oklch -> {
                val from = start.toOklch()
                val to = end.toOklch()
                val l = channel(from.l, to.l)
                val c = channel(from.c, to.c)
                val h = hue(from.h, to.h)
                Interpolator { t -> oklch(l(t), c(t), h(t), alpha(t)) }
            }
        }
    }

    /** Interpolates two colours given as any string [Color.parse] accepts. */
    public fun color(
        start: String,
        end: String,
        space: ColorSpace = ColorSpace.Oklab,
    ): Interpolator<Color> {
        val from = Color.parse(start) ?: throw IllegalArgumentException("not a colour: \"$start\"")
        val to = Color.parse(end) ?: throw IllegalArgumentException("not a colour: \"$end\"")
        return color(from, to, space)
    }

    /** Interpolates two equal-length lists of numbers element by element. */
    public fun list(
        start: List<Double>,
        end: List<Double>,
    ): Interpolator<List<Double>> {
        require(start.size == end.size) {
            "lists must have the same size: ${start.size} != ${end.size}"
        }
        val parts = start.indices.map { number(start[it], end[it]) }
        return Interpolator { t -> parts.map { part -> part(t) } }
    }

    /**
     * Piecewise interpolation through evenly spaced [values], the colour ramp behind most palettes.
     */
    public fun piecewise(
        values: List<Color>,
        space: ColorSpace = ColorSpace.Oklab,
    ): Interpolator<Color> {
        require(values.isNotEmpty()) { "piecewise needs at least one colour" }
        if (values.size == 1) return Interpolator { values.first() }
        val steps = values.size - 1
        val parts = (0 until steps).map { color(values[it], values[it + 1], space) }
        return Interpolator { t ->
            val scaled = t * steps
            val index = floor(scaled).toInt().coerceIn(0, steps - 1)
            parts[index](scaled - index)
        }
    }

    /** Steps through [values] with no blending — d3's `interpolateDiscrete`. */
    public fun <T> discrete(values: List<T>): Interpolator<T> {
        require(values.isNotEmpty()) { "discrete needs at least one value" }
        val last = values.size - 1
        return Interpolator { t -> values[floor(t * values.size).toInt().coerceIn(0, last)] }
    }

    /**
     * Interpolates the numbers inside two strings, keeping the surrounding text — the trick behind
     * animating `translate(0 0)` or `stroke-width`.
     */
    public fun string(
        start: String,
        end: String,
    ): Interpolator<String> {
        val parts = mutableListOf<String?>()
        val slots = mutableListOf<Pair<Int, Interpolator<Double>>>()
        var index = -1
        var endScanned = 0
        var startFrom = 0
        var endFrom = 0

        while (true) {
            val from = NUMBER_TOKEN.find(start, startFrom) ?: break
            val to = NUMBER_TOKEN.find(end, endFrom) ?: break

            if (to.range.first > endScanned) {
                val between = end.substring(endScanned, to.range.first)
                val current = parts.getOrNull(index)
                if (current != null) parts[index] = current + between
                else parts.add(++index, between)
            }

            if (from.value == to.value) {
                val current = parts.getOrNull(index)
                if (current != null) parts[index] = current + to.value
                else parts.add(++index, to.value)
            } else {
                index++
                parts.add(null)
                slots += index to number(from.value.toDouble(), to.value.toDouble())
            }

            startFrom = from.range.last + 1
            endFrom = to.range.last + 1
            endScanned = endFrom
        }

        if (endScanned < end.length) {
            val rest = end.substring(endScanned)
            val current = parts.getOrNull(index)
            if (current != null) parts[index] = current + rest else parts.add(++index, rest)
        }

        if (parts.size < 2) {
            val only = slots.firstOrNull()
            if (only == null) return Interpolator { end }
            return Interpolator { t -> jsNumberText(only.second(t)) }
        }

        return Interpolator { t ->
            val rendered = parts.toMutableList()
            for ((slot, interpolator) in slots) rendered[slot] = jsNumberText(interpolator(t))
            rendered.joinToString(separator = "") { it ?: "" }
        }
    }
}

/** d3''s ogamma: a NaN endpoint means ''take the other end'', and a zero delta is constant. */
private fun channel(
    start: Double,
    end: Double,
): Interpolator<Double> {
    val delta = end - start
    if (delta != 0.0 && !delta.isNaN()) return Interpolator { t -> start + delta * t }
    return Interpolator { if (start.isNaN()) end else start }
}

private fun hue(
    start: Double,
    end: Double,
): Interpolator<Double> {
    if (start.isNaN() && end.isNaN()) return Interpolator { Double.NaN }
    if (start.isNaN()) return Interpolator { end }
    if (end.isNaN()) return Interpolator { start }
    var delta = end - start
    if (delta > 180.0 || delta < -180.0) delta -= 360.0 * round(delta / 360.0)
    return Interpolator { t -> normalizeHue(start + delta * t) }
}

private fun roundToJs(value: Double): Double = floor(value + 0.5)

/** Renders a double the way JavaScript's `+ ""` would, for string interpolation. */
private fun jsNumberText(value: Double): String {
    if (value.isNaN()) return "NaN"
    if (value.isInfinite()) return if (value < 0.0) "-Infinity" else "Infinity"
    if (value == 0.0) return "0"
    val integral = value.toLong()
    if (integral.toDouble() == value && value < 1e21 && value > -1e21) return integral.toString()
    return value.toString().removeSuffix(".0")
}
