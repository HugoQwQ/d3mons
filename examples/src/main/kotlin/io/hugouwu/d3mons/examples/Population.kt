package io.hugouwu.d3mons.examples

import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.dsv.Dsv
import io.hugouwu.d3mons.format.Formats
import io.hugouwu.d3mons.geometry.Affine
import io.hugouwu.d3mons.geometry.PathBuilder
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.geometry.Rect
import io.hugouwu.d3mons.hierarchy.Hierarchy
import io.hugouwu.d3mons.hierarchy.Tiles
import io.hugouwu.d3mons.hierarchy.hierarchy
import io.hugouwu.d3mons.hierarchy.treemap
import io.hugouwu.d3mons.interpolate.ColorSpace
import io.hugouwu.d3mons.interpolate.Interpolators
import io.hugouwu.d3mons.render.Paint
import io.hugouwu.d3mons.render.Scene
import io.hugouwu.d3mons.render.Style
import io.hugouwu.d3mons.render.TextStyle
import io.hugouwu.d3mons.render.scene
import io.hugouwu.d3mons.skiko.SkiaBackend
import io.hugouwu.d3mons.svg.Svg
import java.io.File
import kotlin.math.sqrt

private const val TREEMAP_WIDTH = 928.0
private const val TREEMAP_HEIGHT = 928.0
private const val TOP_OFFSET = 20.0
private const val FONT_SIZE = 10.0

private val category10 =
    listOf(
            "#1f77b4",
            "#ff7f0e",
            "#2ca02c",
            "#d62728",
            "#9467bd",
            "#8c564b",
            "#e377c2",
            "#7f7f7f",
            "#bcbd22",
            "#17becf",
        )
        .map { Color.parse(it)!! }

private val labelGrey = Color.parse("#777777")!!
private val boxStroke = Color.parse("#cccccc")!!
private val textStyle = TextStyle(size = FONT_SIZE)

internal data class CensusState(
    val name: String,
    val region: String,
    val division: String,
    val values: DoubleArray,
)

internal sealed interface CensusNode {
    val name: String

    data class Root(val yearCount: Int) : CensusNode {
        override val name: String = ""
        val regions: MutableList<Region> = mutableListOf()
    }

    data class Region(
        override val name: String,
    ) : CensusNode {
        val divisions: MutableList<Division> = mutableListOf()
    }

    data class Division(
        override val name: String,
        val region: String,
    ) : CensusNode {
        val states: MutableList<Leaf> = mutableListOf()
    }

    data class Leaf(val state: CensusState) : CensusNode {
        override val name: String
            get() = state.name
    }
}

internal class CensusData(
    val years: List<Int>,
    val data: CensusNode.Root,
    val maxTotal: Double,
) {
    val root: Hierarchy<CensusNode> =
        hierarchy<CensusNode>(data) { node ->
                when (node) {
                    is CensusNode.Root -> node.regions.toList()
                    is CensusNode.Region -> node.divisions.toList()
                    is CensusNode.Division -> node.states.toList()
                    is CensusNode.Leaf -> null
                }
            }
            .sum { node -> if (node is CensusNode.Leaf) node.state.values.sumOf { it } else 0.0 }
            .sort(compareByDescending { it.value })

    private val treemap =
        treemap<CensusNode>()
            .tile(Tiles.resquarify)
            .padding { if (it.height == 1) 1.0 else 0.0 }
            .round(true)

    fun totalAt(index: Int): Double =
        root.leaves().sumOf { leaf -> (leaf.data as CensusNode.Leaf).state.values[index] }

    /** Layout for one frame; resquarify keeps the row structure, so frames interpolate cleanly. */
    fun frameAt(index: Int): TreemapFrame {
        root.sum { node -> if (node is CensusNode.Leaf) node.state.values[index] else 0.0 }
        val total = totalAt(index)
        val k = if (maxTotal > 0.0) sqrt(total / maxTotal) else 0.0
        treemap.size(TREEMAP_WIDTH * k, TREEMAP_HEIGHT * k).layout(root)
        val tx = (1.0 - k) / 2.0 * TREEMAP_WIDTH
        val ty = (1.0 - k) / 2.0 * TREEMAP_HEIGHT

        val leaves =
            root.leaves().map { leaf ->
                val state = (leaf.data as CensusNode.Leaf).state
                LeafShape(
                    name = state.name,
                    region = state.region,
                    value = state.values[index],
                    x0 = leaf.x0 + tx,
                    y0 = leaf.y0 + ty,
                    x1 = leaf.x1 + tx,
                    y1 = leaf.y1 + ty,
                )
            }
        val boxes =
            years.indices.map { yearIndex ->
                val yearTotal = totalAt(yearIndex)
                val boxK = if (maxTotal > 0.0) sqrt(yearTotal / maxTotal) else 0.0
                BoxShape(
                    year = years[yearIndex],
                    total = yearTotal,
                    k = boxK,
                    opacity = if (yearIndex >= index) 1.0 else 0.0,
                )
            }
        return TreemapFrame(index.toDouble(), leaves, boxes)
    }
}

