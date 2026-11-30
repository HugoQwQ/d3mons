package io.hugouwu.d3mons.svg

import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.geometry.Affine
import io.hugouwu.d3mons.geometry.Path
import io.hugouwu.d3mons.geometry.PathSink
import io.hugouwu.d3mons.render.Cap
import io.hugouwu.d3mons.render.Group
import io.hugouwu.d3mons.render.Join
import io.hugouwu.d3mons.render.Node
import io.hugouwu.d3mons.render.NodeId
import io.hugouwu.d3mons.render.Paint
import io.hugouwu.d3mons.render.PathNode
import io.hugouwu.d3mons.render.Scene
import io.hugouwu.d3mons.render.Stop
import io.hugouwu.d3mons.render.Stroke
import io.hugouwu.d3mons.render.Style
import io.hugouwu.d3mons.render.TextNode
import kotlin.math.floor
import kotlin.math.round

/**
 * Serialises a scene to SVG text.
 *
 * Output is deterministic: fixed attribute order, fixed number formatting (three decimals,
 * trimmed), gradients and clips numbered in paint order. That is what makes goldens a text diff.
 */
public object Svg {
    public fun serialize(scene: Scene): String = SvgWriter(scene).render()

    public fun write(
        scene: Scene,
        out: Appendable,
    ) {
        out.append(serialize(scene))
    }
}

