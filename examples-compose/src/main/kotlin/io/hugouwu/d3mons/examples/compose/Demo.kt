package io.hugouwu.d3mons.examples.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.hugouwu.d3mons.compose.Chart
import io.hugouwu.d3mons.compose.ComposeTextMeasurer
import io.hugouwu.d3mons.format.Formats
import io.hugouwu.d3mons.render.NodeId
import io.hugouwu.d3mons.samples.CensusData
import io.hugouwu.d3mons.samples.TreemapFrame
import io.hugouwu.d3mons.samples.loadCensus
import io.hugouwu.d3mons.samples.populationScene
import io.hugouwu.d3mons.samples.tween
import kotlin.math.floor
import kotlin.math.roundToInt

private const val WIDTH = 700.0
private const val HEIGHT = 700.0

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "d3mons — US population treemap",
        state = rememberWindowState(width = 820.dp, height = 900.dp),
    ) {
        MaterialTheme { Surface(modifier = Modifier.fillMaxSize()) { PopulationDemo() } }
    }
}

@Composable
private fun DemoScreen() {
    var tab by remember { mutableStateOf(0) }
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { tab = 0 }) { Text("US population") }
            Button(onClick = { tab = 1 }) { Text("Force graph") }
        }
        when (tab) {
            0 -> PopulationDemo()
            else -> ForceGraphDemo()
        }
    }
}

@Composable
private fun PopulationDemo() {
    val data = remember { loadCensus(WIDTH, HEIGHT) }
    val frames = remember { data.frames() }
    var playing by remember { mutableStateOf(true) }
    var position by remember { mutableFloatStateOf(0f) }
    var hovered by remember { mutableStateOf<NodeId?>(null) }

    // The frame clock is the driver, exactly as the host is meant to drive the library.
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) {
                    // The original transition spends 2.5s per decade.
                    val decades = (now - last) / 1_000_000_000f / 2.5f
                    position += decades
                    if (position > frames.lastIndex) position = 0f
                }
                last = now
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text("US population by state, 1790–1990", style = MaterialTheme.typography.titleMedium)
            Text(
                "Treemap layout by d3mons-hierarchy (resquarify); frames interpolated by the Compose clock.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        PopulationTreemap(
            data = data,
            frames = frames,
            position = position,
            hovered = hovered,
            onHover = { hovered = it },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = { playing = !playing },
                shape = RoundedCornerShape(6.dp),
            ) {
                Text(if (playing) "Pause" else "Play")
            }
            Slider(
                value = position,
                onValueChange = {
                    position = it
                    playing = false
                },
                valueRange = 0f..frames.lastIndex.toFloat(),
                steps = frames.size - 2,
                modifier = Modifier.weight(1f),
            )
            Text(
                yearAt(data, position),
                modifier = Modifier.width(48.dp),
                style = MaterialTheme.typography.titleSmall,
            )
        }

        HoveredLabel(data, frames, position, hovered)
    }
}

@Composable
private fun PopulationTreemap(
    data: CensusData,
    frames: List<TreemapFrame>,
    position: Float,
    hovered: NodeId?,
    onHover: (NodeId?) -> Unit,
) {
    val textMeasurer = rememberTextMeasurer()
    val measurer = remember(textMeasurer) { ComposeTextMeasurer(textMeasurer) }
    val frame = remember(position) { interpolatedFrame(frames, position) }
    val scene = remember(frame, hovered) { populationScene(data, frame, measurer, hovered) }

    Chart(
        scene = scene,
        modifier = Modifier.size(scene.width.dp, scene.height.dp).clip(RoundedCornerShape(8.dp)),
        onHover = onHover,
        onHit = onHover,
    )
}

@Composable
private fun HoveredLabel(
    data: CensusData,
    frames: List<TreemapFrame>,
    position: Float,
    hovered: NodeId?,
) {
    val frame = remember(position, hovered) { interpolatedFrame(frames, position) }
    val name = data.nameOf(hovered)
    val value = name?.let { state -> frame.leaves.firstOrNull { it.name == state }?.value }
    val text =
        if (name != null && value != null) {
            "$name — ${Formats.number(",d")(value)}"
        } else {
            "Hover a state for its population at this decade."
        }
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

private fun interpolatedFrame(
    frames: List<TreemapFrame>,
    position: Float,
): TreemapFrame {
    val clamped = position.coerceIn(0f, frames.lastIndex.toFloat())
    val from = floor(clamped).toInt()
    val to = (from + 1).coerceAtMost(frames.lastIndex)
    return if (from == to) frames[from]
    else tween(frames[from], frames[to], (clamped - from).toDouble())
}

private fun yearAt(
    data: CensusData,
    position: Float,
): String = data.years[position.roundToInt().coerceIn(0, data.years.lastIndex)].toString()