internal data class LeafShape(
    val name: String,
    val region: String,
    val value: Double,
    val x0: Double,
    val y0: Double,
    val x1: Double,
    val y1: Double,
) {
    fun plus(other: LeafShape, t: Double): LeafShape =
        LeafShape(
            name = name,
            region = region,
            value = value + (other.value - value) * t,
            x0 = lerp(x0, other.x0, t),
            y0 = lerp(y0, other.y0, t),
            x1 = lerp(x1, other.x1, t),
            y1 = lerp(y1, other.y1, t),
        )
}

internal data class BoxShape(
    val year: Int,
    val total: Double,
    val k: Double,
    val opacity: Double,
) {
    fun plus(other: BoxShape, t: Double): BoxShape =
        BoxShape(
            year = year,
            total = total + (other.total - total) * t,
            k = lerp(k, other.k, t),
            opacity = lerp(opacity, other.opacity, t),
        )
}

internal data class TreemapFrame(
    val index: Double,
    val leaves: List<LeafShape>,
    val boxes: List<BoxShape>,
)

private fun lerp(start: Double, end: Double, t: Double): Double = start + (end - start) * t

/** Interpolates two frames the way d3's transition does: rects, values and box opacity. */
internal fun tween(from: TreemapFrame, to: TreemapFrame, t: Double): TreemapFrame {
    val byName = to.leaves.associateBy { it.name }
    val leaves = from.leaves.mapNotNull { leaf -> byName[leaf.name]?.let { leaf.plus(it, t) } }
    val boxes = from.boxes.zip(to.boxes).map { (start, end) -> start.plus(end, t) }
    return TreemapFrame(lerp(from.index, to.index, t), leaves, boxes)
}

internal fun loadCensus(): CensusData {
    val tsv = Dsv.readTsv(resource("/census/population.tsv"))
    val regions = Dsv.readCsv(resource("/census/census-regions.csv")).records()

    val yearColumns = tsv.header.drop(1).takeWhile { it.toIntOrNull() != null }
    val years = yearColumns.map { it.toInt() }.sorted()
    val columnOf = yearColumns.withIndex().associate { it.value.toInt() to it.index }

    val regionOf = regions.associate { it["State"] to it["Region"] }
    val divisionOf = regions.associate { it["State"] to it["Division"] }

    val root = CensusNode.Root(years.size)
    val states = mutableListOf<CensusState>()

    for (row in tsv.rows) {
        val name = row.getOrNull(0)?.trim().orEmpty()
        if (name.isEmpty() || name == "UNITED STATES") continue
        val region = regionOf[name] ?: continue
        val division = divisionOf[name] ?: continue
        val values =
            DoubleArray(years.size) { yearIndex ->
                val cell =
                    row.getOrNull(columnOf.getValue(years[yearIndex]) + 1)?.replace(",", "")?.trim()
                cell?.toDoubleOrNull() ?: 0.0
            }
        states += CensusState(name, region, division, values)
    }

    val regionIndex = mutableMapOf<String, CensusNode.Region>()
    val divisionIndex = mutableMapOf<Pair<String, String>, CensusNode.Division>()
    for (state in states) {
        val region =
            regionIndex.getOrPut(state.region) {
                CensusNode.Region(state.region).also { root.regions += it }
            }
        val division =
            divisionIndex.getOrPut(state.region to state.division) {
                CensusNode.Division(state.division, state.region).also { region.divisions += it }
            }
        division.states += CensusNode.Leaf(state)
    }

    val maxTotal = years.indices.maxOf { index -> states.sumOf { it.values[index] } }
    return CensusData(years, root, maxTotal)
}

