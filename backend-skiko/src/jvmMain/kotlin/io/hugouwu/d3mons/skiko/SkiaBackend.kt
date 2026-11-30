package io.hugouwu.d3mons.skiko

import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.geometry.Affine
import io.hugouwu.d3mons.geometry.Path
import io.hugouwu.d3mons.geometry.PathSink
import io.hugouwu.d3mons.render.Group
import io.hugouwu.d3mons.render.Join
import io.hugouwu.d3mons.render.Node
import io.hugouwu.d3mons.render.Paint
import io.hugouwu.d3mons.render.PathNode
import io.hugouwu.d3mons.render.Scene
import io.hugouwu.d3mons.render.TextNode
import java.io.File
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ClipMode
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.PaintMode as SkiaPaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.PaintStrokeJoin
import org.jetbrains.skia.Path as SkiaPath
import org.jetbrains.skia.PathEffect
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface

/**
 * Draws a [Scene] into a Skia canvas, and rasterises it to PNG.
 *
 * Coordinates are scaled by the host; nothing but the scene decides what is drawn, so this backend
 * cannot disagree with the SVG backend about a chart's content — only about stroke rendering.
 */
public object SkiaBackend {
    /** Replays [scene] into [canvas], in scene coordinates. */
    public fun draw(
        scene: Scene,
        canvas: Canvas,
        measurer: SkiaTextMeasurer = SkiaTextMeasurer(),
    ) {
        scene.background?.let { paint ->
            val skiaPaint = fillPaint(paint)
            canvas.drawRect(
                org.jetbrains.skia.Rect.makeWH(scene.width.toFloat(), scene.height.toFloat()),
                skiaPaint,
            )
            skiaPaint.close()
        }
        drawNodes(scene.nodes, canvas, measurer)
    }

    /** Rasterises [scene] at [scale] device pixels per scene unit. */
    public fun render(
        scene: Scene,
        scale: Float = 1.0f,
        measurer: SkiaTextMeasurer = SkiaTextMeasurer(),
    ): Image {
        val surface =
            Surface.makeRasterN32Premul(
                (scene.width * scale).toInt(),
                (scene.height * scale).toInt(),
            )
        val canvas = surface.canvas
        canvas.scale(scale, scale)
        draw(scene, canvas, measurer)
        return surface.makeImageSnapshot()
    }

    public fun png(
        scene: Scene,
        scale: Float = 1.0f,
        measurer: SkiaTextMeasurer = SkiaTextMeasurer(),
    ): ByteArray {
        val image = render(scene, scale, measurer)
        val data =
            image.encodeToData(EncodedImageFormat.PNG)
                ?: error("Skia could not encode the scene as PNG")
        return data.bytes
    }

    public fun writePng(
        scene: Scene,
        file: File,
        scale: Float = 1.0f,
        measurer: SkiaTextMeasurer = SkiaTextMeasurer(),
    ) {
        file.parentFile?.mkdirs()
        file.writeBytes(png(scene, scale, measurer))
    }

    private fun drawNodes(
        nodes: List<Node>,
        canvas: Canvas,
        measurer: SkiaTextMeasurer,
    ) {
        for (node in nodes) {
            when (node) {
                is Group -> drawGroup(node, canvas, measurer)
                is PathNode -> drawPath(node, canvas)
                is TextNode -> drawText(node, canvas, measurer)
            }
        }
    }

    private fun drawGroup(
        group: Group,
        canvas: Canvas,
        measurer: SkiaTextMeasurer,
    ) {
        canvas.save()
        if (group.transform != Affine.Identity) canvas.concat(matrixOf(group.transform))
        group.clip?.let { canvas.clipPath(pathOf(it), ClipMode.INTERSECT, true) }
        val layered = group.opacity < 1.0
        if (layered) canvas.saveLayer(null, SkiaPaint().apply { alpha = alphaOf(group.opacity) })
        drawNodes(group.children, canvas, measurer)
        if (layered) canvas.restore()
        canvas.restore()
    }