private class SvgWriter(
    private val scene: Scene,
) {
    private val clips = LinkedHashMap<Path, String>()
    private val gradients = LinkedHashMap<Paint, String>()
    private val out = StringBuilder()
    private var gradientCount = 0
    private var clipCount = 0

    fun render(): String {
        collect(scene.nodes)

        out.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(num(scene.width))
        out.append("\" height=\"").append(num(scene.height))
        out.append("\" viewBox=\"0 0 ")
            .append(num(scene.width))
            .append(' ')
            .append(num(scene.height))
            .append("\">\n")

        if (clips.isNotEmpty() || gradients.isNotEmpty()) {
            out.append("  <defs>\n")
            gradients.forEach { (paint, id) -> emitGradient(paint, id) }
            clips.forEach { (path, id) -> emitClip(path, id) }
            out.append("  </defs>\n")
        }

        scene.background?.let { paint ->
            out.append("  <rect x=\"0\" y=\"0\" width=\"")
                .append(num(scene.width))
                .append("\" height=\"")
            out.append(num(scene.height)).append('"')
            appendPaint("fill", paint)
            out.append("/>\n")
        }

        emitNodes(scene.nodes, depth = 1)
        out.append("</svg>\n")
        return out.toString()
    }

    private fun collect(nodes: List<Node>) {
        for (node in nodes) {
            when (node) {
                is Group -> {
                    node.clip?.let { clips.getOrPut(it) { "clip${clipCount++}" } }
                    collect(node.children)
                }
                is PathNode -> collectPaints(node.style)
                is TextNode -> collectPaints(node.style)
            }
        }
    }

    private fun collectPaints(style: Style) {
        style.fill?.let { collectPaint(it) }
        style.stroke?.let { collectPaint(it.paint) }
    }

    private fun collectPaint(paint: Paint) {
        if (paint is Paint.Solid) return
        gradients.getOrPut(paint) { "gradient${gradientCount++}" }
    }

    private fun emitNodes(
        nodes: List<Node>,
        depth: Int,
    ) {
        for (node in nodes) {
            when (node) {
                is Group -> emitGroup(node, depth)
                is PathNode -> emitPath(node, depth)
                is TextNode -> emitText(node, depth)
            }
        }
    }

    private fun emitGroup(
        node: Group,
        depth: Int,
    ) {
        indent(depth)
        out.append("<g")
        if (node.transform != Affine.Identity) {
            val t = node.transform
            out.append(" transform=\"matrix(")
            out.append(num(t.a))
                .append(' ')
                .append(num(t.b))
                .append(' ')
                .append(num(t.c))
                .append(' ')
            out.append(num(t.d))
                .append(' ')
                .append(num(t.e))
                .append(' ')
                .append(num(t.f))
                .append(")\"")
        }
        node.clip?.let { out.append(" clip-path=\"url(#").append(clips.getValue(it)).append(")\"") }
        if (node.opacity != 1.0) out.append(" opacity=\"").append(num(node.opacity)).append('"')
        appendId(node.id)
        out.append(">\n")
        emitNodes(node.children, depth + 1)
        indent(depth)
        out.append("</g>\n")
    }

    private fun emitPath(
        node: PathNode,
        depth: Int,
    ) {
        if (node.path.isEmpty) return
        indent(depth)
        out.append("<path d=\"")
        node.path.writeTo(SvgPathData(out))
        out.append('"')
        val fill = node.style.fill
        if (fill == null) {
            out.append(" fill=\"none\"")
        } else {
            appendPaint("fill", fill)
        }
        node.style.stroke?.let { appendStroke(it) }
        if (node.style.opacity != 1.0)
            out.append(" opacity=\"").append(num(node.style.opacity)).append('"')
        appendId(node.id)
        out.append("/>\n")
    }

    private fun emitText(
        node: TextNode,
        depth: Int,
    ) {
        val textStyle = node.block.style
        for (line in node.block.lines) {
            indent(depth)
            out.append("<text x=\"")
                .append(num(line.x))
                .append("\" y=\"")
                .append(num(line.baseline))
                .append('"')
            out.append(" font-family=\"").append(family(textStyle.family)).append('"')
            out.append(" font-size=\"").append(num(textStyle.size)).append('"')
            if (textStyle.weight != 400)
                out.append(" font-weight=\"").append(textStyle.weight).append('"')
            if (textStyle.letterSpacing != 0.0) {
                out.append(" letter-spacing=\"").append(num(textStyle.letterSpacing)).append('"')
            }
            node.style.fill?.let { appendPaint("fill", it) }
            node.style.stroke?.let { appendStroke(it) }
            if (node.style.opacity != 1.0)
                out.append(" opacity=\"").append(num(node.style.opacity)).append('"')
            appendId(node.id)
            out.append('>').append(escape(line.text)).append("</text>\n")
        }
    }

    private fun emitGradient(
        paint: Paint,
        id: String,
    ) {
        when (paint) {
            is Paint.LinearGradient -> {
                out.append("    <linearGradient id=\"").append(id)
                out.append("\" gradientUnits=\"userSpaceOnUse\"")
                out.append(" x1=\"")
                    .append(num(paint.from.x))
                    .append("\" y1=\"")
                    .append(num(paint.from.y))
                out.append("\" x2=\"")
                    .append(num(paint.to.x))
                    .append("\" y2=\"")
                    .append(num(paint.to.y))
                out.append("\">\n")
                emitStops(paint.stops)
                out.append("    </linearGradient>\n")
            }
            is Paint.RadialGradient -> {
                out.append("    <radialGradient id=\"").append(id)
                out.append("\" gradientUnits=\"userSpaceOnUse\"")
                out.append(" cx=\"")
                    .append(num(paint.center.x))
                    .append("\" cy=\"")
                    .append(num(paint.center.y))
                out.append("\" r=\"").append(num(paint.radius)).append("\">\n")
                emitStops(paint.stops)
                out.append("    </radialGradient>\n")
            }
            is Paint.Solid -> Unit
        }
    }

    private fun emitStops(stops: List<Stop>) {
        for (stop in stops) {
            out.append("      <stop offset=\"").append(num(stop.offset)).append("\" stop-color=\"")
            out.append(colorHex(stop.color)).append('"')
            if (stop.color.alpha != 255) {
                out.append(" stop-opacity=\"").append(num(stop.color.opacity)).append('"')
            }
            out.append("/>\n")
        }
    }

    private fun emitClip(
        path: Path,
        id: String,
    ) {
        out.append("    <clipPath id=\"").append(id).append("\"><path d=\"")
        path.writeTo(SvgPathData(out))
        out.append("\"/></clipPath>\n")
    }

    private fun appendPaint(
        attribute: String,
        paint: Paint,
    ) {
        out.append(' ').append(attribute).append("=\"")
        when (paint) {
            is Paint.Solid -> {
                out.append(colorHex(paint.color)).append('"')
                if (paint.color.alpha != 255) {
                    out.append(' ')
                        .append(attribute)
                        .append("-opacity=\"")
                        .append(num(paint.color.opacity))
                    out.append('"')
                }
            }
            else -> out.append("url(#").append(gradients.getValue(paint)).append(")\"")
        }
    }

    private fun appendStroke(stroke: Stroke) {
        appendPaint("stroke", stroke.paint)
        if (stroke.width != 1.0)
            out.append(" stroke-width=\"").append(num(stroke.width)).append('"')
        when (stroke.cap) {
            Cap.Butt -> Unit
            Cap.Round -> out.append(" stroke-linecap=\"round\"")
            Cap.Square -> out.append(" stroke-linecap=\"square\"")
        }
        when (stroke.join) {
            Join.Miter -> Unit
            Join.Round -> out.append(" stroke-linejoin=\"round\"")
            Join.Bevel -> out.append(" stroke-linejoin=\"bevel\"")
        }
        if (stroke.miterLimit != 4.0)
            out.append(" stroke-miterlimit=\"").append(num(stroke.miterLimit)).append('"')
        stroke.dash?.let { dash ->
            out.append(" stroke-dasharray=\"")
                .append(dash.joinToString(" ") { num(it) })
                .append('"')
        }
        if (stroke.dashOffset != 0.0)
            out.append(" stroke-dashoffset=\"").append(num(stroke.dashOffset)).append('"')
    }

    private fun appendId(id: NodeId?) {
        if (id != null) out.append(" data-id=\"").append(id.value).append('"')
    }

    private fun indent(depth: Int) {
        repeat(depth) { out.append("  ") }
    }
}

