package com.tolist.app.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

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
 * Direction-aware push for AnimatedContent: the incoming screen fades in from
 * the side it came from, the outgoing one leaves the other way with the
 * shorter exit spec.
 */
fun <S> AnimatedContentTransitionScope<S>.pushThrough(forward: Boolean): ContentTransform {
    val enter = slideInHorizontally(animationSpec = Motion.enter()) { width ->
        if (forward) width / 7 else -width / 7
    } + fadeIn(animationSpec = Motion.enter())
    val exit = slideOutHorizontally(animationSpec = Motion.exit()) { width ->
        if (forward) -width / 10 else width / 10
    } + fadeOut(animationSpec = Motion.exit())
    return enter togetherWith exit
}

/**
 * Scale and fade swap for content that changes in place, such as a play icon
 * becoming a pause icon.
 */
fun <S> AnimatedContentTransitionScope<S>.swapThrough(): ContentTransform {
    val enter = fadeIn(animationSpec = Motion.enter()) +
        scaleIn(initialScale = 0.9f, animationSpec = Motion.enter())
    val exit = fadeOut(animationSpec = Motion.exit()) +
        scaleOut(targetScale = 0.9f, animationSpec = Motion.exit())
    return enter togetherWith exit
}

/**
 * Runs the enter and exit of a dialog's content with the shared motion specs.
 * [content] receives the animated modifier for the dialog surface and a
 * [close] function that plays the exit before running its callback, so a
 * dialog is never removed mid-animation.
 */
@Composable
fun AnimatedDialog(
    content: @Composable (modifier: Modifier, close: (after: () -> Unit) -> Unit) -> Unit,
) {
    val scale = remember { Animatable(0.92f) }
    val alpha = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        coroutineScope {
            launch { scale.animateTo(1f, Motion.enter()) }
            launch { alpha.animateTo(1f, Motion.enter()) }
        }
    }
    val close: (after: () -> Unit) -> Unit = { after ->
        if (!closing) {
            closing = true
            scope.launch {
                coroutineScope {
                    launch { scale.animateTo(0.94f, Motion.exit()) }
                    launch { alpha.animateTo(0f, Motion.exit()) }
                }
                after()
            }
        }
    }
    content(
        Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
            this.alpha = alpha.value
        },
        close,
    )
}

/**
 * Fades and lifts sheet content in as the sheet settles into place. The sheet
 * itself already slides; this only softens the moment its content appears.
 */
@Composable
fun Modifier.sheetEnter(): Modifier {
    val alpha = remember { Animatable(0f) }
    val lift = remember { Animatable(12f) }
    LaunchedEffect(Unit) {
        coroutineScope {
            launch { alpha.animateTo(1f, Motion.enter()) }
            launch { lift.animateTo(0f, Motion.enter()) }
        }
    }
    return graphicsLayer {
        this.alpha = alpha.value
        translationY = lift.value
    }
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