    private fun drawPath(
        node: PathNode,
        canvas: Canvas,
    ) {
        if (node.path.isEmpty) return
        val path = pathOf(node.path)
        val layered = node.style.opacity < 1.0
        if (layered)
            canvas.saveLayer(null, SkiaPaint().apply { alpha = alphaOf(node.style.opacity) })

        node.style.fill?.let { paint ->
            val skiaPaint = fillPaint(paint)
            canvas.drawPath(path, skiaPaint)
            skiaPaint.close()
        }
        node.style.stroke?.let { stroke ->
            val skiaPaint = fillPaint(stroke.paint)
            skiaPaint.mode = SkiaPaintMode.STROKE
            skiaPaint.strokeWidth = stroke.width.toFloat()
            skiaPaint.strokeCap =
                when (stroke.cap) {
                    io.hugouwu.d3mons.render.Cap.Butt -> PaintStrokeCap.BUTT
                    io.hugouwu.d3mons.render.Cap.Round -> PaintStrokeCap.ROUND
                    io.hugouwu.d3mons.render.Cap.Square -> PaintStrokeCap.SQUARE
                }
            skiaPaint.strokeJoin =
                when (stroke.join) {
                    Join.Miter -> PaintStrokeJoin.MITER
                    Join.Round -> PaintStrokeJoin.ROUND
                    Join.Bevel -> PaintStrokeJoin.BEVEL
                }
            skiaPaint.strokeMiter = stroke.miterLimit.toFloat()
            stroke.dash?.let { dash ->
                skiaPaint.pathEffect =
                    PathEffect.makeDash(
                        dash.map { it.toFloat() }.toFloatArray(),
                        stroke.dashOffset.toFloat(),
                    )
            }
            canvas.drawPath(path, skiaPaint)
            skiaPaint.close()
        }
        if (layered) canvas.restore()
    }

    private fun drawText(
        node: TextNode,
        canvas: Canvas,
        measurer: SkiaTextMeasurer,
    ) {
        val style = node.block.style
        val font = measurer.fontFor(style)
        val paint =
            node.style.fill?.let { fillPaint(it) } ?: SkiaPaint().apply { color = Color.Black.argb }
        val layered = node.style.opacity < 1.0
        if (layered)
            canvas.saveLayer(null, SkiaPaint().apply { alpha = alphaOf(node.style.opacity) })
        for (line in node.block.lines) {
            canvas.drawString(line.text, line.x.toFloat(), line.baseline.toFloat(), font, paint)
        }
        paint.close()
        if (layered) canvas.restore()
    }

    private fun pathOf(path: Path): SkiaPath {
        val skia = SkiaPath()
        path.writeTo(
            object : PathSink {
                override fun moveTo(
                    x: Double,
                    y: Double,
                ) {
                    skia.moveTo(x.toFloat(), y.toFloat())
                }

                override fun lineTo(
                    x: Double,
                    y: Double,
                ) {
                    skia.lineTo(x.toFloat(), y.toFloat())
                }

                override fun quadTo(
                    cx: Double,
                    cy: Double,
                    x: Double,
                    y: Double,
                ) {
                    skia.quadTo(cx.toFloat(), cy.toFloat(), x.toFloat(), y.toFloat())
                }

                override fun cubicTo(
                    c1x: Double,
                    c1y: Double,
                    c2x: Double,
                    c2y: Double,
                    x: Double,
                    y: Double,
                ) {
                    skia.cubicTo(
                        c1x.toFloat(),
                        c1y.toFloat(),
                        c2x.toFloat(),
                        c2y.toFloat(),
                        x.toFloat(),
                        y.toFloat(),
                    )
                }

                override fun close() {
                    skia.closePath()
                }
            },
        )
        return skia
    }

    private fun fillPaint(paint: Paint): SkiaPaint =
        when (paint) {
            is Paint.Solid -> SkiaPaint().apply { color = paint.color.argb }
            is Paint.LinearGradient ->
                SkiaPaint().apply {
                    shader =
                        Shader.makeLinearGradient(
                            paint.from.x.toFloat(),
                            paint.from.y.toFloat(),
                            paint.to.x.toFloat(),
                            paint.to.y.toFloat(),
                            paint.stops.map { it.color.argb }.toIntArray(),
                            paint.stops.map { it.offset.toFloat() }.toFloatArray(),
                        )
                }
            is Paint.RadialGradient ->
                SkiaPaint().apply {
                    shader =
                        Shader.makeRadialGradient(
                            paint.center.x.toFloat(),
                            paint.center.y.toFloat(),
                            paint.radius.toFloat(),
                            paint.stops.map { it.color.argb }.toIntArray(),
                            paint.stops.map { it.offset.toFloat() }.toFloatArray(),
                        )
                }
        }

    private fun matrixOf(transform: Affine): Matrix33 =
        Matrix33(
            transform.a.toFloat(),
            transform.c.toFloat(),
            transform.e.toFloat(),
            transform.b.toFloat(),
            transform.d.toFloat(),
            transform.f.toFloat(),
            0.0f,
            0.0f,
            1.0f,
        )

    private fun alphaOf(opacity: Double): Int = (opacity.coerceIn(0.0, 1.0) * 255.0).toInt()
}
