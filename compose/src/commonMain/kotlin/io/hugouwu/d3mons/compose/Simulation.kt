package io.hugouwu.d3mons.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import io.hugouwu.d3mons.force.ForceSimulation

/**
 * Advances [simulation] on the Compose frame clock and returns a frame counter to key drawing on.
 *
 * The library never owns a clock: the host decides how often to tick. Call this from a composable
 * that draws the simulation, and read its result in a `remember(frame) { … }` to rebuild the scene.
 *
 * @param active stop ticking without disposing the simulation (e.g. while paused)
 * @param ticksPerFrame steps per display frame; two or three warms a layout up quickly
 */
@Composable
public fun rememberSimulation(
    simulation: ForceSimulation<*>,
    active: Boolean = true,
    ticksPerFrame: Int = 1,
): Int {
    var frame by remember(simulation) { mutableIntStateOf(0) }
    LaunchedEffect(simulation, active, ticksPerFrame) {
        if (!active) return@LaunchedEffect
        while (true) {
            withFrameNanos {
                if (!simulation.isFinished) {
                    simulation.tick(ticksPerFrame)
                    frame++
                }
            }
        }
    }
    return frame
}
