package io.hugouwu.d3mons.motion

import io.hugouwu.d3mons.interpolate.Interpolator
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** A normalized-time remapping: `[0, 1]` in, usually `[0, 1]` out. */
public fun interface Easing {
    public operator fun invoke(t: Double): Double
}

/** d3-ease's curve families, with the same constants so they can be compared numerically. */
public object Easings {
    public val linear: Easing = Easing { it }

    public val quadIn: Easing = Easing { t -> t * t }
    public val quadOut: Easing = Easing { t -> t * (2.0 - t) }
    public val quadInOut: Easing = Easing { input ->
        var t = input * 2.0
        if (t <= 1.0) t * t / 2.0 else (--t * (2.0 - t) + 1.0) / 2.0
    }

    public val cubicIn: Easing = Easing { t -> t * t * t }
    public val cubicOut: Easing = Easing { t -> (t - 1.0) * (t - 1.0) * (t - 1.0) + 1.0 }
    public val cubicInOut: Easing = polyInOut(3.0)

    public fun polyIn(exponent: Double): Easing = Easing { t -> t.pow(exponent) }

    public fun polyOut(exponent: Double): Easing = Easing { t -> 1.0 - (1.0 - t).pow(exponent) }

    public fun polyInOut(exponent: Double): Easing = Easing { input ->
        var t = input * 2.0
        if (t <= 1.0) t.pow(exponent) / 2.0 else (2.0 - (2.0 - t).pow(exponent)) / 2.0
    }

    public val sinIn: Easing = Easing { t -> if (t == 1.0) 1.0 else 1.0 - cos(t * PI / 2.0) }
    public val sinOut: Easing = Easing { t -> sin(t * PI / 2.0) }
    public val sinInOut: Easing = Easing { t -> (1.0 - cos(PI * t)) / 2.0 }

    public val expIn: Easing = Easing { t -> tpmt(1.0 - t) }
    public val expOut: Easing = Easing { t -> 1.0 - tpmt(t) }
    public val expInOut: Easing = Easing { input ->
        var t = input * 2.0
        if (t <= 1.0) tpmt(1.0 - t) / 2.0 else (2.0 - tpmt(t - 1.0)) / 2.0
    }

    public val circleIn: Easing = Easing { t -> 1.0 - sqrt(1.0 - t * t) }
    public val circleOut: Easing = Easing { t -> sqrt(1.0 - (t - 1.0) * (t - 1.0)) }
    public val circleInOut: Easing = Easing { input ->
        var t = input * 2.0
        if (t <= 1.0) {
            (1.0 - sqrt(1.0 - t * t)) / 2.0
        } else {
            t -= 2.0
            (sqrt(1.0 - t * t) + 1.0) / 2.0
        }
    }

    public val bounceIn: Easing = Easing { t -> 1.0 - bounceOutAt(1.0 - t) }
    public val bounceOut: Easing = Easing { t -> bounceOutAt(t) }
    public val bounceInOut: Easing = Easing { input ->
        var t = input * 2.0
        if (t <= 1.0) (1.0 - bounceOutAt(1.0 - t)) / 2.0 else (bounceOutAt(t - 1.0) + 1.0) / 2.0
    }

    public fun backIn(overshoot: Double = 1.70158): Easing = Easing { t ->
        t * t * (overshoot * (t - 1.0) + t)
    }

    public fun backOut(overshoot: Double = 1.70158): Easing = Easing { t ->
        val u = t - 1.0
        u * u * ((u + 1.0) * overshoot + u) + 1.0
    }

    public fun backInOut(overshoot: Double = 1.70158): Easing = Easing { input ->
        var t = input * 2.0
        if (t < 1.0) {
            t * t * ((overshoot + 1.0) * t - overshoot) / 2.0
        } else {
            t -= 2.0
            (t * t * ((overshoot + 1.0) * t + overshoot) + 2.0) / 2.0
        }
    }

    public fun elasticIn(
        amplitude: Double = 1.0,
        period: Double = 0.3,
    ): Easing {
        val a = max(1.0, amplitude)
        val p = period / (2.0 * PI)
        val s = asin(1.0 / a) * p
        return Easing { t ->
            val u = t - 1.0
            a * tpmt(-u) * sin((s - u) / p)
        }
    }

