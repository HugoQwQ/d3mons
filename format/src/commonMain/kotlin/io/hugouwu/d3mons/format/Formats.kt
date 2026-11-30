package io.hugouwu.d3mons.format

import kotlin.math.abs
import kotlin.math.floor

/** d3's number format: `Formats.number(",.2f")(1234.5)` renders `"1,234.50"`. */
public class NumberFormat
internal constructor(
    public val specifier: FormatSpecifier,
    private val render: (Double) -> String,
) : (Double) -> String {
    override fun invoke(value: Double): String = render(value)

    override fun toString(): String = specifier.toString()
}

private class TypeOutput(
    val text: String,
    val prefixExponent: Int? = null,
)

private const val THOUSANDS = ","

/** d3's default minus sign is U+2212, not the ASCII hyphen. */
private const val MINUS = "\u2212"

private val GROUPING = listOf(3)

private val PREFIXES =
    listOf("y", "z", "a", "f", "p", "n", "\u00B5", "m", "", "k", "M", "G", "T", "P", "E", "Z", "Y")

private val TYPES = setOf("%", "b", "c", "d", "e", "f", "g", "n", "o", "p", "r", "s", "X", "x")

private val SIGNIFICANT = setOf("g", "p", "r", "s")

/** Factories for d3-format's number formatting language. */
public object Formats {
    /** Compiles a specifier such as `",.2f"`, `"$,.2f"`, `".3s"` or `".0%"`. */
    public fun number(specifier: String = ""): NumberFormat =
        compile(parseFormatSpecifier(specifier))

    /** Parses a specifier without compiling it. */
    public fun specifier(specifier: String): FormatSpecifier = parseFormatSpecifier(specifier)

    /**
     * d3's `formatPrefix`: formats with a fixed SI prefix chosen from [value], so axis labels keep
     * one unit across a range.
     */
    public fun si(
        specifier: String = "",
        value: Double = 1.0,
    ): NumberFormat {
        val parsed = parseFormatSpecifier(specifier)
        val exponent = (floor((exponentOf(value) ?: 0) / 3.0).toInt().coerceIn(-8, 8)) * 3
        val scaled = compile(parsed.copy(type = "f"), extraSuffix = PREFIXES[8 + exponent / 3])
        val factor = pow10(-exponent)
        return NumberFormat(parsed) { scaled(factor * it) }
    }

    /** Digits needed after the decimal point to express [step] exactly. */
    public fun precisionFixed(step: Double): Int {
        if (step == 0.0) return 0
        return maxOf(0, -(exponentOf(step) ?: 0))
    }

    /** Digits needed for [step] when rendered under the SI prefix chosen for [value]. */
    public fun precisionPrefix(
        step: Double,
        value: Double,
    ): Int {
        val prefix = floor((exponentOf(value) ?: 0) / 3.0).toInt().coerceIn(-8, 8) * 3
        return maxOf(0, prefix - (exponentOf(step) ?: 0))
    }

    /** Digits needed to distinguish multiples of [step] up to [max]. */
    public fun precisionRound(
        step: Double,
        max: Double,
    ): Int {
        if (step == 0.0) return 0
        val upper = abs(max) - abs(step)
        return maxOf(0, (exponentOf(upper) ?: 0) - (exponentOf(step) ?: 0)) + 1
    }
}