private fun resource(path: String): String {
    val stream = object {}.javaClass.getResourceAsStream(path) ?: error("missing resource $path")
    return stream.bufferedReader(Charsets.UTF_8).readText()
}

/** Renders the treemap for one year. */
internal fun populationScene(
    data: CensusData,
    frame: TreemapFrame,
    measurer: io.hugouwu.d3mons.render.TextMeasurer,
): Scene {
    val palette =
        data.data.regions.mapIndexed { index, region ->
            region.name to faded(category10[index % category10.size])
        }
    val colors = palette.toMap()

    return scene(
        TREEMAP_WIDTH,
        TREEMAP_HEIGHT + TOP_OFFSET,
        measurer = measurer,
        background = Paint.Solid(Color.White),
    ) {
        // Boxes for later years, drawn back to front, each labelled above its top-left corner.
        for (box in frame.boxes.asReversed()) {
            if (box.opacity < 0.01) continue
            val left = (1.0 - box.k) / 2.0 * TREEMAP_WIDTH
            val top = (1.0 - box.k) / 2.0 * TREEMAP_HEIGHT
            group(
                groupTransform = Affine.translate(left, top + TOP_OFFSET),
                opacity = box.opacity,
            ) {
                rect(
                    Rect.of(0.0, 0.0, box.k * TREEMAP_WIDTH, box.k * TREEMAP_HEIGHT),
                    Style.stroked(boxStroke),
                )
                val yearText = box.year.toString()
                text(
                    yearText,
                    Point(0.0, -6.0),
                    TextStyle(size = FONT_SIZE, weight = 600),
                    color = labelGrey,
                )
                val offset =
                    measurer
                        .measure("$yearText ", TextStyle(size = FONT_SIZE, weight = 600))
                        .advance
                text(
                    Formats.number(",d")(box.total),
                    Point(offset, -6.0),
                    textStyle,
                    color = labelGrey,
                )
            }
        }

        for (leaf in frame.leaves) {
            val width = leaf.x1 - leaf.x0
            val height = leaf.y1 - leaf.y0
            if (width <= 0.0 || height <= 0.0) continue
            group(groupTransform = Affine.translate(leaf.x0, leaf.y0 + TOP_OFFSET)) {
                rect(
                    Rect.of(0.0, 0.0, width, height),
                    Style.filled(colors[leaf.region] ?: category10[0]),
                )
                group(
                    clip = PathBuilder().apply { rect(Rect.of(0.0, 0.0, width, height)) }.build(),
                ) {
                    text(leaf.name, Point(3.0, 1.1 * FONT_SIZE), textStyle)
                    text(
                        Formats.number(",d")(leaf.value),
                        Point(3.0, 2.3 * FONT_SIZE),
                        textStyle,
                        opacity = 0.7,
                    )
                }
            }
        }
    }
}

private fun faded(color: Color): Color =
    Interpolators.color(color, Color.White, ColorSpace.Rgb)(0.5)

/**
 * Writes the treemap as SVG and PNG for the final year, plus an animated PNG sequence and an HTML
 * player that walks the years the way the original scrubber does.
 */
