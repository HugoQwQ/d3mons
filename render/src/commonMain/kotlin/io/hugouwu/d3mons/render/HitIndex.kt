package io.hugouwu.d3mons.render

import io.hugouwu.d3mons.geometry.Affine
import io.hugouwu.d3mons.geometry.Path
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.geometry.Rect
import kotlin.math.abs
import kotlin.math.sqrt

/** The geometric part of a hit region. */
public sealed interface HitShape {
    public fun contains(point: Point): Boolean

    /**
     * The same region seen through [transform]; used to keep nested groups testable in scene space.
     */
    public fun transformed(transform: Affine): HitShape {
        if (transform == Affine.Identity) return this
        return when (this) {
            is Box -> Box(transform.map(rect))
            is Disc ->
                Disc(
                    center = transform.map(center),
                    radius = radius * transform.areaScale(),
                )
            is Poly -> Poly(path.transform(transform))
        }
    }

    public data class Box(
        public val rect: Rect,
    ) : HitShape {
        override fun contains(point: Point): Boolean = rect.contains(point)
    }

    public data class Disc(
        public val center: Point,
        public val radius: Double,
    ) : HitShape {
        override fun contains(point: Point): Boolean {
            val dx = point.x - center.x
            val dy = point.y - center.y
            return dx * dx + dy * dy <= radius * radius
        }
    }

    public data class Poly(
        public val path: Path,
    ) : HitShape {
        override fun contains(point: Point): Boolean = path.contains(point)
    }
}

private fun Affine.areaScale(): Double = sqrt(abs(a * d - b * c))

internal class HitEntry(
    val id: NodeId,
    val shape: HitShape,
)

/**
 * Answers "which node is at this point", in paint order: the topmost match wins.
 *
 * Built by core, so interaction behaves identically on every backend and is testable without a
 * canvas.
 */
public class HitIndex
internal constructor(
    private val entries: List<HitEntry>,
) {
    /** Number of registered regions; only nodes with an explicit id are registered. */
    public val size: Int
        get() = entries.size

    public fun at(
        x: Double,
        y: Double,
    ): NodeId? = at(Point(x, y))

    public fun at(point: Point): NodeId? {
        for (index in entries.indices.reversed()) {
            if (entries[index].shape.contains(point)) return entries[index].id
        }
        return null
    }

    /** Every matching node, topmost first. */
    public fun all(point: Point): List<NodeId> =
        entries.asReversed().filter { it.shape.contains(point) }.map { it.id }
}
