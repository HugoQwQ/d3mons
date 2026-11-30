package io.hugouwu.d3mons.geometry

/** The five path verbs. Every shape in the library is expressed with these and nothing else. */
public interface PathSink {
    public fun moveTo(x: Double, y: Double)

    public fun lineTo(x: Double, y: Double)

    public fun quadTo(cx: Double, cy: Double, x: Double, y: Double)

    public fun cubicTo(c1x: Double, c1y: Double, c2x: Double, c2y: Double, x: Double, y: Double)

    public fun close()
}

public fun PathSink.moveTo(point: Point): Unit = moveTo(point.x, point.y)

public fun PathSink.lineTo(point: Point): Unit = lineTo(point.x, point.y)

private const val VERB_MOVE: Byte = 0
private const val VERB_LINE: Byte = 1
private const val VERB_QUAD: Byte = 2
private const val VERB_CUBIC: Byte = 3
private const val VERB_CLOSE: Byte = 4

/**
 * An immutable path in user space.
 *
 * Storage is packed (`FloatArray` coordinates, `ByteArray` verbs); the public surface speaks
 * [Double]. Build one with [path] or a [PathBuilder], read one with [writeTo], [bounds] or
 * [contains].
 */
public class Path
internal constructor(
    private val verbs: ByteArray,
    private val coords: FloatArray,
    /**
     * Conservative bounds: control points are included, so an exact curve never leaves this
     * rectangle.
     */
    public val bounds: Rect?,
) {
    public val isEmpty: Boolean
        get() = verbs.isEmpty()

    /** Replays this path into [sink], in order. */
    public fun writeTo(sink: PathSink) {
        var c = 0
        for (verb in verbs) {
            when (verb.toInt()) {
                VERB_MOVE.toInt() -> {
                    sink.moveTo(coords[c].toDouble(), coords[c + 1].toDouble())
                    c += 2
                }
                VERB_LINE.toInt() -> {
                    sink.lineTo(coords[c].toDouble(), coords[c + 1].toDouble())
                    c += 2
                }
                VERB_QUAD.toInt() -> {
                    sink.quadTo(
                        coords[c].toDouble(),
                        coords[c + 1].toDouble(),
                        coords[c + 2].toDouble(),
                        coords[c + 3].toDouble(),
                    )
                    c += 4
                }
                VERB_CUBIC.toInt() -> {
                    sink.cubicTo(
                        coords[c].toDouble(),
                        coords[c + 1].toDouble(),
                        coords[c + 2].toDouble(),
                        coords[c + 3].toDouble(),
                        coords[c + 4].toDouble(),
                        coords[c + 5].toDouble(),
                    )
                    c += 6
                }
                else -> sink.close()
            }
        }
    }

    /** Returns this path with [transform] applied to every point. */
    public fun transform(transform: Affine): Path {
        val builder = PathBuilder()
        val sink = TransformingSink(transform, builder)
        writeTo(sink)
        return builder.build()
    }

    /**
     * Even-odd containment test. Curves are flattened before the crossing count, so the answer is
     * approximate only by the flattening tolerance.
     */
    public fun contains(point: Point): Boolean {
        var inside = false
        var x0 = 0.0
        var y0 = 0.0
        var startX = 0.0
        var startY = 0.0
        var c = 0
        for (verb in verbs) {
            when (verb.toInt()) {
                VERB_MOVE.toInt() -> {
                    x0 = coords[c].toDouble()
                    y0 = coords[c + 1].toDouble()
                    startX = x0
                    startY = y0
                    c += 2
                }
                VERB_LINE.toInt() -> {
                    val x1 = coords[c].toDouble()
                    val y1 = coords[c + 1].toDouble()
                    if (crosses(x0, y0, x1, y1, point)) inside = !inside
                    x0 = x1
                    y0 = y1
                    c += 2
                }
                VERB_QUAD.toInt() -> {
                    val qx = coords[c].toDouble()
                    val qy = coords[c + 1].toDouble()
                    val x1 = coords[c + 2].toDouble()
                    val y1 = coords[c + 3].toDouble()
                    var px = x0
                    var py = y0
                    for (step in 1..QUAD_STEPS) {
                        val t = step.toDouble() / QUAD_STEPS
                        val u = 1.0 - t
                        val nx = u * u * x0 + 2.0 * u * t * qx + t * t * x1
                        val ny = u * u * y0 + 2.0 * u * t * qy + t * t * y1
                        if (crosses(px, py, nx, ny, point)) inside = !inside
                        px = nx
                        py = ny
                    }
                    x0 = x1
                    y0 = y1
                    c += 4
                }
                VERB_CUBIC.toInt() -> {
                    val c1x = coords[c].toDouble()
                    val c1y = coords[c + 1].toDouble()
                    val c2x = coords[c + 2].toDouble()
                    val c2y = coords[c + 3].toDouble()
                    val x1 = coords[c + 4].toDouble()
                    val y1 = coords[c + 5].toDouble()
                    var px = x0
                    var py = y0
                    for (step in 1..CUBIC_STEPS) {
                        val t = step.toDouble() / CUBIC_STEPS
                        val u = 1.0 - t
                        val nx =
                            u * u * u * x0 +
                                3.0 * u * u * t * c1x +
                                3.0 * u * t * t * c2x +
                                t * t * t * x1
                        val ny =
                            u * u * u * y0 +
                                3.0 * u * u * t * c1y +
                                3.0 * u * t * t * c2y +
                                t * t * t * y1
                        if (crosses(px, py, nx, ny, point)) inside = !inside
                        px = nx
                        py = ny
                    }
                    x0 = x1
                    y0 = y1
                    c += 6
                }
                else -> {
                    if (crosses(x0, y0, startX, startY, point)) inside = !inside
                    x0 = startX
                    y0 = startY
                }
            }
        }
        return inside
    }

    private fun crosses(
        x0: Double,
        y0: Double,
        x1: Double,
        y1: Double,
        point: Point,
    ): Boolean {
        if ((y0 > point.y) == (y1 > point.y)) return false
        val x = (x1 - x0) * (point.y - y0) / (y1 - y0) + x0
        return point.x < x
    }

    private class TransformingSink(
        private val transform: Affine,
        private val out: PathSink,
    ) : PathSink {
        override fun moveTo(x: Double, y: Double) {
            val p = transform.map(Point(x, y))
            out.moveTo(p.x, p.y)
        }

        override fun lineTo(x: Double, y: Double) {
            val p = transform.map(Point(x, y))
            out.lineTo(p.x, p.y)
        }

        override fun quadTo(cx: Double, cy: Double, x: Double, y: Double) {
            val c = transform.map(Point(cx, cy))
            val p = transform.map(Point(x, y))
            out.quadTo(c.x, c.y, p.x, p.y)
        }

        override fun cubicTo(
            c1x: Double,
            c1y: Double,
            c2x: Double,
            c2y: Double,
            x: Double,
            y: Double,
        ) {
            val c1 = transform.map(Point(c1x, c1y))
            val c2 = transform.map(Point(c2x, c2y))
            val p = transform.map(Point(x, y))
            out.cubicTo(c1.x, c1.y, c2.x, c2.y, p.x, p.y)
        }

        override fun close() {
            out.close()
        }
    }

    private companion object {
        const val QUAD_STEPS: Int = 12
        const val CUBIC_STEPS: Int = 16
    }
}

