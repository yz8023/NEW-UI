package com.zeroui.kit.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.rememberInfiniteTransition
import kotlin.math.sin
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/** Press shrink amount; 1f disables the press motion. */
val LocalPressFeedbackScale = compositionLocalOf { 0.96f }

/** Whether rejected interactions (non-dismissible dialog, invalid tap) shake. */
val LocalShakeFeedback = compositionLocalOf { true }

/**
 * Press weight: the element shrinks towards [pressedScale] while pressed and
 * springs back on release. No ripple — glass surfaces read better without.
 */
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
    enabled: Boolean = true,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(reboundDampingRatio(0.8f, 0.5f), 400f, 0.001f),
        label = "pressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Impact shake (ported from the reference project): different frequency per
 * axis, amplitude decaying linearly to zero — a punch, not a blur. Sources
 * are never summed; call once per impact.
 *
 * @param trigger change this value to fire the shake; `null` never fires.
 */
fun Modifier.impactShake(
    trigger: Any?,
    amplitude: Float = 10f,
    durationMs: Int = 300,
): Modifier = composed {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger == null) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMs, easing = LinearEasing))
    }
    graphicsLayer {
        val p = progress.value
        val envelope = (1f - p).coerceAtLeast(0f)
        val seconds = p * durationMs / 1000f
        translationX = sin(seconds * 47f) * amplitude * envelope
        translationY = sin(seconds * 31f + 1.3f) * amplitude * envelope
    }
}

/**
 * Entrance with a stagger delay: each card fades in and rises once, in row
 * order. The finished state is the default when [enabled] is false, so
 * reduced-motion users never get stuck invisible content.
 */
@Composable
fun StaggeredReveal(
    index: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    staggerMs: Int = 40,
    startDelayMs: Int = 60,
    translateYDp: Int = 18,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(!enabled) }
    LaunchedEffect(enabled, index) {
        if (enabled) {
            kotlinx.coroutines.delay((startDelayMs + index * staggerMs).toLong())
            visible = true
        }
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(reboundDampingRatio(1f, 0.6f), 500f, 0.01f),
        label = "staggerReveal",
    )
    val offsetPx = with(LocalDensity.current) { translateYDp.dp.toPx() }
    Box(modifier = modifier.graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * offsetPx
    }) {
        content()
    }
}
