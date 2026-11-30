package io.hugouwu.d3mons.skiko

import io.hugouwu.d3mons.render.FontMetrics
import io.hugouwu.d3mons.render.TextMeasurer
import io.hugouwu.d3mons.render.TextRun
import io.hugouwu.d3mons.render.TextStyle
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontSlant
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.FontWidth
import org.jetbrains.skia.Typeface

/**
 * Text measurement through Skia, so axes laid out in core use the same metrics the canvas will draw
 * with.
 *
 * Fonts are resolved once per style and cached; nothing global is mutated.
 */
public class SkiaTextMeasurer(
    private val fontManager: FontMgr = FontMgr.default,
) : TextMeasurer {
    private val fonts: MutableMap<TextStyle, Font> = mutableMapOf()

    override fun metrics(style: TextStyle): FontMetrics {
        val metrics = fontFor(style).metrics
        return FontMetrics(
            ascent = -metrics.ascent.toDouble(),
            descent = metrics.descent.toDouble(),
        )
    }

    override fun measure(
        text: String,
        style: TextStyle,
    ): TextRun = TextRun(fontFor(style).measureTextWidth(text).toDouble())

    /**
     * The resolved font for [style]; the backend draws text with exactly the font that was
     * measured.
     */
    public fun fontFor(style: TextStyle): Font =
        fonts.getOrPut(style) {
            val skiaStyle =
                FontStyle(style.weight.coerceIn(1, 1000), FontWidth.NORMAL, FontSlant.UPRIGHT)
            Font(resolveTypeface(style.family, skiaStyle), style.size.toFloat())
        }

    private fun resolveTypeface(
        families: List<String>,
        skiaStyle: FontStyle,
    ): Typeface? {
        // Skia hands back an empty Typeface for unknown families; treat that as a miss so the
        // fallbacks (and the platform default) get a turn.
        val candidates =
            families + listOf("Segoe UI", "Arial", "Helvetica", "DejaVu Sans", "Noto Sans")
        for (family in candidates) {
            val typeface = fontManager.matchFamilyStyle(family, skiaStyle)
            if (typeface != null && typeface.familyName.isNotEmpty()) return typeface
        }
        return fontManager.matchFamilyStyle(null, skiaStyle)?.takeIf { it.familyName.isNotEmpty() }
    }
}