/** Builds an immutable [Path]. */
public class PathBuilder : PathSink {
    private var verbs: ByteArray = ByteArray(16)
    private var verbCount: Int = 0
    private var coords: FloatArray = FloatArray(32)
    private var coordCount: Int = 0
    private var minX: Double = Double.POSITIVE_INFINITY
    private var minY: Double = Double.POSITIVE_INFINITY
    private var maxX: Double = Double.NEGATIVE_INFINITY
    private var maxY: Double = Double.NEGATIVE_INFINITY

    override fun moveTo(x: Double, y: Double) {
        appendVerb(VERB_MOVE)
        appendPoint(x, y)
    }

    override fun lineTo(x: Double, y: Double) {
        appendVerb(VERB_LINE)
        appendPoint(x, y)
    }

    override fun quadTo(cx: Double, cy: Double, x: Double, y: Double) {
        appendVerb(VERB_QUAD)
        appendPoint(cx, cy)
        appendPoint(x, y)
    }

    override fun cubicTo(c1x: Double, c1y: Double, c2x: Double, c2y: Double, x: Double, y: Double) {
        appendVerb(VERB_CUBIC)
        appendPoint(c1x, c1y)
        appendPoint(c2x, c2y)
        appendPoint(x, y)
    }

    override fun close() {
        appendVerb(VERB_CLOSE)
    }

    /** Appends an axis-aligned rectangle as a closed subpath. */
    public fun rect(rect: Rect) {
        moveTo(rect.left, rect.top)
        lineTo(rect.right, rect.top)
        lineTo(rect.right, rect.bottom)
        lineTo(rect.left, rect.bottom)
        close()
    }

    /** Appends a circle as four cubic segments. */
    public fun circle(center: Point, radius: Double) {
        circle(center.x, center.y, radius)
    }

    /** Appends a circle as four cubic segments. */
    public fun circle(cx: Double, cy: Double, radius: Double) {
        val k = radius * KAPPA
        moveTo(cx + radius, cy)
        cubicTo(cx + radius, cy + k, cx + k, cy + radius, cx, cy + radius)
        cubicTo(cx - k, cy + radius, cx - radius, cy + k, cx - radius, cy)
        cubicTo(cx - radius, cy - k, cx - k, cy - radius, cx, cy - radius)
        cubicTo(cx + k, cy - radius, cx + radius, cy - k, cx + radius, cy)
        close()
    }

    public fun build(): Path {
        if (verbCount == 0) return Path(EMPTY_BYTES, EMPTY_FLOATS, null)
        val bounds = Rect(minX, minY, maxX, maxY)
        return Path(verbs.copyOf(verbCount), coords.copyOf(coordCount), bounds)
    }

    private fun appendVerb(verb: Byte) {
        if (verbCount == verbs.size) verbs = verbs.copyOf(verbs.size * 2)
        verbs[verbCount++] = verb
    }

    private fun appendPoint(x: Double, y: Double) {
        if (coordCount + 2 > coords.size) coords = coords.copyOf(coords.size * 2)
        coords[coordCount++] = x.toFloat()
        coords[coordCount++] = y.toFloat()
        if (x < minX) minX = x
        if (y < minY) minY = y
        if (x > maxX) maxX = x
        if (y > maxY) maxY = y
    }

    private companion object {
        const val KAPPA: Double = 0.5522847498307936
        val EMPTY_BYTES: ByteArray = ByteArray(0)
        val EMPTY_FLOATS: FloatArray = FloatArray(0)
    }
}

/** Builds a [Path] with the `path { }` DSL. */
public fun path(build: PathBuilder.() -> Unit): Path = PathBuilder().apply(build).build()
