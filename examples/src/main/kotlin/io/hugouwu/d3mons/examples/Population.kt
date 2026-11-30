package io.hugouwu.d3mons.examples

import io.hugouwu.d3mons.samples.loadCensus
import io.hugouwu.d3mons.samples.populationScene
import io.hugouwu.d3mons.skiko.SkiaBackend
import io.hugouwu.d3mons.skiko.SkiaTextMeasurer
import io.hugouwu.d3mons.svg.Svg
import java.io.File

/** Exports the final decade as SVG and PNG; the animated version lives in the Compose app. */
internal fun renderPopulation(output: File) {
    val data = loadCensus()
    val measurer = SkiaTextMeasurer()
    val scene = populationScene(data, data.frames().last(), measurer)
    File(output, "population.svg").writeText(Svg.serialize(scene))
    SkiaBackend.writePng(scene, File(output, "population.png"), measurer = measurer)
    println("population: population.svg + population.png")
}