private fun compile(
    spec: FormatSpecifier,
    extraPrefix: String = "",
    extraSuffix: String = "",
): NumberFormat {
    var fill = spec.fill
    var align = spec.align
    var zero = spec.zero
    var comma = spec.comma
    var precision = spec.precision
    var trim = spec.trim
    var type = spec.type
    val sign = spec.sign
    val width = spec.width ?: 0

    // "n" is an alias for ",g"; the empty type and any unknown type are an alias for ".12~g".
    if (type == "n") {
        comma = true
        type = "g"
    } else if (type !in TYPES) {
        if (precision == null) precision = 12
        trim = true
        type = "g"
    }

    if (zero || (fill == '0' && align == '=')) {
        zero = true
        fill = '0'
        align = '='
    }

    val prefix =
        extraPrefix +
            when (spec.symbol) {
                '$' -> "$"
                '#' ->
                    if (type == "b" || type == "o" || type == "x" || type == "X")
                        "0" + type.lowercase()
                    else ""
                else -> ""
            }

    val suffix =
        extraSuffix +
            when {
                spec.symbol == '$' -> ""
                type == "%" || type == "p" -> "%"
                else -> ""
            }

    val digits =
        when {
            precision == null -> 6
            type in SIGNIFICANT -> precision.coerceIn(1, 21)
            else -> precision.coerceIn(0, 20)
        }
    val mayCarrySuffix = type.length == 1 && type in "defgprs%"

    val render: (Double) -> String = { input ->
        var valuePrefix = prefix
        var valueSuffix = suffix
        var text: String
        var prefixExponent: Int? = null

        if (type == "c") {
            text = ""
            valueSuffix = jsNumber(input) + valueSuffix
        } else {
            var negative = input < 0.0 || 1.0 / input < 0.0
            val output =
                if (input.isNaN()) TypeOutput("NaN") else renderType(type, abs(input), digits)
            text = output.text
            prefixExponent = output.prefixExponent
            if (trim) text = trimZeros(text)

            // A negative value that rounds to zero, with no explicit positive sign, loses its sign.
            if (negative && text.toDoubleOrNull() == 0.0 && sign != '+') negative = false

            valuePrefix =
                (if (negative) {
                    if (sign == '(') "(" else MINUS
                } else if (sign == '-' || sign == '(') {
                    ""
                } else {
                    sign.toString()
                }) + valuePrefix

            valueSuffix =
                (if (type == "s" && prefixExponent != null) PREFIXES[8 + prefixExponent / 3]
                else "") + valueSuffix + (if (negative && sign == '(') ")" else "")

            if (mayCarrySuffix) {
                var index = 0
                while (index < text.length) {
                    val character = text[index]
                    if (character < '0' || character > '9') {
                        valueSuffix =
                            (if (character == '.') "." + text.substring(index + 1)
                            else text.substring(index)) + valueSuffix
                        text = text.substring(0, index)
                        break
                    }
                    index++
                }
            }
        }

        // Grouping happens before padding unless the padding is zeros, in which case it happens
        // after.
        if (comma && !zero) text = groupDigits(text, GROUPING, THOUSANDS)

        val length = valuePrefix.length + text.length + valueSuffix.length
        var padding = if (length < width) fill.toString().repeat(width - length) else ""

        if (comma && zero) {
            text =
                groupDigits(
                    padding + text,
                    GROUPING,
                    THOUSANDS,
                    if (padding.isNotEmpty()) width - valueSuffix.length else Int.MAX_VALUE,
                )
            padding = ""
        }

        when (align) {
            '<' -> valuePrefix + text + valueSuffix + padding
            '=' -> valuePrefix + padding + text + valueSuffix
            '^' -> {
                val half = padding.length / 2
                padding.substring(0, half) +
                    valuePrefix +
                    text +
                    valueSuffix +
                    padding.substring(half)
            }
            else -> padding + valuePrefix + text + valueSuffix
        }
    }

    return NumberFormat(spec, render)
}

private fun renderType(
    type: String,
    value: Double,
    precision: Int,
): TypeOutput =
    when (type) {
        "%" -> TypeOutput(toFixedJs(value * 100.0, precision))
        "b" ->
            TypeOutput(
                if (value.isFinite()) toRadix(integerDigits(value, withSign = false), 2)
                else jsNumber(value),
            )
        "c" -> TypeOutput(jsNumber(value))
        "d" -> TypeOutput(formatDecimal(value))
        "e" -> TypeOutput(toExponentialJs(value, precision))
        "f" -> TypeOutput(toFixedJs(value, precision))
        "g" -> TypeOutput(toPrecisionJs(value, precision))
        "o" ->
            TypeOutput(
                if (value.isFinite()) toRadix(integerDigits(value, withSign = false), 8)
                else jsNumber(value),
            )
        "p" -> TypeOutput(formatRounded(value * 100.0, precision))
        "r" -> TypeOutput(formatRounded(value, precision))
        "s" -> {
            val (text, prefixExponent) = formatPrefixAuto(value, precision)
            TypeOutput(text, prefixExponent)
        }
        "X" ->
            TypeOutput(
                (if (value.isFinite()) toRadix(integerDigits(value, withSign = false), 16)
                    else jsNumber(value))
                    .uppercase(),
            )
        "x" ->
            TypeOutput(
                if (value.isFinite()) toRadix(integerDigits(value, withSign = false), 16)
                else jsNumber(value),
            )
        else -> TypeOutput(toPrecisionJs(value, precision))
    }
