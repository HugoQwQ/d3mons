package io.hugouwu.d3mons.color

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** Linear sRGB, channels in `[0, 1]`. */
public data class Rgb(val r: Double, val g: Double, val b: Double)

/** HSL, hue in degrees, saturation and lightness in `[0, 1]`; hue is `NaN` for greys. */
public data class Hsl(val h: Double, val s: Double, val l: Double)

/** OKLab, the perceptual space d3mons interpolates in by default. */
public data class Oklab(val l: Double, val a: Double, val b: Double)

/** OKLCH: polar OKLab, hue in degrees, `NaN` for greys. */
public data class Oklch(val l: Double, val c: Double, val h: Double)

public fun Color.toRgb(): Rgb = Rgb(red / 255.0, green / 255.0, blue / 255.0)

public fun Color.toHsl(): Hsl {
    val rgb = toRgb()
    val maximum = max(rgb.r, max(rgb.g, rgb.b))
    val minimum = min(rgb.r, min(rgb.g, rgb.b))
    val lightness = (maximum + minimum) / 2.0
    val delta = maximum - minimum
    if (delta == 0.0) {
        // d3 leaves black and white with a NaN saturation so interpolation takes the other end's
        val saturation = if (lightness > 0.0 && lightness < 1.0) 0.0 else Double.NaN
        return Hsl(Double.NaN, saturation, lightness)
    }

    val saturation =
        if (lightness < 0.5) delta / (maximum + minimum) else delta / (2.0 - maximum - minimum)
    val hueDegrees =
        when (maximum) {
            rgb.r -> (rgb.g - rgb.b) / delta + (if (rgb.g < rgb.b) 6.0 else 0.0)
            rgb.g -> (rgb.b - rgb.r) / delta + 2.0
            else -> (rgb.r - rgb.g) / delta + 4.0
        }
    return Hsl(normalizeHue(hueDegrees * 60.0), saturation, lightness)
}

public fun Color.toOklab(): Oklab {
    val rgb = toRgb()
    val r = srgbToLinear(rgb.r)
    val g = srgbToLinear(rgb.g)
    val b = srgbToLinear(rgb.b)

    val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
    val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
    val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)

    return Oklab(
        l = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
        a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
        b = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s,
    )
}

public fun Color.toOklch(): Oklch {
    val lab = toOklab()
    // An 8-bit grey has no hue by construction, even though float maths leaves a residue.
    if (red == green && green == blue) return Oklch(lab.l, 0.0, Double.NaN)
    val chroma = hypot(lab.a, lab.b)
    val hue = if (chroma < 1e-12) Double.NaN else normalizeHue(atan2(lab.b, lab.a) * 180.0 / PI)
    return Oklch(lab.l, chroma, hue)
}

/** Builds an sRGB colour from linear channels, clamping out-of-gamut results. */
public fun rgb(
    r: Double,
    g: Double,
    b: Double,
    alpha: Double = 1.0,
): Color = Color.rgba(channel(r), channel(g), channel(b), alpha)

public fun hsl(
    h: Double,
    s: Double,
    l: Double,
    alpha: Double = 1.0,
): Color {
    val saturation = s.coerceIn(0.0, 1.0)
    val lightness = l.coerceIn(0.0, 1.0)
    if (saturation == 0.0 || h.isNaN()) {
        val grey = channel(lightness)
        return Color.rgba(grey, grey, grey, alpha)
    }

    val hue = normalizeHue(h)
    // d3's exact formulation, so channel rounding lands on the same side of .5 as d3's.
    val m2 =
        if (lightness <= 0.5) {
            lightness * (1.0 + saturation)
        } else {
            lightness + saturation - lightness * saturation
        }
    val m1 = 2.0 * lightness - m2

    fun channelAt(offset: Double): Int {
        val unit = normalizeHue(hue + offset)
        val value =
            when {
                unit < 60.0 -> m1 + (m2 - m1) * unit / 60.0
                unit < 180.0 -> m2
                unit < 240.0 -> m1 + (m2 - m1) * (240.0 - unit) / 60.0
                else -> m1
            }
        return channel(value)
    }

    return Color.rgba(channelAt(120.0), channelAt(0.0), channelAt(-120.0), alpha)
}

public fun oklab(
    l: Double,
    a: Double,
    b: Double,
    alpha: Double = 1.0,
): Color {
    val l3 = (l + 0.3963377774 * a + 0.2158037573 * b).let { it * it * it }
    val m3 = (l - 0.1055613458 * a - 0.0638541728 * b).let { it * it * it }
    val s3 = (l - 0.0894841775 * a - 1.2914855480 * b).let { it * it * it }

    return rgb(
        r = linearToSrgb(4.0767416621 * l3 - 3.3077115913 * m3 + 0.2309699292 * s3),
        g = linearToSrgb(-1.2684380046 * l3 + 2.6097574011 * m3 - 0.3413193965 * s3),
        b = linearToSrgb(-0.0041960863 * l3 - 0.7034186147 * m3 + 1.7076147010 * s3),
        alpha = alpha,
    )
}

public fun oklch(
    l: Double,
    c: Double,
    h: Double,
    alpha: Double = 1.0,
): Color {
    if (c == 0.0 || h.isNaN()) return oklab(l, 0.0, 0.0, alpha)
    val radians = h * PI / 180.0
    return oklab(l, c * cos(radians), c * sin(radians), alpha)
}

public fun normalizeHue(degrees: Double): Double {
    val wrapped = degrees % 360.0
    return if (wrapped < 0.0) wrapped + 360.0 else if (wrapped == 360.0) 0.0 else wrapped
}

private fun channel(value: Double): Int = (value.coerceIn(0.0, 1.0) * 255.0).roundToInt()

private fun srgbToLinear(value: Double): Double =
    if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)

private fun linearToSrgb(value: Double): Double {
    if (value <= 0.0031308) return 12.92 * value
    return 1.055 * value.coerceAtLeast(0.0).pow(1.0 / 2.4) - 0.055
}
