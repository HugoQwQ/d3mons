package io.hugouwu.d3mons.render

import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.geometry.Affine
import io.hugouwu.d3mons.geometry.Path
import io.hugouwu.d3mons.geometry.Point

/**
 * The stable identifier of a node inside one scene.
 *
 * Ids you supply are also the only nodes the hit index knows about; unnamed nodes receive negative
 * auto ids for diagnostics and can never collide with yours.
 */
@JvmInline public value class NodeId(public val value: Long)

/** One element of a [Scene]. Nodes are immutable values, never handles. */
public sealed interface Node {
    public val id: NodeId?
}

/** A node that exists to transform, clip and fade its children. */
public data class Group(
    public val children: List<Node>,
    public val transform: Affine = Affine.Identity,
    public val clip: Path? = null,
    public val opacity: Double = 1.0,
    override val id: NodeId? = null,
) : Node

/** A filled and/or stroked path. */
public data class PathNode(
    public val path: Path,
    public val style: Style,
    override val id: NodeId? = null,
) : Node

/** A run of text lines; wrapping and alignment are already resolved into absolute baselines. */
public data class TextNode(
    public val block: TextBlock,
    public val style: Style,
    override val id: NodeId? = null,
) : Node

/**
 * Fill, stroke and opacity of one node. Nothing inherits except [Group.opacity], which multiplies.
 */
public data class Style(
    public val fill: Paint? = null,
    public val stroke: Stroke? = null,
    public val opacity: Double = 1.0,
) {
    public companion object {
        public val None: Style = Style()

        public fun filled(
            color: Color,
            opacity: Double = 1.0,
        ): Style = Style(fill = Paint.Solid(color), opacity = opacity)

        public fun stroked(
            color: Color,
            width: Double = 1.0,
            dash: List<Double>? = null,
            opacity: Double = 1.0,
        ): Style =
            Style(
                stroke = Stroke(paint = Paint.Solid(color), width = width, dash = dash),
                opacity = opacity,
            )
    }
}

/** A colour source for a fill. */
public sealed interface Paint {
    public data class Solid(
        public val color: Color,
    ) : Paint

    public data class LinearGradient(
        public val stops: List<Stop>,
        public val from: Point,
        public val to: Point,
    ) : Paint {
        init {
            requireStops(stops)
        }
    }

    public data class RadialGradient(
        public val stops: List<Stop>,
        public val center: Point,
        public val radius: Double,
    ) : Paint {
        init {
            require(radius > 0.0) { "radius must be positive, was $radius" }
            requireStops(stops)
        }
    }
}

public data class Stop(
    public val offset: Double,
    public val color: Color,
)

private fun requireStops(stops: List<Stop>) {
    require(stops.size >= 2) { "a gradient needs at least two stops, had ${stops.size}" }
    require(stops.all { it.offset in 0.0..1.0 }) { "stop offsets must be in [0, 1]" }
    require(stops.zipWithNext().all { (a, b) -> a.offset <= b.offset }) {
        "stop offsets must not decrease"
    }
}

/** The parameters of a stroked outline. */
public data class Stroke(
    public val paint: Paint = Paint.Solid(Color.Black),
    public val width: Double = 1.0,
    public val cap: Cap = Cap.Butt,
    public val join: Join = Join.Miter,
    public val miterLimit: Double = 4.0,
    public val dash: List<Double>? = null,
    public val dashOffset: Double = 0.0,
) {
    init {
        require(width >= 0.0) { "stroke width must be >= 0, was $width" }
        require(miterLimit >= 1.0) { "miter limit must be >= 1, was $miterLimit" }
        require(dash == null || dash.all { it > 0.0 }) { "dash lengths must be positive" }
    }
}

public enum class Cap {
    Butt,
    Round,
    Square,
}

public enum class Join {
    Miter,
    Round,
    Bevel,
}
