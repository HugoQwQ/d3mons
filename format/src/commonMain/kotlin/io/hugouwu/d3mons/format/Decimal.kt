package io.hugouwu.d3mons.format

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

/**
 * Decimal helpers
 *
 * Rounding works on the shortest decimal representation of the double rather than its exact binary
 * expansion, so a value a hair below a decimal tie (for example `1.005`) can round differently than
 * in a JavaScript engine.
 */
internal class DecimalParts(
    val digits: String,
    val exponent: Int,
)

/** `Math.round` semantics: floor(x + 0.5), including its treatment of negative halves. */
internal fun roundJs(value: Double): Double = floor(value + 0.5)

/** `String(x)` for a double, JavaScript style. */
internal fun jsNumber(value: Double): String =
    when {
        value.isNaN() -> "NaN"
        value == Double.POSITIVE_INFINITY -> "Infinity"
        value == Double.NEGATIVE_INFINITY -> "-Infinity"
        value == 0.0 -> "0"
        abs(value) < 1e-6 || abs(value) >= 1e21 ->
            exponentialText(shortestParts(value), negative = value < 0.0)
        else -> plainText(shortestParts(value), negative = value < 0.0)
    }

/**
 * The decimal coefficient and exponent of [value], rounded to [precision] significant digits if
 * given.
 */
internal fun decimalParts(
    value: Double,
    precision: Int? = null,
): DecimalParts? {
    if (!value.isFinite() || value == 0.0) return null
    val exact = exactParts(abs(value))
    return if (precision == null) exact else roundSignificant(exact, precision)
}

internal fun exactParts(value: Double): DecimalParts {
    val bits = abs(value).toRawBits()
    val exponentBits = ((bits ushr 52) and 0x7FF).toInt()
    val mantissaBits = bits and 0x000FFFFFFFFFFFFFL
    val mantissa: Long
    val exponent2: Int
    if (exponentBits == 0) {
        mantissa = mantissaBits
        exponent2 = -1074
    } else {
        mantissa = mantissaBits or (1L shl 52)
        exponent2 = exponentBits - 1075
    }
    var digits = mantissa.toString()
    var scale = 0
    if (exponent2 >= 0) {
        repeat(exponent2) { digits = multiplyDigits(digits, 2) }
    } else {
        repeat(-exponent2) { digits = multiplyDigits(digits, 5) }
        scale = -exponent2
    }
    return DecimalParts(digits, digits.length - 1 - scale)
}

/** Multiplies a decimal digit string by a small factor. */
private fun multiplyDigits(
    digits: String,
    factor: Int,
): String {
    val out = StringBuilder(digits.length + 1)
    var carry = 0
    for (index in digits.length - 1 downTo 0) {
        val product = (digits[index] - '0') * factor + carry
        out.append('0' + (product % 10))
        carry = product / 10
    }
    while (carry > 0) {
        out.append('0' + (carry % 10))
        carry /= 10
    }
    return out.reverse().toString()
}

/** The shortest decimal that round-trips to [value], for String(x) semantics. */
internal fun shortestParts(value: Double): DecimalParts {
    val text = abs(value).toString()
    val exponentAt = text.indexOfFirst { it == 'E' || it == 'e' }
    val mantissa = if (exponentAt < 0) text else text.substring(0, exponentAt)
    val textExponent = if (exponentAt < 0) 0 else text.substring(exponentAt + 1).toInt()
    val intPart = mantissa.substringBefore('.')
    val fracPart = mantissa.substringAfter('.', "")
    val all = intPart + fracPart
    val first = all.indexOfFirst { it != '0' }
    val digits = all.substring(first).trimEnd('0').ifEmpty { "0" }
    return DecimalParts(digits, intPart.length - 1 - first + textExponent)
}

/** Rounds [parts] to [precision] significant digits, padding with zeros as d3's parts do. */
internal fun roundSignificant(
    parts: DecimalParts,
    precision: Int,
): DecimalParts {
    if (parts.digits.length <= precision) {
        return DecimalParts(parts.digits.padEnd(precision, '0'), parts.exponent)
    }
    val kept = parts.digits.substring(0, precision)
    val roundUp = parts.digits[precision] >= '5'
    if (!roundUp) return DecimalParts(kept, parts.exponent)
    val incremented = increment(kept)
    return if (incremented.length > kept.length) {
        // 999 → 1000: one more digit, so the exponent grows and the digits pad back to size.
        DecimalParts("1".padEnd(precision, '0'), parts.exponent + 1)
    } else {
        DecimalParts(incremented, parts.exponent)
    }
}

