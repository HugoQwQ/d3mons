package io.hugouwu.d3mons.axis

import io.hugouwu.d3mons.array.Extent
import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.format.Formats
import io.hugouwu.d3mons.geometry.Affine
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.render.Anchor
import io.hugouwu.d3mons.render.SceneScope
import io.hugouwu.d3mons.render.Style
import io.hugouwu.d3mons.render.TextStyle
import io.hugouwu.d3mons.scale.BandScale
import io.hugouwu.d3mons.scale.ContinuousScale

/** Which side of the plot an axis sits on. */
public enum class AxisOrientation {
    Bottom,
    Top,
    Left,
    Right,
}

/** One labelled tick: its domain value, its pixel position along the axis, and its text. */
public data class AxisTick(
    public val value: Double,
    public val position: Double,
    public val label: String,
)

public data class AxisStyle(
    public val color: Color = Color.Black,
    public val text: TextStyle = TextStyle(size = 10.0),
    public val tickSize: Double = 6.0,
    public val tickPadding: Double = 3.0,
    public val showDomainLine: Boolean = true,
)

private val DEFAULT_FORMAT = Formats.number("~g")

/**
 * An axis description: orientation, ticks, formatter and style. Rendering happens through
 * [SceneScope.axis], which emits a group of lines and text.
 *
 * Immutable; every configuration method returns a copy.
 */
public class Axis
internal constructor(
    public val orientation: AxisOrientation,
    public val range: Extent,
    private val domainValues: (Int) -> List<Double>,
    private val position: (Double) -> Double,
    private val labelOf: (Double) -> String,
    private val explicitValues: List<Double>? = null,
    public val tickCount: Int = 5,
    public val style: AxisStyle = AxisStyle(),
    public val label: String? = null,
) {
    public fun ticks(count: Int): Axis = copy(tickCount = count)

    /** Use exactly these domain values instead of scale-generated ticks. */
    public fun tickValues(values: List<Double>): Axis = copy(explicitValues = values)

    public fun format(format: (Double) -> String): Axis = copy(labelOf = format)

    public fun style(style: AxisStyle): Axis = copy(style = style)

    public fun label(text: String): Axis = copy(label = text)

    internal fun computedTicks(): List<AxisTick> =
        (explicitValues ?: domainValues(tickCount)).map { AxisTick(it, position(it), labelOf(it)) }

    private fun copy(
        tickCount: Int = this.tickCount,
        explicitValues: List<Double>? = this.explicitValues,
        labelOf: (Double) -> String = this.labelOf,
        style: AxisStyle = this.style,
        label: String? = this.label,
    ): Axis =
        Axis(
            orientation = orientation,
            range = range,
            domainValues = domainValues,
            position = position,
            labelOf = labelOf,
            explicitValues = explicitValues,
            tickCount = tickCount,
            style = style,
            label = label,
        )
}

/** Factories for axes over continuous and band scales. */
public object Axes {
    public fun bottom(
        scale: ContinuousScale,
        style: AxisStyle = AxisStyle(),
    ): Axis = continuous(AxisOrientation.Bottom, scale, style)

    public fun top(
        scale: ContinuousScale,
        style: AxisStyle = AxisStyle(),
    ): Axis = continuous(AxisOrientation.Top, scale, style)

    public fun left(
        scale: ContinuousScale,
        style: AxisStyle = AxisStyle(),
    ): Axis = continuous(AxisOrientation.Left, scale, style)

    public fun right(
        scale: ContinuousScale,
        style: AxisStyle = AxisStyle(),
    ): Axis = continuous(AxisOrientation.Right, scale, style)

    public fun <K> bottom(
        scale: BandScale<K>,
        style: AxisStyle = AxisStyle(),
    ): Axis = band(AxisOrientation.Bottom, scale, style)

    public fun <K> top(
        scale: BandScale<K>,
        style: AxisStyle = AxisStyle(),
    ): Axis = band(AxisOrientation.Top, scale, style)

    private fun continuous(
        orientation: AxisOrientation,
        scale: ContinuousScale,
        style: AxisStyle,
    ): Axis =
        Axis(
            orientation = orientation,
            range = scale.range,
            domainValues = { count -> scale.ticks(count) },
            position = { value -> scale(value) },
            labelOf = { value -> DEFAULT_FORMAT(value) },
            style = style,
        )