    public fun elasticOut(
        amplitude: Double = 1.0,
        period: Double = 0.3,
    ): Easing {
        val a = max(1.0, amplitude)
        val p = period / (2.0 * PI)
        val s = asin(1.0 / a) * p
        return Easing { t -> 1.0 - a * tpmt(t) * sin((t + s) / p) }
    }

    public fun elasticInOut(
        amplitude: Double = 1.0,
        period: Double = 0.3,
    ): Easing {
        val a = max(1.0, amplitude)
        val p = period / (2.0 * PI)
        val s = asin(1.0 / a) * p
        return Easing { input ->
            val t = input * 2.0 - 1.0
            if (t < 0.0) {
                a * tpmt(-t) * sin((s - t) / p) / 2.0
            } else {
                (2.0 - a * tpmt(t) * sin((s + t) / p)) / 2.0
            }
        }
    }

    private const val B1 = 4.0 / 11.0
    private const val B2 = 6.0 / 11.0
    private const val B3 = 8.0 / 11.0
    private const val B4 = 3.0 / 4.0
    private const val B5 = 9.0 / 11.0
    private const val B6 = 10.0 / 11.0
    private const val B7 = 15.0 / 16.0
    private const val B8 = 21.0 / 22.0
    private const val B9 = 63.0 / 64.0
    private const val B0 = 1.0 / B1 / B1

    private fun bounceOutAt(t: Double): Double =
        when {
            t < B1 -> B0 * t * t
            t < B3 -> {
                val u = t - B2
                B0 * u * u + B4
            }
            t < B6 -> {
                val u = t - B5
                B0 * u * u + B7
            }
            else -> {
                val u = t - B8
                B0 * u * u + B9
            }
        }

    /** `(2^-10x - 2^-10) / (1 - 2^-10)`, d3's exponential helper. */
    private fun tpmt(x: Double): Double = (2.0.pow(-10.0 * x) - 0.0009765625) * 1.0009775171065494
}

/** A time-parameterized value in `[0, 1]`; the host owns the clock. */
public class Tween<T>
internal constructor(
    public val from: T,
    public val to: T,
    public val duration: Double,
    public val delay: Double,
    public val easing: Easing,
    private val interpolator: Interpolator<T>,
) {
    /** The value at elapsed [seconds], clamped to the tween's window. */
    public fun at(seconds: Double): T {
        val local = ((seconds - delay) / duration).coerceIn(0.0, 1.0)
        return interpolator(easing(local))
    }
}

/** Builds tweens by pairing two values with an [Interpolator]. */
public object Tweens {
    public fun <T> of(
        from: T,
        to: T,
        duration: Double,
        easing: Easing = Easings.cubicInOut,
        delay: Double = 0.0,
        interpolate: (T, T) -> Interpolator<T>,
    ): Tween<T> {
        require(duration > 0.0) { "duration must be positive, was $duration" }
        require(delay >= 0.0) { "delay must be >= 0, was $delay" }
        return Tween(from, to, duration, delay, easing, interpolate(from, to))
    }
}

/** One stop of a [Keyframes] timeline. */
public data class Keyframe<T>(
    val time: Double,
    val value: T,
    val easing: Easing = Easings.cubicInOut,
)

/** A sequence of values over normalized time, eased per segment. */
public class Keyframes<T>
internal constructor(
    private val frames: List<Keyframe<T>>,
    private val interpolate: (T, T) -> Interpolator<T>,
) {
    init {
        require(frames.size >= 2) { "keyframes need at least two stops, had ${frames.size}" }
    }

    public fun at(t: Double): T {
        val time = t.coerceIn(0.0, 1.0)
        var index = 0
        while (index < frames.lastIndex - 1 && time > frames[index + 1].time) index++
        val start = frames[index]
        val end = frames[index + 1]
        val span = end.time - start.time
        val local = if (span <= 0.0) 1.0 else ((time - start.time) / span).coerceIn(0.0, 1.0)
        return interpolate(start.value, end.value)(start.easing(local))
    }
}

/** Shorthand for building a [Keyframes] timeline over evenly spaced values. */
public fun <T> keyframes(
    values: List<T>,
    easing: Easing = Easings.cubicInOut,
    interpolate: (T, T) -> Interpolator<T>,
): Keyframes<T> {
    require(values.size >= 2) { "keyframes need at least two values, had ${values.size}" }
    val last = values.size - 1
    return Keyframes(
        values.mapIndexed { index, value -> Keyframe(index.toDouble() / last, value, easing) },
        interpolate,
    )
}
