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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.shapes.Capsule
import com.zeroui.kit.components.Icon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Floating-button dock style: the glass dock collapses into a small glass
 * ball that parks at the bottom edge.
 *
 * - Drag: the ball follows the finger 1:1 (synchronous state writes, the same
 *   pattern that fixed the dock pill) in every direction; on release it
 *   springs to the nearest parking spot — centre or either edge.
 * - Tap: expands into the full glass dock ([LiquidBottomTabs]).
 * - Long press: expands immediately; the rest of that gesture is swallowed so
 *   it does not toggle straight back.
 * - Expanded: tapping any tab selects it and collapses the dock; tapping
 *   anywhere beside the capsule also collapses it.
 *
 * The ball position survives recomposition (session-scoped saveable).
 */
@Composable
fun LiquidDockFab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    backdrop: LiquidBackdrop,
    selectedTabIndex: () -> Int,
    onTabSelected: (Int) -> Unit,
    tabsCount: Int,
    ballIcon: ImageVector,
    capsuleWidth: Dp,
    modifier: Modifier = Modifier,
    barHeight: Dp = 56f.dp,
    intensity: Float = 1f,
    content: @Composable RowScope.() -> Unit,
) {
    val tuning = LocalDockGlassTuning.current
    val bottomBlur = LocalBottomBarBlur.current
    val containerColor = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f)
    val animationScope = rememberCoroutineScope()

    // Ball offset from its resting centre, in px. Written SYNCHRONOUSLY by the
    // drag: a plain state, not an Animatable — async snaps lose the race
    // against the next animation update (the dock pill lesson).
    var offsetX by rememberSaveable { mutableFloatStateOf(0f) }
    var offsetY by rememberSaveable { mutableFloatStateOf(0f) }
    val pressed = remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val density = LocalDensity.current
        val ballPx = with(density) { barHeight.toPx() }
        val marginPx = with(density) { 12f.dp.toPx() }
        val maxX = ((constraints.maxWidth - ballPx) / 2f - marginPx).coerceAtLeast(0f)
        val maxY = with(density) { 64f.dp.toPx() }

        fun settle() {
            animationScope.launch {
                val targetX = when {
                    offsetX <= -maxX * 0.34f -> -maxX
                    offsetX >= maxX * 0.34f -> maxX
                    else -> 0f
                }
                val animation = Animatable(Offset(offsetX, offsetY), Offset.VectorConverter)
                animation.animateTo(
                    Offset(targetX, 0f),
                    spring(dampingRatio = 0.78f, stiffness = 320f),
                ) { offsetX = animation.value.x; offsetY = animation.value.y }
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
                            val next = origin + (change.position - anchor)
                            offsetX = next.x.coerceIn(-maxX, maxX)
                            offsetY = next.y.coerceIn(-maxY, 0f)
                            change.consume()
                        }
                    }
                    if (claimed) settle()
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
            if (isExpanded) {
                Box(Modifier.fillMaxWidth()) {
                    // Tap anywhere beside the capsule collapses the dock.
                    Box(
                        Modifier
                            .matchParentSize()
                            .pointerInput(Unit) { detectTapGestures { onExpandedChange(false) } },
                    )
                    LiquidBottomTabs(
                        selectedTabIndex = selectedTabIndex,
                        onTabSelected = onTabSelected,
                        backdrop = backdrop,
                        tabsCount = tabsCount,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(capsuleWidth),
                        barHeight = barHeight,
                        intensity = intensity,
                        content = content,
                    )
                }
            } else {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    val scale by animateFloatAsState(
                        targetValue = if (pressed.value) 0.88f else 1f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                        label = "dockFabPress",
                    )
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                            .size(barHeight)
                            .then(ballGesture)
                            .clickable(
                                interactionSource = null,
                                indication = null,
                                role = Role.Button,
                            ) { onExpandedChange(true) }
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .drawBackdrop(
                                backdrop = backdrop.sampled,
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
                            ),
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