    private fun <K> band(
        orientation: AxisOrientation,
        scale: BandScale<K>,
        style: AxisStyle,
    ): Axis {
        val keys = scale.domain
        return Axis(
            orientation = orientation,
            range = scale.range,
            domainValues = { keys.indices.map { it.toDouble() } },
            position = { value -> scale(keys[value.toInt()]) + scale.bandwidth / 2.0 },
            labelOf = { value -> keys[value.toInt()].toString() },
            style = style,
        )
    }
}

/** Draws [axis] at pixel position [at] in the enclosing scene. */
public fun SceneScope.axis(
    axis: Axis,
    at: Double,
) {
    val style = axis.style
    val metrics = measurer.metrics(style.text)
    val vertical =
        axis.orientation == AxisOrientation.Left || axis.orientation == AxisOrientation.Right
    val transform = if (vertical) Affine.translate(at, 0.0) else Affine.translate(0.0, at)
    val middle = (axis.range.start + axis.range.end) / 2.0

    group(groupTransform = transform) {
        if (style.showDomainLine) {
            if (vertical) {
                line(
                    Point(0.0, axis.range.start),
                    Point(0.0, axis.range.end),
                    Style.stroked(style.color),
                )
            } else {
                line(
                    Point(axis.range.start, 0.0),
                    Point(axis.range.end, 0.0),
                    Style.stroked(style.color),
                )
            }
        }

        for (tick in axis.computedTicks()) {
            when (axis.orientation) {
                AxisOrientation.Bottom -> {
                    line(
                        Point(tick.position, 0.0),
                        Point(tick.position, style.tickSize),
                        Style.stroked(style.color),
                    )
                    text(
                        tick.label,
                        Point(tick.position, style.tickSize + style.tickPadding + metrics.ascent),
                        style.text,
                        Anchor.Middle,
                        style.color,
                    )
                }
                AxisOrientation.Top -> {
                    line(
                        Point(tick.position, 0.0),
                        Point(tick.position, -style.tickSize),
                        Style.stroked(style.color),
                    )
                    text(
                        tick.label,
                        Point(tick.position, -style.tickSize - style.tickPadding),
                        style.text,
                        Anchor.Middle,
                        style.color,
                    )
                }
                AxisOrientation.Left -> {
                    line(
                        Point(0.0, tick.position),
                        Point(-style.tickSize, tick.position),
                        Style.stroked(style.color),
                    )
                    text(
                        tick.label,
                        Point(
                            -style.tickSize - style.tickPadding,
                            tick.position + (metrics.ascent - metrics.descent) / 2.0,
                        ),
                        style.text,
                        Anchor.End,
                        style.color,
                    )
                }
                AxisOrientation.Right -> {
                    line(
                        Point(0.0, tick.position),
                        Point(style.tickSize, tick.position),
                        Style.stroked(style.color),
                    )
                    text(
                        tick.label,
                        Point(
                            style.tickSize + style.tickPadding,
                            tick.position + (metrics.ascent - metrics.descent) / 2.0,
                        ),
                        style.text,
                        Anchor.Start,
                        style.color,
                    )
                }
            }
        }

        axis.label?.let { title ->
            when (axis.orientation) {
                AxisOrientation.Bottom ->
                    text(
                        title,
                        Point(
                            middle,
                            style.tickSize +
                                style.tickPadding +
                                metrics.ascent +
                                style.text.lineHeight +
                                4.0,
                        ),
                        style.text,
                        Anchor.Middle,
                        style.color,
                    )
                AxisOrientation.Top ->
                    text(
                        title,
                        Point(
                            middle,
                            -(style.tickSize +
                                style.tickPadding +
                                metrics.descent +
                                style.text.lineHeight +
                                4.0),
                        ),
                        style.text,
                        Anchor.Middle,
                        style.color,
                    )
                AxisOrientation.Left ->
                    group(
                        groupTransform =
                            Affine.translate(
                                -(style.tickSize + style.tickPadding + metrics.ascent + 4.0),
                                middle,
                            ) * Affine.rotate(-90.0),
                    ) {
                        text(title, Point(0.0, 0.0), style.text, Anchor.Middle, style.color)
                    }
                AxisOrientation.Right ->
                    group(
                        groupTransform =
                            Affine.translate(
                                style.tickSize + style.tickPadding + metrics.descent + 4.0,
                                middle,
                            ) * Affine.rotate(-90.0),
                    ) {
                        text(title, Point(0.0, 0.0), style.text, Anchor.Middle, style.color)
                    }
            }
        }
    }
}