/** Adds one to a string of decimal digits. */
internal fun increment(digits: String): String {
    val builder = StringBuilder(digits)
    var index = builder.length - 1
    while (index >= 0) {
        if (builder[index] == '9') {
            builder[index] = '0'
            index--
        } else {
            builder[index] = builder[index] + 1
            return builder.toString()
        }
    }
    builder.insert(0, '1')
    return builder.toString()
}

/** `toFixed(precision)`. */
internal fun toFixedJs(
    value: Double,
    precision: Int,
): String {
    if (!value.isFinite()) return jsNumber(value)
    if (abs(value) >= 1e21) return jsNumber(value)
    if (value == 0.0) return fixedText("0", precision, negative = false)

    val parts = exactParts(value)
    val shift = parts.exponent - parts.digits.length + 1 + precision
    val integer =
        when {
            shift >= 0 -> parts.digits + "0".repeat(shift)
            else -> {
                val drop = -shift
                if (drop >= parts.digits.length) {
                    val roundUp = drop == parts.digits.length && parts.digits[0] >= '5'
                    if (roundUp) "1" else "0"
                } else {
                    val kept = parts.digits.substring(0, parts.digits.length - drop)
                    val next = parts.digits[parts.digits.length - drop]
                    if (next >= '5') increment(kept) else kept.ifEmpty { "0" }
                }
            }
        }
    return fixedText(integer, precision, negative = value < 0.0)
}

/** `toExponential(precision)`. */
internal fun toExponentialJs(
    value: Double,
    precision: Int,
): String {
    if (!value.isFinite()) return jsNumber(value)
    if (value == 0.0) return (if (precision == 0) "0" else "0." + "0".repeat(precision)) + "e+0"
    return exponentialText(
        roundSignificant(exactParts(value), precision + 1),
        negative = value < 0.0,
    )
}

/** `toPrecision(precision)`. */
internal fun toPrecisionJs(
    value: Double,
    precision: Int,
): String {
    if (!value.isFinite()) return jsNumber(value)
    if (value == 0.0) return if (precision == 1) "0" else "0." + "0".repeat(precision - 1)

    val parts = roundSignificant(exactParts(value), precision)
    if (parts.exponent < -6 || parts.exponent >= precision) {
        return exponentialText(parts, negative = value < 0.0)
    }
    val pointAt = parts.exponent + 1
    val body =
        when {
            pointAt <= 0 -> "0." + "0".repeat(-pointAt) + parts.digits
            pointAt >= parts.digits.length ->
                parts.digits + "0".repeat(pointAt - parts.digits.length)
            else -> parts.digits.substring(0, pointAt) + "." + parts.digits.substring(pointAt)
        }
    return (if (value < 0.0) "-" else "") + body
}

/** d3's `formatDecimal`: rounded integer text. */
internal fun formatDecimal(value: Double): String {
    if (value.isNaN()) return "NaN"
    if (value.isInfinite()) return if (value < 0.0) "\u2212\u221E" else "\u221E"
    return integerDigits(value, withSign = true)
}

/** d3's `formatRounded`: fixed decimal text to [precision] significant digits. */
internal fun formatRounded(
    value: Double,
    precision: Int,
): String {
    val parts = decimalParts(value, precision) ?: return jsNumber(value)
    return when {
        parts.exponent < 0 -> "0." + "0".repeat(-parts.exponent - 1) + parts.digits
        parts.digits.length > parts.exponent + 1 ->
            parts.digits.substring(0, parts.exponent + 1) +
                "." +
                parts.digits.substring(parts.exponent + 1)
        else -> parts.digits + "0".repeat(parts.exponent - parts.digits.length + 1)
    }
}

/** The integer digits of `roundJs(value)`, without sign or separators. */
internal fun integerDigits(
    value: Double,
    withSign: Boolean,
): String {
    val rounded = roundJs(value)
    val negative = rounded < 0.0
    val magnitude = abs(rounded)
    val digits =
        when {
            magnitude == 0.0 -> "0"
            magnitude < 1e21 -> {
                val text = magnitude.toString()
                if (text.contains('E') || text.contains('e'))
                    plainText(shortestParts(magnitude), negative = false)
                else text.substringBefore('.')
            }
            else -> {
                val parts = shortestParts(magnitude)
                parts.digits + "0".repeat(maxOf(0, parts.exponent - parts.digits.length + 1))
            }
        }
    return if (negative && withSign) "-$digits" else digits
}

