package io.hugouwu.d3mons.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.rememberTextMeasurer
import io.hugouwu.d3mons.render.NodeId
import io.hugouwu.d3mons.render.Scene

/**
 * Draws a [Scene] inside Compose, on any Compose target.
 *
 * The scene is a value, so the composable does no stateful reconciliation: pass a new scene and the
 * canvas redraws. Size the modifier to `scene.width × scene.height` (in dp at the host density) —
 * the scene is in logical pixels and is drawn 1:1.
 */
@Composable
public fun Chart(
    scene: Scene,
    modifier: Modifier = Modifier,
    onHit: ((NodeId?) -> Unit)? = null,
    onHover: ((NodeId?) -> Unit)? = null,
) {
    val textMeasurer = rememberTextMeasurer()
    val measurer = remember(textMeasurer) { ComposeTextMeasurer(textMeasurer) }

    Canvas(
        modifier =
            modifier
                .pointerInput(scene, onHit) {
                    if (onHit != null) {
                        detectTapGestures { offset ->
                            onHit(scene.hitIndex.at(offset.x.toDouble(), offset.y.toDouble()))
                        }
                    }
                }
                .pointerInput(scene, onHover) {
                    if (onHover == null) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (
                                event.type == PointerEventType.Move ||
                                    event.type == PointerEventType.Enter ||
                                    event.type == PointerEventType.Exit
                            ) {
                                val position = event.changes.lastOrNull()?.position
                                onHover(
                                    position?.let {
                                        scene.hitIndex.at(it.x.toDouble(), it.y.toDouble())
                                    },
                                )
                            }
                        }
                    }
                },
    ) {
        drawScene(scene, measurer)
    }
}