internal fun renderPopulation(output: File) {
    val data = loadCensus()
    val measurer = io.hugouwu.d3mons.skiko.SkiaTextMeasurer()
    val directory = File(output, "population").apply { mkdirs() }

    val last = data.years.lastIndex
    val finalScene = populationScene(data, data.frameAt(last), measurer)
    File(output, "population.svg").writeText(Svg.serialize(finalScene))
    SkiaBackend.writePng(
        finalScene,
        File(output, "population.png"),
        scale = 1.0f,
        measurer = measurer,
    )

    val steps = 4
    val frames = mutableListOf<File>()
    for (index in 0 until last) {
        val from = data.frameAt(index)
        val to = data.frameAt(index + 1)
        for (step in 0 until steps) {
            val frame = tween(from, to, step.toDouble() / steps)
            val scene = populationScene(data, frame, measurer)
            val file = File(directory, "frame-%03d.png".format(frames.size))
            SkiaBackend.writePng(scene, file, measurer = measurer)
            frames += file
        }
    }
    val finalFrame = populationScene(data, data.frameAt(last), measurer)
    val finalFile = File(directory, "frame-%03d.png".format(frames.size))
    SkiaBackend.writePng(finalFrame, finalFile, measurer = measurer)
    frames += finalFile

    File(output, "population.html")
        .writeText(playerPage(frames.map { "population/" + it.name }, data.years))
    println("population: ${frames.size} frames + population.svg/png in ${output.absolutePath}")
}

private fun playerPage(
    frames: List<String>,
    years: List<Int>,
): String {
    val images = frames.joinToString(",") { "\"$it\"" }
    return """
        <!doctype html>
        <html lang="en">
        <head>
          <meta charset="utf-8">
          <title>d3mons — US population treemap</title>
          <style>
            body { margin: 0; padding: 24px; background: #f8fafc; font: 14px system-ui, sans-serif; color: #111827; }
            h1 { font-size: 18px; margin: 0 0 4px; }
            p { color: #6b7280; margin: 0 0 16px; }
            .frame { background: #fff; border: 1px solid #e5e7eb; border-radius: 10px; padding: 8px; }
            img { width: 100%; height: auto; display: block; }
            .controls { display: flex; gap: 12px; align-items: center; margin-top: 12px; }
            input[type=range] { flex: 1; }
            button { font: inherit; padding: 6px 14px; border-radius: 6px; border: 1px solid #d1d5db; background: #fff; cursor: pointer; }
          </style>
        </head>
        <body>
          <h1>US population by state, 1790–1990</h1>
          <p>Treemap layout by d3mons-hierarchy (resquarify), labels clipped per cell, transitions interpolated per frame.</p>
          <div class="frame"><img id="frame" src="${frames.first()}" alt="population treemap"></div>
          <div class="controls">
            <button id="play">Pause</button>
            <input id="scrub" type="range" min="0" max="${frames.size - 1}" value="0" step="1">
            <span id="year">${years.first()}</span>
          </div>
          <script>
            const frames = [$images];
            const years = ${years.joinToString(",")};
            const perYear = ${(frames.size - 1).toDouble() / (years.size - 1)};
            const img = document.getElementById("frame");
            const scrub = document.getElementById("scrub");
            const yearLabel = document.getElementById("year");
            const play = document.getElementById("play");
            const preload = frames.map((src) => { const image = new Image(); image.src = src; return image; });
            let index = 0, playing = true, last = 0;
            function show(i) {
              index = (i + frames.length) % frames.length;
              img.src = preload[index].src;
              scrub.value = index;
              yearLabel.textContent = years[Math.min(years.length - 1, Math.round(index / perYear))];
            }
            function tick(now) {
              if (playing && now - last > 40) { show(index + 1); last = now; }
              requestAnimationFrame(tick);
            }
            scrub.addEventListener("input", () => { playing = false; play.textContent = "Play"; show(+scrub.value); });
            play.addEventListener("click", () => { playing = !playing; play.textContent = playing ? "Pause" : "Play"; });
            requestAnimationFrame(tick);
          </script>
        </body>
        </html>
    """
        .trimIndent()
}
