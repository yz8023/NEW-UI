package com.zeroui.kit.glass

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.shapes.Capsule
import com.zeroui.kit.R
import com.zeroui.kit.components.Icon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Floating-button dock style: the dock collapses into a small glass ball that
 * parks at the bottom edge. Works with EVERY glass theme — the ball picks its
 * material from what the caller provides ([liquid] > [blur] > plain surface),
 * so the style switch changes the ball's skin, never the behaviour.
 *
 * - Drag: the ball follows the finger 1:1 (synchronous state writes, the same
 *   pattern that fixed the dock pill) in every direction; on release it
 *   springs to the nearest parking spot — centre or either edge.
 * - Tap: expands into the full dock ([dock]).
 * - Long press: expands immediately; the rest of that gesture is swallowed so
 *   it does not toggle straight back.
 * - Expanded: tapping any tab selects it and collapses the dock (the caller
 *   handles that inside [dock]); tapping anywhere beside the dock also
 *   collapses it.
 *
 * The ball position survives recomposition (session-scoped saveable).
 */
@Composable
fun LiquidDockFab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    ballIcon: ImageVector,
    modifier: Modifier = Modifier,
    liquid: LiquidBackdrop? = null,
    blur: BlurBackdrop? = null,
    ballSize: Dp = 56f.dp,
    intensity: Float = 1f,
    /** Locked to the centre: no edge parking; a horizontal drag past the
     *  threshold springs back AND switches the page. */
    locked: Boolean = false,
    onSwitchPage: (Int) -> Unit = {},
    dock: @Composable () -> Unit,
) {
    val tuning = LocalDockGlassTuning.current
    val bottomBlur = LocalBottomBarBlur.current
    val containerColor = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f)
    val plainColor = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
    val animationScope = rememberCoroutineScope()

    // Ball offset from its resting centre, in px. Written SYNCHRONOUSLY by the
    // drag: a plain state, not an Animatable — async snaps lose the race
    // against the next animation update (the dock pill lesson).
    var offsetX by rememberSaveable { mutableFloatStateOf(0f) }
    var offsetY by rememberSaveable { mutableFloatStateOf(0f) }
    val pressed = remember { mutableStateOf(false) }
    // BW16 edge-snap deformation: the settle spring is underdamped and its
    // overshoot past the edge converts into squash (normal compresses down to
    // 0.62, tangent bulges 1.1x) instead of the ball sliding off-screen.
    var squashNormal by remember { mutableFloatStateOf(1f) }
    var squashTangent by remember { mutableFloatStateOf(1f) }
    // pointerInput(Unit) captures the FIRST composition's closures, so a
    // toggled `locked` (or a rebuilt onSwitchPage) would never be seen — the
    // locked-centre switch was dead at runtime despite correct wiring. Every
    // value the gesture/settle path reads must go through live state.
    val lockedNow by rememberUpdatedState(locked)
    val switchPageNow by rememberUpdatedState(onSwitchPage)
    // Cancelled whenever a new drag claims the pointer: a running settle
    // spring fighting the finger = heavy drag + flicker ghosting.
    val settleJob = remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    BoxWithConstraints(
        modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val density = LocalDensity.current
        val ballPx = with(density) { ballSize.toPx() }
        val marginPx = with(density) { 12f.dp.toPx() }
        val maxX = ((constraints.maxWidth - ballPx) / 2f - marginPx).coerceAtLeast(0f)
        val maxY = with(density) { 64f.dp.toPx() }

        fun settle() {
            settleJob.value?.cancel()
            settleJob.value = animationScope.launch {
                val targetX = when {
                    lockedNow -> 0f
                    offsetX <= -maxX * 0.34f -> -maxX
                    offsetX >= maxX * 0.34f -> maxX
                    else -> 0f
                }
                val animation = Animatable(Offset(offsetX, offsetY), Offset.VectorConverter)
                // Underdamped (0.62): the overshoot past the edge IS the snap.
                animation.animateTo(
                    Offset(targetX, 0f),
                    spring(dampingRatio = 0.62f, stiffness = 900f),
                ) {
                    val v = value
                    offsetX = v.x
                    offsetY = v.y
                    val over = if (targetX > 0f) v.x - targetX else if (targetX < 0f) targetX - v.x else 0f
                    if (over > 0f) {
                        val pen = (over / ballPx).coerceAtMost(0.38f)
                        squashNormal = (1f - pen).coerceAtLeast(0.62f)
                        squashTangent = 1f + pen * 1.1f
                        offsetX = targetX
                    } else {
                        squashNormal = 1f
                        squashTangent = 1f
                    }
                }
                squashNormal = 1f
                squashTangent = 1f
            }
        }

        val ballGesture = Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pressed.value = true
                var claimed = false
                var longFired = false
                var anchor = down.position
                var origin = Offset(offsetX, offsetY)
                var dragX = 0f
                val longJob = animationScope.launch {
                    delay(viewConfiguration.longPressTimeoutMillis)
                    longFired = true
                    onExpandedChange(true)
                }
                try {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (longFired) {
                            // Swallow EVERYTHING after the long press fired —
                            // the UP included, or the tap toggles straight back.
                            change.consume()
                        }
                        if (!change.pressed) break
                        if (!claimed && !longFired) {
                            val d = change.position - down.position
                            if (abs(d.x) >= viewConfiguration.touchSlop ||
                                abs(d.y) >= viewConfiguration.touchSlop
                            ) {
                                longJob.cancel()
                                claimed = true
                                anchor = change.position
                                origin = Offset(offsetX, offsetY)
                            }
                        }
                        if (claimed) {
                            settleJob.value?.cancel()
                            val next = origin + (change.position - anchor)
                            // Raw travel (unclamped) drives the page-switch
                            // decision; the ball position itself may be
                            // rubber-banded by locked mode.
                            val rawX = next.x - origin.x
                            if (lockedNow) {
                                // Locked: the ball is PINNED to the centre —
                                // the finger can only stretch it a fraction of
                                // the ball size (rubber band), so it can never
                                // be parked anywhere else, regardless of the
                                // settle logic.
                                val stretchX = ballPx * 0.22f
                                val stretchY = ballPx * 0.10f
                                offsetX = (origin.x + rawX).coerceIn(-stretchX, stretchX)
                                offsetY = next.y.coerceIn(-stretchY, 0f)
                            } else {
                                offsetX = next.x.coerceIn(-maxX, maxX)
                                offsetY = next.y.coerceIn(-maxY, 0f)
                            }
                            dragX = rawX
                            change.consume()
                        }
                    }
                    if (claimed) {
                        // Locked mode: a horizontal drag past the threshold is
                        // a PAGE SWITCH (ball springs back to centre). The
                        // decision uses the RAW travel, not the clamped ball
                        // position, so the rubber band never eats the gesture.
                        if (lockedNow) {
                            val threshold = with(density) { 56f.dp.toPx() }
                            if (dragX > threshold) switchPageNow(1)
                            else if (dragX < -threshold) switchPageNow(-1)
                        }
                        settle()
                    }
                } finally {
                    longJob.cancel()
                    pressed.value = false
                }
            }
        }

        AnimatedContent(
            targetState = expanded,
            transitionSpec = {
                (scaleIn(initialScale = 0.6f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 375f)) + fadeIn()) togetherWith
                    (scaleOut(targetScale = 0.6f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 375f)) + fadeOut())
            },
            label = "dockFab",
            modifier = Modifier.fillMaxWidth(),
        ) { isExpanded ->
            val ballLabel = stringResource(
                if (isExpanded) R.string.dock_fab_collapse else R.string.dock_fab_expand
            )
            if (isExpanded) {
                // A generous band around the dock so "tap beside it collapses"
                // actually has an outside to tap (the dock itself is small).
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .pointerInput(Unit) { detectTapGestures { onExpandedChange(false) } },
                    )
                    Box(Modifier.padding(bottom = 8.dp)) { dock() }
                }
            } else {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    val scale by animateFloatAsState(
                        targetValue = if (pressed.value) 0.88f else 1f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                        label = "dockFabPress",
                    )
                    val ballModifier = when {
                        liquid != null -> Modifier.drawBackdrop(
                            backdrop = liquid.sampled,
                            shape = { Capsule() },
                            effects = {
                                if (tuning.vibrancy) vibrancy()
                                if (bottomBlur) blur(tuning.scaledBlur(8f.dp).toPx() * intensity)
                                lens(
                                    tuning.scaledRefractionHeight(24f.dp).toPx() * intensity,
                                    tuning.scaledRefractionAmount(24f.dp).toPx() * intensity,
                                    chromaticAberration = tuning.chromaticAberration,
                                )
                            },
                            highlight = { Highlight.Default.copy(alpha = tuning.borderAlpha) },
                            onDrawSurface = { drawRect(containerColor) },
                        )
                        blur != null -> Modifier.frostedGlass(
                            backdrop = blur,
                            shape = Capsule(),
                            tint = plainColor,
                            gradient = if (bottomBlur) ProgressiveBlur.Bottom else null,
                        )
                        else -> Modifier
                            .shadow(6f.dp, Capsule())
                            .clip(Capsule())
                            .background(plainColor)
                    }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                            .size(ballSize)
                            .semantics { contentDescription = ballLabel }
                            .then(ballGesture)
                            .clickable(
                                interactionSource = null,
                                indication = null,
                                role = Role.Button,
                            ) { onExpandedChange(true) }
                            .graphicsLayer {
                                scaleX = scale * squashNormal
                                scaleY = scale * squashTangent
                            }
                            .then(ballModifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = ballIcon,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceContainer,
                            modifier = Modifier.size(26f.dp),
                        )
                    }
                }
            }
        }
    }
}
