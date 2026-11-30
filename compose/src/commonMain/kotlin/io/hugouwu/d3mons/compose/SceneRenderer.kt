package io.hugouwu.d3mons.compose

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.drawText
import io.hugouwu.d3mons.geometry.Affine
import io.hugouwu.d3mons.geometry.PathSink
import io.hugouwu.d3mons.render.Group
import io.hugouwu.d3mons.render.Paint as ScenePaint
import io.hugouwu.d3mons.render.PathNode
import io.hugouwu.d3mons.render.Scene
import io.hugouwu.d3mons.render.Stroke as SceneStroke
import io.hugouwu.d3mons.render.TextNode

/**
 * Replays a [Scene] through Compose's `DrawScope`.
 *
 * This is the path that works on every Compose target: on Android the draw scope is backed by
 * `android.graphics.Canvas`, not Skia, so the Skiko backend cannot be reused there.
 */
public fun DrawScope.drawScene(
    scene: Scene,
    measurer: ComposeTextMeasurer,
) {
    scene.background?.let { paint ->
        when (val brush = brushOf(paint)) {
            null -> drawRect(color = Color(paint.colorOf()), topLeft = Offset.Zero, size = size)
            else -> drawRect(brush = brush, topLeft = Offset.Zero, size = size)
        }
    }
    drawNodes(scene.nodes, measurer)
}

private fun DrawScope.drawNodes(
    nodes: List<io.hugouwu.d3mons.render.Node>,
    measurer: ComposeTextMeasurer,
) {
    for (node in nodes) {
        when (node) {
            is Group -> drawGroup(node, measurer)
            is PathNode -> drawPathNode(node)
            is TextNode -> drawTextNode(node, measurer)
        }
    }
}

private fun DrawScope.drawGroup(
    group: Group,
    measurer: ComposeTextMeasurer,
) {
    withTransform(
        { if (group.transform != Affine.Identity) transform(matrixOf(group.transform)) },
    ) {
        val scope = this
        val children: DrawScope.() -> Unit = { drawNodes(group.children, measurer) }
        val clip = group.clip
        when {
            group.opacity < 1.0 ->
                drawIntoCanvas { canvas ->
                    val paint = Paint().apply { alpha = group.opacity.toFloat() }
                    canvas.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), paint)
                    scope.children()
                    canvas.restore()
                }
            clip != null -> clipPath(pathOf(clip)) { children() }
            else -> children()
        }
    }
}

private fun DrawScope.drawPathNode(node: PathNode) {
    val path = pathOf(node.path)
    val alpha = node.style.opacity.toFloat()
    node.style.fill?.let { paint ->
        val brush = brushOf(paint)
        if (brush == null) {
            drawPath(path, color = Color(paint.colorOf()), alpha = alpha)
        } else {
            drawPath(path, brush = brush, alpha = alpha)
        }
    }
    node.style.stroke?.let { stroke ->
        drawPath(
            path = path,
            color = Color(stroke.paint.colorOf()),
            alpha = alpha,
            style = strokeStyle(stroke),
        )
    }
}

private fun DrawScope.drawTextNode(
    node: TextNode,
    measurer: ComposeTextMeasurer,
) {
    val alpha = node.style.opacity.toFloat()
    val color =
        when (val fill = node.style.fill) {
            is ScenePaint.Solid -> Color(fill.color.argb)
            else -> Color.Black
        }
    for (line in node.block.lines) {
        val layout = measurer.layout(line.text, node.block.style)
        drawText(
            textLayoutResult = layout,
            color = color,
            topLeft = Offset(line.x.toFloat(), (line.baseline - layout.firstBaseline).toFloat()),
            alpha = alpha,
        )
    }
}

private fun ScenePaint.colorOf(): Int =
    when (this) {
        is ScenePaint.Solid -> color.argb
        else -> error("only solid paints can be drawn as a flat colour")
    }

private fun brushOf(paint: ScenePaint): Brush? =
    when (paint) {
        is ScenePaint.Solid -> null
        is ScenePaint.LinearGradient ->
            Brush.linearGradient(
                *paint.stops.map { it.offset.toFloat() to Color(it.color.argb) }.toTypedArray(),
                start = Offset(paint.from.x.toFloat(), paint.from.y.toFloat()),
                end = Offset(paint.to.x.toFloat(), paint.to.y.toFloat()),
            )
        is ScenePaint.RadialGradient ->
            Brush.radialGradient(
                *paint.stops.map { it.offset.toFloat() to Color(it.color.argb) }.toTypedArray(),
                center = Offset(paint.center.x.toFloat(), paint.center.y.toFloat()),
                radius = paint.radius.toFloat(),
            )
    }

private fun strokeStyle(stroke: SceneStroke): Stroke =
    Stroke(
        width = stroke.width.toFloat(),
        miter = stroke.miterLimit.toFloat(),
        cap =
            when (stroke.cap) {
                io.hugouwu.d3mons.render.Cap.Butt -> StrokeCap.Butt
                io.hugouwu.d3mons.render.Cap.Round -> StrokeCap.Round
                io.hugouwu.d3mons.render.Cap.Square -> StrokeCap.Square
            },
        join =
            when (stroke.join) {
                io.hugouwu.d3mons.render.Join.Miter -> StrokeJoin.Miter
                io.hugouwu.d3mons.render.Join.Round -> StrokeJoin.Round
                io.hugouwu.d3mons.render.Join.Bevel -> StrokeJoin.Bevel
            },
        pathEffect =
            stroke.dash?.let { dash ->
                PathEffect.dashPathEffect(
                    dash.map { it.toFloat() }.toFloatArray(),
                    stroke.dashOffset.toFloat(),
                )
            },
    )

internal fun pathOf(path: io.hugouwu.d3mons.geometry.Path): Path {
    val result = Path()
    path.writeTo(
        object : PathSink {
            override fun moveTo(
                x: Double,
                y: Double,
            ) {
                result.moveTo(x.toFloat(), y.toFloat())
            }

            override fun lineTo(
                x: Double,
                y: Double,
            ) {
                result.lineTo(x.toFloat(), y.toFloat())
            }

            override fun quadTo(
                cx: Double,
                cy: Double,
                x: Double,
                y: Double,
            ) {
                result.quadraticTo(cx.toFloat(), cy.toFloat(), x.toFloat(), y.toFloat())
            }

            override fun cubicTo(
                c1x: Double,
                c1y: Double,
                c2x: Double,
                c2y: Double,
                x: Double,
                y: Double,
            ) {
                result.cubicTo(
                    c1x.toFloat(),
                    c1y.toFloat(),
                    c2x.toFloat(),
                    c2y.toFloat(),
                    x.toFloat(),
                    y.toFloat(),
                )
            }

            override fun close() {
                result.close()
            }
        },
    )
    return result
}

private fun matrixOf(transform: Affine): Matrix {
    // Compose stores matrices column-major: element(row, column) = values[column * 4 + row].
    val matrix = Matrix()
    val values = matrix.values
    values[0] = transform.a.toFloat()
    values[1] = transform.b.toFloat()
    values[4] = transform.c.toFloat()
    values[5] = transform.d.toFloat()
    values[12] = transform.e.toFloat()
    values[13] = transform.f.toFloat()
    return matrix
}
