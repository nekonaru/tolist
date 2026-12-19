package com.tolist.app.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** How a screen looks at a given predictive back gesture progress. */
internal data class BackTransform(
    val scale: Float,
    val alpha: Float,
    val slide: Float,
)

/**
 * Pure transform for the back gesture: 0 is the normal screen, 1 is fully
 * dragged. The scale, fade and slide all grow linearly with the progress.
 */
internal fun backTransform(progress: Float): BackTransform {
    val p = progress.coerceIn(0f, 1f)
    return BackTransform(
        scale = 1f - 0.08f * p,
        alpha = 1f - 0.5f * p,
        slide = p,
    )
}

/**
 * Wraps a screen in the predictive back gesture: the content follows the
 * gesture with a scale, fade and slide, then closes on commit or springs
 * back on cancel. The content stays in the composition for the whole
 * gesture, so a cancel keeps every piece of screen state.
 *
 * With [enabled] false no callback is registered and the system back keeps
 * its default behavior, including the predictive animation that exits the
 * app.
 */
@Composable
fun PredictiveBackContainer(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    PredictiveBackHandler(enabled = enabled) { events ->
        try {
            events.collect { event -> progress.snapTo(event.progress) }
            progress.snapTo(0f)
            onBack()
        } catch (cancel: CancellationException) {
            scope.launch { progress.animateTo(0f, Motion.GentleSpring) }
            throw cancel
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val transform = backTransform(progress.value)
                scaleX = transform.scale
                scaleY = transform.scale
                alpha = transform.alpha
                translationX = 56.dp.toPx() * transform.slide
                transformOrigin = TransformOrigin(0f, 0.5f)
            },
    ) {
        content()
    }
}
