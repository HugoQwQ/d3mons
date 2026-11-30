package io.hugouwu.d3mons.render

import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.geometry.Affine
import io.hugouwu.d3mons.geometry.Path
import io.hugouwu.d3mons.geometry.PathBuilder
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.geometry.Rect

/**
 * Everything to draw, as a value: canvas size, ordered nodes, paints and a hit index.
 *
 * The scene is the library's only output and the only contract backends share. It knows nothing
 * about time, events, stylesheets or layout.
 */
public class Scene(
    public val width: Double,
    public val height: Double,
    public val nodes: List<Node>,
    public val hitIndex: HitIndex,
    public val background: Paint? = null,
) {
    init {
        require(width > 0.0 && width.isFinite()) { "width must be positive and finite, was $width" }
        require(height > 0.0 && height.isFinite()) {
            "height must be positive and finite, was $height"
        }
    }
}

/** Builds a [Scene] with the `scene { }` DSL. */
public fun scene(
    width: Double,
    height: Double,
    measurer: TextMeasurer = FixedWidthTextMeasurer(),
    background: Paint? = null,
    build: SceneScope.() -> Unit,
): Scene {
    val context = SceneContext(measurer)
    val scope = SceneScope(context, Affine.Identity)
    scope.build()
    return Scene(
        width = width,
        height = height,
        nodes = scope.nodes,
        hitIndex = HitIndex(context.hits),
        background = background,
    )
}

internal class SceneContext(
    val measurer: TextMeasurer,
) {
    // Auto ids are negative so they can never collide with ids a caller picks. Only explicit ids
    // become hit regions, so decoration stays out of the index.
    private var nextAutoId: Long = -1
    private var nextAllocatedId: Long = 0
    private val used = mutableSetOf<Long>()

    val hits: MutableList<HitEntry> = mutableListOf()

    fun newNodeId(): NodeId {
        val id = NodeId(nextAutoId)
        nextAutoId -= 1
        return id
    }

    fun allocateId(): NodeId {
        while (used.contains(nextAllocatedId)) nextAllocatedId++
        return NodeId(nextAllocatedId++)
    }

    fun explicitId(id: NodeId): NodeId {
        require(used.add(id.value)) {
            "NodeId ${id.value} is already used in this scene; call allocateId() or pick another"
        }
        return id
    }
}

/** The receiver of `scene { }` and `group { }`. */
public class SceneScope
internal constructor(
    private val context: SceneContext,
    private val transform: Affine,
) {
    internal val nodes: List<Node>
        get() = mutableNodes

    /**
     * The measurer axes and labels use, so text placement matches the backend that will draw it.
     */
    public val measurer: TextMeasurer
        get() = context.measurer

    private val mutableNodes: MutableList<Node> = mutableListOf()

    /** Allocates an id owned by the caller, for interactive nodes that need no external meaning. */
    public fun allocateId(): NodeId = context.allocateId()

    /** Appends a node unchanged. */
    public fun node(node: Node) {
        mutableNodes += node
    }

    /**
     * Appends a filled and/or stroked path. Only an explicitly identified filled path is a hit
     * region, so a decorative area never steals the pointer.
     */
    public fun path(
        path: Path,
        style: Style = Style.None,
        id: NodeId? = null,
    ) {
        val nodeId = id?.let { context.explicitId(it) } ?: context.newNodeId()
        mutableNodes += PathNode(path, style, nodeId)
        if (id != null && style.fill != null)
            context.hits += HitEntry(nodeId, HitShape.Poly(path).transformed(transform))
    }

    /**
     * Appends a circle, approximated by four cubic segments. Given an explicit id it becomes an
     * exact disc hit region.
     */
    public fun circle(
        center: Point,
        radius: Double,
        style: Style = Style.None,
        id: NodeId? = null,
    ) {
        val nodeId = id?.let { context.explicitId(it) } ?: context.newNodeId()
        val path = PathBuilder().apply { circle(center, radius) }.build()
        mutableNodes += PathNode(path, style, nodeId)
        if (id != null)
            context.hits += HitEntry(nodeId, HitShape.Disc(center, radius).transformed(transform))
    }

    /** Appends a rectangle; given an explicit id it becomes a box hit region. */
    public fun rect(
        rect: Rect,
        style: Style = Style.None,
        id: NodeId? = null,
    ) {
        val nodeId = id?.let { context.explicitId(it) } ?: context.newNodeId()
        val path = PathBuilder().apply { rect(rect) }.build()
        mutableNodes += PathNode(path, style, nodeId)
        if (id != null) context.hits += HitEntry(nodeId, HitShape.Box(rect).transformed(transform))
    }

    /**
     * Appends a straight line, with no hit region: strokes are decoration unless given an explicit
     * shape.
     */
    public fun line(
        from: Point,
        to: Point,
        style: Style,
        id: NodeId? = null,
    ) {
        val nodeId = id?.let { context.explicitId(it) } ?: context.newNodeId()
        val path =
            PathBuilder()
                .apply {
                    moveTo(from.x, from.y)
                    lineTo(to.x, to.y)
                }
                .build()
        mutableNodes += PathNode(path, style, nodeId)
    }

    /** Appends a single run of text, resolved into positioned baselines. */
    public fun text(
        text: String,
        at: Point,
        style: TextStyle = TextStyle(),
        anchor: Anchor = Anchor.Start,
        color: Color = Color.Black,
        opacity: Double = 1.0,
        id: NodeId? = null,
    ) {
        val nodeId = id?.let { context.explicitId(it) } ?: context.newNodeId()
        val block = TextLayout.layout(text, style, context.measurer, at, anchor)
        mutableNodes += TextNode(block, Style(fill = Paint.Solid(color), opacity = opacity), nodeId)
        if (id != null)
            context.hits += HitEntry(nodeId, HitShape.Box(block.bounds).transformed(transform))
    }

    /** Appends a group; the child scope emits nodes relative to [groupTransform]. */
    public fun group(
        groupTransform: Affine = Affine.Identity,
        opacity: Double = 1.0,
        clip: Path? = null,
        id: NodeId? = null,
        block: SceneScope.() -> Unit,
    ) {
        val nodeId = id?.let { context.explicitId(it) } ?: context.newNodeId()
        val child = SceneScope(context, transform * groupTransform)
        child.block()
        mutableNodes += Group(child.nodes, groupTransform, clip, opacity, nodeId)
    }
}
