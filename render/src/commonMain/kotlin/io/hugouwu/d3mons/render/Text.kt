package io.hugouwu.d3mons.render

import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.geometry.Rect
import kotlin.math.max

/** Where [at] sits relative to the text: its left edge, centre or right edge. */
public enum class Anchor {
    Start,
    Middle,
    End,
}

public data class TextStyle(
    public val family: List<String> = listOf("sans-serif"),
    public val size: Double = 12.0,
    public val weight: Int = 400,
    public val letterSpacing: Double = 0.0,
    public val lineHeight: Double = size * 1.2,
) {
    init {
        require(size > 0.0) { "font size must be positive, was $size" }
        require(weight in 1..1000) { "font weight must be in 1..1000, was $weight" }
    }
}

public data class FontMetrics(
    public val ascent: Double,
    public val descent: Double,
)

public data class TextRun(
    public val advance: Double,
)

/**
 * The only platform-dependent input to layout: advance widths and font metrics.
 *
 * Implementations must be free of global state; the same `(text, style)` pair must always measure
 * the same.
 */
public interface TextMeasurer {
    public fun metrics(style: TextStyle): FontMetrics

    public fun measure(
        text: String,
        style: TextStyle,
    ): TextRun
}

/**
 * A deterministic approximation: every glyph is `advanceRatio × size` wide.
 *
 * Suitable for tests, SVG export and anywhere a byte-stable result matters more than the installed
 * font.
 */
public class FixedWidthTextMeasurer(
    private val advanceRatio: Double = 0.6,
    private val ascentRatio: Double = 0.8,
) : TextMeasurer {
    init {
        require(advanceRatio > 0.0) { "advanceRatio must be positive, was $advanceRatio" }
        require(ascentRatio in 0.0..1.0) { "ascentRatio must be in [0, 1], was $ascentRatio" }
    }

    override fun metrics(style: TextStyle): FontMetrics {
        val ascent = style.size * ascentRatio
        return FontMetrics(ascent = ascent, descent = style.size - ascent)
    }

    override fun measure(
        text: String,
        style: TextStyle,
    ): TextRun {
        val advances = text.length * style.size * advanceRatio
        val tracking = max(0, text.length - 1) * style.letterSpacing
        return TextRun(advance = advances + tracking)
    }
}

/** One wrapped, aligned line, positioned by its left edge and its alphabetic baseline. */
public data class TextLine(
    public val text: String,
    public val x: Double,
    public val baseline: Double,
)

/**
 * A block of positioned lines: what a [TextNode] carries and a backend draws without re-laying out.
 */
public data class TextBlock(
    public val lines: List<TextLine>,
    public val style: TextStyle,
    public val bounds: Rect,
)

/**
 * Resolves text into positioned lines. Wrapping arrives with the first axis; for now, explicit
 * newlines only.
 */
public object TextLayout {
    public fun layout(
        text: String,
        style: TextStyle,
        measurer: TextMeasurer,
        at: Point,
        anchor: Anchor = Anchor.Start,
    ): TextBlock {
        val metrics = measurer.metrics(style)
        val lines = text.split('\n')
        val placed = ArrayList<TextLine>(lines.size)
        var bounds: Rect? = null
        lines.forEachIndexed { index, line ->
            val advance = measurer.measure(line, style).advance
            val x =
                when (anchor) {
                    Anchor.Start -> at.x
                    Anchor.Middle -> at.x - advance / 2.0
                    Anchor.End -> at.x - advance
                }
            val baseline = at.y + index * style.lineHeight
            placed += TextLine(text = line, x = x, baseline = baseline)
            val lineBounds =
                Rect(
                    left = x,
                    top = baseline - metrics.ascent,
                    right = x + advance,
                    bottom = baseline + metrics.descent,
                )
            bounds = bounds?.union(lineBounds) ?: lineBounds
        }
        return TextBlock(
            lines = placed,
            style = style,
            bounds = bounds ?: Rect(at.x, at.y, at.x, at.y),
        )
    }
}
