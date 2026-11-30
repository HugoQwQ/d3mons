package io.hugouwu.d3mons.compose

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.hugouwu.d3mons.render.FontMetrics
import io.hugouwu.d3mons.render.TextMeasurer as SceneTextMeasurer
import io.hugouwu.d3mons.render.TextRun
import io.hugouwu.d3mons.render.TextStyle

/**
 * Bridges d3mons' [SceneTextMeasurer] to Compose's [TextMeasurer], so axes and labels laid out in
 * core use the same font metrics Compose will draw with.
 *
 * Family lists collapse to Compose's default family for now; weight, size and letter spacing are
 * carried through.
 */
public class ComposeTextMeasurer(
    private val measurer: TextMeasurer,
) : SceneTextMeasurer {
    override fun metrics(style: TextStyle): FontMetrics {
        val layout = layout("Ag", style)
        val baseline = layout.firstBaseline
        return FontMetrics(
            ascent = baseline.toDouble(),
            descent = (layout.size.height - baseline).toDouble(),
        )
    }

    override fun measure(
        text: String,
        style: TextStyle,
    ): TextRun = TextRun(layout(text, style).size.width.toDouble())

    internal fun layout(
        text: String,
        style: TextStyle,
    ) = measurer.measure(text = text, style = style.toCompose())

    private fun TextStyle.toCompose(): ComposeTextStyle =
        ComposeTextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight(weight.coerceIn(1, 1000)),
            fontSize = size.sp,
            letterSpacing = letterSpacing.sp,
            lineHeight = lineHeight.sp,
        )
}