/** SVG path data writer: `M/L/Q/C/Z` only, because the scene has no other verbs. */
private class SvgPathData(
    private val out: StringBuilder,
) : PathSink {
    private var started = false

    override fun moveTo(
        x: Double,
        y: Double,
    ) {
        separate()
        out.append('M').append(' ').append(num(x)).append(' ').append(num(y))
    }

    override fun lineTo(
        x: Double,
        y: Double,
    ) {
        separate()
        out.append('L').append(' ').append(num(x)).append(' ').append(num(y))
    }

    override fun quadTo(
        cx: Double,
        cy: Double,
        x: Double,
        y: Double,
    ) {
        separate()
        out.append('Q').append(' ').append(num(cx)).append(' ').append(num(cy))
        out.append(' ').append(num(x)).append(' ').append(num(y))
    }

    override fun cubicTo(
        c1x: Double,
        c1y: Double,
        c2x: Double,
        c2y: Double,
        x: Double,
        y: Double,
    ) {
        separate()
        out.append('C').append(' ').append(num(c1x)).append(' ').append(num(c1y))
        out.append(' ').append(num(c2x)).append(' ').append(num(c2y))
        out.append(' ').append(num(x)).append(' ').append(num(y))
    }

    override fun close() {
        separate()
        out.append('Z')
    }

    private fun separate() {
        if (started) out.append(' ')
        started = true
    }
}

private fun colorHex(color: Color): String = color.toHex().substring(0, 7)

private fun family(names: List<String>): String =
    names.joinToString(", ") { name -> if (name.any { it.isWhitespace() }) "\"$name\"" else name }

private fun escape(text: String): String {
    val builder = StringBuilder(text.length)
    for (character in text) {
        when (character) {
            '&' -> builder.append("&amp;")
            '<' -> builder.append("&lt;")
            '>' -> builder.append("&gt;")
            '"' -> builder.append("&quot;")
            '\'' -> builder.append("&apos;")
            else -> builder.append(character)
        }
    }
    return builder.toString()
}

/** Three decimals, trailing zeros trimmed, `-0` folded to `0`. */
private fun num(value: Double): String {
    require(value.isFinite()) { "cannot serialise a non-finite number: $value" }
    val rounded = round(value * 1000.0) / 1000.0
    if (rounded == 0.0) return "0"
    if (rounded == floor(rounded) && rounded < 1e15 && rounded > -1e15)
        return rounded.toLong().toString()
    return rounded.toString()
}