/** Converts integer decimal [digits] to [radix], exact for any size. */
internal fun toRadix(
    digits: String,
    radix: Int,
): String {
    if (digits == "0") return "0"
    val characters = "0123456789abcdefghijklmnopqrstuvwxyz"
    var current = digits
    val out = StringBuilder()
    while (current.isNotEmpty() && current != "0") {
        var remainder = 0
        val quotient = StringBuilder()
        for (character in current) {
            val accumulator = remainder * 10 + (character - '0')
            val digit = accumulator / radix
            remainder = accumulator % radix
            if (quotient.isNotEmpty() || digit != 0) quotient.append(characters[digit])
        }
        out.append(characters[remainder])
        current = quotient.toString()
    }
    return out.reverse().toString().ifEmpty { "0" }
}

/** d3's `formatTrim`: drops insignificant zeros from the fraction. */
internal fun trimZeros(text: String): String {
    var firstZero = -1
    var lastZero = -1
    var index = 1
    while (index < text.length) {
        when (val character = text[index]) {
            '.' -> {
                firstZero = index
                lastZero = index
            }
            '0' -> {
                if (firstZero == 0) firstZero = index
                lastZero = index
            }
            else -> {
                if (character !in '0'..'9') break
                if (firstZero > 0) firstZero = 0
            }
        }
        index++
    }
    return if (firstZero > 0) text.substring(0, firstZero) + text.substring(lastZero + 1) else text
}

/** d3's `formatGroup`: inserts thousands separators, respecting a target [width]. */
internal fun groupDigits(
    value: String,
    grouping: List<Int>,
    thousands: String,
    width: Int = Int.MAX_VALUE,
): String {
    var index = value.length
    val chunks = mutableListOf<String>()
    var groupingIndex = 0
    var length = 0
    var step = grouping[0]
    while (index > 0 && step > 0) {
        if (length + step + 1 > width) step = maxOf(1, width - length)
        index -= step
        // JavaScript's String.prototype.substring clamps at zero; Kotlin's does not.
        chunks += value.substring(maxOf(0, index), minOf(value.length, index + step))
        length += step + 1
        if (length > width) break
        groupingIndex = (groupingIndex + 1) % grouping.size
        step = grouping[groupingIndex]
    }
    return chunks.reversed().joinToString(thousands)
}

/** d3's `formatPrefixAuto`: coefficient plus the exponent that the SI prefix consumes. */
internal fun formatPrefixAuto(
    value: Double,
    precision: Int,
): Pair<String, Int?> {
    val parts = decimalParts(value, precision)
    if (parts == null) return toPrecisionJs(value, precision) to null
    val prefixExponent = floor(parts.exponent / 3.0).toInt().coerceIn(-8, 8) * 3
    val pointAt = parts.exponent - prefixExponent + 1
    val text =
        when {
            pointAt == parts.digits.length -> parts.digits
            pointAt > parts.digits.length ->
                parts.digits + "0".repeat(pointAt - parts.digits.length)
            pointAt > 0 ->
                parts.digits.substring(0, pointAt) + "." + parts.digits.substring(pointAt)
            else ->
                "0." +
                    "0".repeat(1 - pointAt) +
                    decimalParts(value, maxOf(0, precision + pointAt - 1))!!.digits
        }
    return text to prefixExponent
}

/** The exponent of [value] as d3 computes it, for `precisionFixed` and friends. */
internal fun exponentOf(value: Double): Int? = decimalParts(abs(value))?.exponent

private fun plainText(
    parts: DecimalParts,
    negative: Boolean,
): String {
    val pointAt = parts.exponent + 1
    val body =
        when {
            pointAt <= 0 -> "0." + "0".repeat(-pointAt) + parts.digits
            pointAt >= parts.digits.length ->
                parts.digits + "0".repeat(pointAt - parts.digits.length)
            else -> parts.digits.substring(0, pointAt) + "." + parts.digits.substring(pointAt)
        }
    return (if (negative) "-" else "") + body
}

private fun exponentialText(
    parts: DecimalParts,
    negative: Boolean,
): String {
    val mantissa =
        if (parts.digits.length == 1) parts.digits else parts.digits[0] + "." + parts.digits.drop(1)
    return (if (negative) "-" else "") +
        mantissa +
        "e" +
        (if (parts.exponent < 0) "-" else "+") +
        abs(parts.exponent)
}

private fun fixedText(
    integerDigits: String,
    precision: Int,
    negative: Boolean,
): String {
    val sign = if (negative) "-" else ""
    if (precision == 0) return sign + integerDigits
    val padded = integerDigits.padStart(precision + 1, '0')
    return sign +
        padded.substring(0, padded.length - precision) +
        "." +
        padded.substring(padded.length - precision)
}

internal fun pow10(exponent: Int): Double = 10.0.pow(exponent.toDouble())
