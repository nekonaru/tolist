package com.tolist.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset

/**
 * One motion language for the whole app: quick and quiet for everyday
 * transitions, springy only where something celebrates (a check, a card press).
 */
object Motion {
    const val Fast = 150
    const val Medium = 250
    const val Slow = 400

    val PressSpring = spring<Float>(dampingRatio = 0.65f, stiffness = 1100f)
    val GentleSpring = spring<Float>(dampingRatio = 0.8f, stiffness = 380f)
    val BouncySpring = spring<Float>(dampingRatio = 0.45f, stiffness = 520f)

    fun <T> fade(duration: Int = Medium) = tween<T>(durationMillis = duration)

    val StandardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Material 3 emphasized decelerate: a quick departure and a long settle. */
    val EmphasizedEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Every colour and state change shares this spec. */
    val ColorChange = tween<Color>(durationMillis = Medium, easing = StandardEasing)

    /** Content entering a sheet, an expanded row or a dialog body. */
    fun <T> enter() = tween<T>(durationMillis = Medium, easing = EmphasizedEasing)

    /** Content leaving: shorter, so a dismissal never feels slow. */
    fun <T> exit() = tween<T>(durationMillis = Fast, easing = StandardEasing)

    /** Rows settling into a new place after an insert, removal or reorder. */
    val ListPlacement = spring<IntOffset>(dampingRatio = 0.9f, stiffness = 340f)
}

/**
 * False when the system animator duration scale is zero (Remove animations).
 * Compose carries that scale in the composition's coroutine context, so this
 * reads the same value its animations use. Decorative infinite animations
 * check it and fall back to a static frame.
 */
@Composable
fun rememberMotionEnabled(): Boolean {
    val scope = rememberCoroutineScope()
    return (scope.coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f) > 0f
}

/**
 * Scales a surface down slightly while pressed. Pair it with a clickable that
 * shares the same interaction source.
 */
@Composable
fun Modifier.pressScale(interactionSource: MutableInteractionSource, pressedScale: Float = 0.97f): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = Motion.PressSpring,
        label = "pressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
