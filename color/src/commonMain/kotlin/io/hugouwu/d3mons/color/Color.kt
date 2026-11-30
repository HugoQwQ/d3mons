package io.hugouwu.d3mons.color

import kotlin.math.roundToInt

/**
 * A colour: 8 bits per channel, sRGB, packed as `0xAARRGGBB`.
 *
 * Perceptual work (OKLab/OKLCH interpolation) is computed in [Double] and quantised back into this
 * type, so storage stays cheap while gradients stay accurate.
 */
@JvmInline
public value class Color(public val argb: Int) {
    public val alpha: Int
        get() = (argb ushr 24) and 0xFF

    public val red: Int
        get() = (argb ushr 16) and 0xFF

    public val green: Int
        get() = (argb ushr 8) and 0xFF

    public val blue: Int
        get() = argb and 0xFF

    public val opacity: Double
        get() = alpha / 255.0

    public fun withAlpha(alpha: Int): Color =
        Color((argb and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24))

    public fun withAlpha(opacity: Double): Color =
        withAlpha((opacity.coerceIn(0.0, 1.0) * 255.0).roundToInt())

    /** `#rrggbb`, or `#rrggbbaa` when the colour is not opaque. */
    public fun toHex(): String {
        val rgb = (argb and 0xFFFFFF).toString(16).padStart(6, '0')
        return if (alpha == 255) "#$rgb" else "#$rgb${alpha.toString(16).padStart(2, '0')}"
    }

    public override fun toString(): String = toHex()

    public companion object {
        public val Transparent: Color = Color(0x00000000)

        public val Black: Color = Color(0xFF000000.toInt())

        public val White: Color = Color(0xFFFFFFFF.toInt())

        public fun rgb(
            red: Int,
            green: Int,
            blue: Int,
        ): Color = rgba(red, green, blue, 255)

        public fun rgba(
            red: Int,
            green: Int,
            blue: Int,
            alpha: Int,
        ): Color =
            Color(
                (alpha.coerceIn(0, 255) shl 24) or
                    (red.coerceIn(0, 255) shl 16) or
                    (green.coerceIn(0, 255) shl 8) or
                    blue.coerceIn(0, 255),
            )

        public fun rgba(
            red: Int,
            green: Int,
            blue: Int,
            opacity: Double,
        ): Color = rgba(red, green, blue, (opacity.coerceIn(0.0, 1.0) * 255.0).roundToInt())

        /**
         * Parses `#rgb`, `#rrggbb`, `#rrggbbaa`, `rgb(r g b)`, `rgb(r, g, b)`, `rgba(r, g, b, a)`
         * and the same with percentages for channels. Returns `null` for anything else — colour
         * parsing never guesses.
         */
        public fun parse(spec: String): Color? {
            val text = spec.trim().lowercase()
            return when {
                text.startsWith("#") -> parseHex(text.removePrefix("#"))
                text.startsWith("rgb(") || text.startsWith("rgba(") -> parseFunction(text)
                else -> null
            }
        }

        private fun parseHex(hex: String): Color? {
            val expanded =
                when (hex.length) {
                    3 -> hex.map { "$it$it" }.joinToString("")
                    4 -> hex.map { "$it$it" }.joinToString("")
                    6,
                    8 -> hex
                    else -> return null
                }
            val value = expanded.toLongOrNull(16) ?: return null
            return when (expanded.length) {
                6 -> Color((0xFF000000L or value).toInt())
                else -> {
                    // CSS writes eight-digit hex as #rrggbbaa; the value is packed as 0xAARRGGBB.
                    val rgb = ((value ushr 8) and 0xFFFFFF).toInt()
                    val alpha = (value and 0xFF).toInt()
                    Color((alpha shl 24) or rgb)
                }
            }
        }

        private fun parseFunction(text: String): Color? {
            val open = text.indexOf('(')
            val close = text.lastIndexOf(')')
            if (open < 0 || close < open) return null
            val parts =
                text.substring(open + 1, close).split(',', ' ', '/').filter { it.isNotBlank() }
            if (parts.size !in 3..4) return null

            val red = parseChannel(parts[0]) ?: return null
            val green = parseChannel(parts[1]) ?: return null
            val blue = parseChannel(parts[2]) ?: return null
            val alpha = if (parts.size == 4) parseOpacity(parts[3]) ?: return null else 255
            return rgba(red, green, blue, alpha)
        }

        private fun parseChannel(part: String): Int? {
            if (part.endsWith("%")) {
                val percent = part.removeSuffix("%").toDoubleOrNull() ?: return null
                return (percent.coerceIn(0.0, 100.0) / 100.0 * 255.0).roundToInt()
            }
            val value = part.toDoubleOrNull() ?: return null
            return value.coerceIn(0.0, 255.0).roundToInt()
        }

        private fun parseOpacity(part: String): Int? {
            if (part.endsWith("%")) {
                val percent = part.removeSuffix("%").toDoubleOrNull() ?: return null
                return (percent.coerceIn(0.0, 100.0) / 100.0 * 255.0).roundToInt()
            }
            val value = part.toDoubleOrNull() ?: return null
            return (value.coerceIn(0.0, 1.0) * 255.0).roundToInt()
        }
    }
}
