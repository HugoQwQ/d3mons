package io.hugouwu.d3mons.examples.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.renderComposeScene
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.hugouwu.d3mons.compose.Chart
import io.hugouwu.d3mons.compose.ComposeTextMeasurer
import io.hugouwu.d3mons.samples.loadCensus
import io.hugouwu.d3mons.samples.populationScene
import java.io.File
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

private const val WIDTH = 700.0
private const val HEIGHT = 700.0

/**
 * Renders the same composable the window shows, headlessly, so CI and the README can see the
 * Compose output without a display.
 */
fun main() {
    val data = loadCensus(WIDTH, HEIGHT)
    val frames = data.frames()

    val image =
        renderComposeScene(width = 740, height = 820) {
            MaterialTheme {
                Column(
                    modifier = Modifier.background(Color.White).padding(20.dp),
                    verticalArrangement =
                        androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "US population by state, 1790–1990",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "1990 · d3mons-hierarchy treemap, resquarified, rendered by Compose",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    PreviewChart(data, frames.last())
                }
            }
        }

    val output = File("build/preview/population-compose.png")
    output.parentFile?.mkdirs()
    val bytes = image.encodeToData(EncodedImageFormat.PNG)?.bytes ?: error("could not encode PNG")
    output.writeBytes(bytes)
    println("wrote ${output.absolutePath} (${bytes.size} bytes)")
}

@Composable
private fun PreviewChart(
    data: io.hugouwu.d3mons.samples.CensusData,
    frame: io.hugouwu.d3mons.samples.TreemapFrame,
) {
    val textMeasurer = rememberTextMeasurer()
    val measurer = remember(textMeasurer) { ComposeTextMeasurer(textMeasurer) }
    val scene = remember(frame) { populationScene(data, frame, measurer) }
    Chart(scene = scene, modifier = Modifier.size(scene.width.dp, scene.height.dp))
}

@Suppress("unused") private fun unused(image: Image): Image = image
