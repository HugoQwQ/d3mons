package io.hugouwu.d3mons.format

/**
 * A parsed d3 format specifier: `[[fill]align][sign][symbol][0][width][,][.precision][~][type]`.
 */
public data class FormatSpecifier(
    public val fill: Char = ' ',
    public val align: Char = '>',
    public val sign: Char = '-',
    public val symbol: Char? = null,
    public val zero: Boolean = false,
    public val width: Int? = null,
    public val comma: Boolean = false,
    public val precision: Int? = null,
    public val trim: Boolean = false,
    public val type: String = "",
) {
    override fun toString(): String = buildString {
        append(fill)
        append(align)
        append(sign)
        symbol?.let { append(it) }
        if (zero) append('0')
        width?.let { append(maxOf(1, it)) }
        if (comma) append(',')
        precision?.let { append('.').append(maxOf(0, it)) }
        if (trim) append('~')
        append(type)
    }
}

private val SPECIFIER =
    Regex(
        """^(?:(.)?([<>=^]))?([+\-( ])?([$#])?(0)?(\d+)?(,)?(\.\d+)?(~)?([a-z%])?$""",
        RegexOption.IGNORE_CASE,
    )

/** Parses a format specifier, throwing [IllegalArgumentException] rather than guessing. */
public fun parseFormatSpecifier(specifier: String): FormatSpecifier {
    val match =
        SPECIFIER.matchEntire(specifier)
            ?: throw IllegalArgumentException("invalid format specifier: \"$specifier\"")

    fun group(index: Int): String? = match.groups[index]?.value

    return FormatSpecifier(
        fill = group(1)?.first() ?: ' ',
        align = group(2)?.first() ?: '>',
        sign = group(3)?.first() ?: '-',
        symbol = group(4)?.first(),
        zero = group(5) != null,
        width = group(6)?.toIntOrNull(),
        comma = group(7) != null,
        precision = group(8)?.drop(1)?.toIntOrNull(),
        trim = group(9) != null,
        type = group(10) ?: "",
    )
}
