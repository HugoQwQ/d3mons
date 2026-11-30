package io.hugouwu.d3mons.examples.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.hugouwu.d3mons.array.Extent
import io.hugouwu.d3mons.axis.Axes
import io.hugouwu.d3mons.axis.AxisStyle
import io.hugouwu.d3mons.axis.axis
import io.hugouwu.d3mons.color.Color
import io.hugouwu.d3mons.compose.Chart
import io.hugouwu.d3mons.format.Formats
import io.hugouwu.d3mons.geometry.Point
import io.hugouwu.d3mons.render.NodeId
import io.hugouwu.d3mons.render.Paint
import io.hugouwu.d3mons.render.Scene
import io.hugouwu.d3mons.render.Style
import io.hugouwu.d3mons.render.TextStyle
import io.hugouwu.d3mons.render.scene
import io.hugouwu.d3mons.scale.Scales
import io.hugouwu.d3mons.shape.Curves
import io.hugouwu.d3mons.shape.Shapes

private val months =
    listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private val values = listOf(4.1, 5.6, 9.2, 13.4, 17.9, 21.3, 23.8, 23.1, 19.4, 13.8, 8.2, 4.9)
private val accent = Color.parse("#2563eb")!!
private val ink = Color.parse("#111827")!!
private val grid = Color.parse("#e5e7eb")!!
private val muted = Color.parse("#6b7280")!!
private val axisStyle =
    AxisStyle(color = muted, text = TextStyle(size = 11.0), tickSize = 5.0, tickPadding = 6.0)

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "d3mons — hover and click are scene hit-tests",
        state = rememberWindowState(width = 780.dp, height = 520.dp),
    ) {
        MaterialTheme { Surface(modifier = Modifier.fillMaxSize()) { Demo() } }
    }
}

@Composable
private fun Demo() {
    var hovered by remember { mutableStateOf<NodeId?>(null) }

    val x = remember { Scales.band(months, Extent(64.0, 680.0)) }
    val y = remember { Scales.linear(Extent(0.0, 25.0), Extent(300.0, 72.0)).nice(5) }
    fun px(index: Int): Double = x(months[index]) + x.bandwidth / 2.0

    // A new scene per hover change: the selection ring is just one more immutable node.
    val scene: Scene =
        remember(hovered) { chartScene(x, y, ::px, hovered?.let { it.value.toInt() }) }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Chart(
            scene = scene,
            modifier = Modifier.size(scene.width.dp, scene.height.dp),
            onHover = { hovered = it },
            onHit = { hovered = it },
        )
        val index = hovered?.value?.toInt()
        val message =
            if (index != null && index in months.indices) {
                "hover: ${months[index]} — ${Formats.number(".1f")(values[index])} °C  (node #${hovered?.value})"
            } else {
                "hover a point; hit testing is resolved by scene.hitIndex, so it behaves the same on every backend."
            }
        Text(
            message,
            modifier = Modifier.padding(top = 12.dp),
            color = androidx.compose.ui.graphics.Color(ink.argb),
        )
    }
}

private fun chartScene(
    x: io.hugouwu.d3mons.scale.BandScale<String>,
    y: io.hugouwu.d3mons.scale.ContinuousScale,
    px: (Int) -> Double,
    highlighted: Int?,
): Scene {
    val indices = months.indices.toList()
    return scene(720.0, 380.0, background = Paint.Solid(Color.White)) {
        text(
            "Mean temperature",
            Point(24.0, 30.0),
            TextStyle(size = 16.0, weight = 600),
            color = ink,
        )
        text(
            "hover a marker — core hit testing, Compose gesture bridge",
            Point(24.0, 48.0),
            TextStyle(size = 11.0),
            color = muted,
        )
        for (tick in y.ticks(5)) {
            line(Point(64.0, y(tick)), Point(680.0, y(tick)), Style.stroked(grid))
        }
        path(
            Shapes.area(indices)
                .x0 { px(it) }
                .x1 { px(it) }
                .y0 { y(0.0) }
                .y1 { y(values[it]) }
                .curve(Curves.monotoneX)
                .toPath(),
            Style(fill = Paint.Solid(accent.withAlpha(0.15))),
        )
        path(
            Shapes.line(indices).x { px(it) }.y { y(values[it]) }.curve(Curves.monotoneX).toPath(),
            Style.stroked(accent, width = 2.5),
        )
        for (index in indices) {
            val highlightedPoint = index == highlighted
            circle(
                Point(px(index), y(values[index])),
                if (highlightedPoint) 6.5 else 3.5,
                Style.filled(if (highlightedPoint) accent else accent.withAlpha(0.85)),
                id = NodeId(index.toLong()),
            )
        }
        axis(Axes.bottom(x).style(axisStyle), at = 300.0)
        axis(Axes.left(y).ticks(5).style(axisStyle), at = 64.0)
    }
}
