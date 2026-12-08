package com.zeroui.kit.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.zeroui.kit.theme.LocalIsDark
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.zeroui.kit.motion.LocalMotionDamping
import com.zeroui.kit.motion.reboundDampingRatio

internal val LocalLiquidBottomTabScale = staticCompositionLocalOf { { 1f } }

val LocalLiquidBottomTabActive = staticCompositionLocalOf { false }

@Composable
fun LiquidBottomTabs(
    selectedTabIndex: () -> Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: LiquidBackdrop,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    barHeight: Dp = 64.dp,

    activeColor: Color = Color.Unspecified,
    intensity: Float = 1f,
    content: @Composable RowScope.() -> Unit
) {
    val isLight = !LocalIsDark.current
    val containerColor = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f)
    val innerHeight = barHeight - 8f.dp

    val tabsBackdrop = rememberLayerBackdrop()

    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val animationScope = rememberCoroutineScope()
    // The dock reads its own tuning (LocalDockGlassTuning) so the bottom bar
    // can be tuned independently from every other glass component.
    val tuning = LocalDockGlassTuning.current
    val bottomBlur = LocalBottomBarBlur.current
    val damping = LocalMotionDamping.current

    val currentOnTabSelected by rememberUpdatedState(onTabSelected)
    var currentIndex by remember(selectedTabIndex) { mutableIntStateOf(selectedTabIndex()) }

    // Measured inside BoxWithConstraints; the ancestor gesture reads these.
    val tabWidthState = remember { mutableStateOf(1f) }
    val barWidthState = remember { mutableStateOf(1f) }

    // The pill's position in tab units, written SYNCHRONOUSLY by the ancestor
    // gesture (a plain state, not an Animatable: restricted pointer scopes
    // cannot run suspending snaps, and an async snap gets cancelled by the
    // next spring update — the pill snapped back to its old slot instead of
    // following the finger). Settled by a spring job when a drag or an
    // external selection finishes.
    var pillValue by remember(selectedTabIndex) {
        mutableFloatStateOf(selectedTabIndex().toFloat())
    }
    val settleJob = remember { mutableStateOf<Job?>(null) }

    fun settlePill(targetIndex: Int) {
        currentIndex = targetIndex
        settleJob.value?.cancel()
        settleJob.value = animationScope.launch {
            val animation = Animatable(pillValue)
            animation.animateTo(
                targetIndex.toFloat(),
                spring(reboundDampingRatio(1f, damping), 300f, 0.01f),
            ) { pillValue = animation.value }
        }
    }

    // Scale/press feedback only; the pill VALUE is driven by pillValue above.
    val dampedDragAnimation = remember(animationScope, tabsCount, damping) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedTabIndex().toFloat(),
            valueRange = 0f..(tabsCount - 1).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 78f / 56f,
            onDragStarted = {},
            onDragStopped = {},
            onDrag = { _, _ -> },
            damping = damping,
        )
    }


    // Drag from ANYWHERE on the bar. Attached to the OUTERMOST container
    // (ancestor of every child) and listening on the INITIAL pass: parent-first
    // tunneling guarantees it sees and owns the pointer BEFORE tab clickables
    // and the pill's own drag. A horizontal-slop claim SNAPS the pill to the
    // finger and follows it 1:1 (Initial-pass consumption cancels child drags).
    // A vertical movement first is released untouched so page scrolls keep
    // working; plain taps stay unconsumed so tab clicks keep working.
    val barDragGesture = Modifier.pointerInput(dampedDragAnimation, tabsCount) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var pointerId = down.id
            var claimed = false
            var vertical = false
            var anchorValue = 0f
            var anchorX = 0f
            val slop = viewConfiguration.touchSlop
            try {
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    if (!change.pressed) break
                    val dxTotal = change.position.x - down.position.x
                    val dyTotal = change.position.y - down.position.y
                    if (!claimed && !vertical) {
                        if (abs(dxTotal) >= slop && abs(dxTotal) > abs(dyTotal)) {
                            claimed = true
                            anchorX = change.position.x
                            with(dampedDragAnimation) {
                                onDragStarted(change.position)
                                press()
                            }
                            // TELEPORT the pill to the finger, then follow 1:1.
                            settleJob.value?.cancel()
                            val fingerX = if (isLtr) anchorX
                                else barWidthState.value - anchorX
                            val fraction = (fingerX / barWidthState.value).coerceIn(0f, 1f)
                            anchorValue = fraction * (tabsCount - 1)
                            pillValue = anchorValue
                        } else if (abs(dyTotal) >= slop && abs(dyTotal) >= abs(dxTotal)) {
                            vertical = true
                        }
                    }
                    if (claimed) {
                        val dx = change.position.x - anchorX
                        pillValue = (anchorValue + dx / tabWidthState.value * if (isLtr) 1f else -1f)
                            .coerceIn(0f, (tabsCount - 1).toFloat())
                        // Passing over a slot counts as a hit: the tab under
                        // the finger switches LIVE while scrubbing across the
                        // bar, not only when the finger lifts.
                        val nearest = pillValue.roundToInt().coerceIn(0, tabsCount - 1)
                        if (nearest != currentIndex) currentIndex = nearest
                        change.consume()
                    }
                    pointerId = change.id
                }
                if (claimed) {
                    settlePill(pillValue.roundToInt().coerceIn(0, tabsCount - 1))
                    with(dampedDragAnimation) { release() }
                } else if (!vertical) {
                    // Plain tap ANYWHERE: the pill jumps straight to the
                    // finger's focus (nearest slot) instead of sliding.
                    val fingerX = if (isLtr) down.position.x
                        else barWidthState.value - down.position.x
                    val index = ((fingerX / barWidthState.value).coerceIn(0f, 1f) * (tabsCount - 1))
                        .roundToInt().coerceIn(0, tabsCount - 1)
                    if (index != currentIndex) {
                        settleJob.value?.cancel()
                        pillValue = index.toFloat()
                        currentIndex = index
                    }
                }
            } catch (e: CancellationException) {
                if (claimed) {
                    settlePill(pillValue.roundToInt().coerceIn(0, tabsCount - 1))
                    with(dampedDragAnimation) { release() }
                }
                throw e
            }
        }
    }
    LaunchedEffect(selectedTabIndex) {
        snapshotFlow { selectedTabIndex() }.collectLatest { index ->
            if (index != currentIndex) {
                currentIndex = index
                settlePill(index)
            }
        }
    }
    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { currentIndex }.drop(1).collectLatest { index ->
            currentOnTabSelected(index)
        }
    }

    BoxWithConstraints(modifier.then(barDragGesture), contentAlignment = Alignment.CenterStart) {
        val density = LocalDensity.current
        val tabWidth = with(density) { (constraints.maxWidth.toFloat() - 8f.dp.toPx()) / tabsCount }
        SideEffect {
            tabWidthState.value = tabWidth
            barWidthState.value = constraints.maxWidth.toFloat()
        }

        val interactiveHighlight = remember(animationScope, dampedDragAnimation, damping) {
            InteractiveHighlight(
                animationScope = animationScope,
                damping = damping,
                position = { size, _ ->
                    Offset(
                        if (isLtr) (pillValue + 0.5f) * tabWidth
                        else size.width - (pillValue + 0.5f) * tabWidth,
                        size.height / 2f
                    )
                }
            )
        }

        Row(
            Modifier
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
                    layerBlock = {
                        val scale = lerp(
                            1f,
                            1f + 16f.dp.toPx() / size.width,
                            dampedDragAnimation.pressProgress
                        )
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = { drawRect(containerColor) }
                )
                .then(interactiveHighlight.modifier)
                .height(barHeight)
                .fillMaxWidth()
                .padding(4f.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val rowScope = this
            CompositionLocalProvider(LocalLiquidBottomTabActive provides false) {
                with(rowScope) { content() }
            }
        }

        CompositionLocalProvider(
            LocalLiquidBottomTabScale provides {
                lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
            },
            LocalLiquidBottomTabActive provides true
        ) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .drawBackdrop(
                        backdrop = backdrop.sampled,
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            if (tuning.vibrancy) vibrancy()
                            if (bottomBlur) blur(tuning.scaledBlur(8f.dp).toPx() * intensity)
                            lens(
                                tuning.scaledRefractionHeight(24f.dp).toPx() * progress * intensity,
                                tuning.scaledRefractionAmount(24f.dp).toPx() * progress * intensity,
                                chromaticAberration = tuning.chromaticAberration,
                            )
                        },
                        highlight = { Highlight.Default.copy(alpha = dampedDragAnimation.pressProgress * tuning.borderAlpha) },
                        onDrawSurface = { drawRect(containerColor) }
                    )
                    .then(interactiveHighlight.modifier)
                    .height(innerHeight)
                    .fillMaxWidth()
                    .padding(horizontal = 4f.dp)
                    .then(
                        if (activeColor.isSpecified) {
                            Modifier.graphicsLayer(colorFilter = ColorFilter.tint(activeColor))
                        } else {
                            Modifier
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }

        Box(
            Modifier
                .padding(horizontal = 4f.dp)
                .graphicsLayer {
                    translationX =
                        if (isLtr) pillValue * tabWidth
                        else size.width - (pillValue + 1f) * tabWidth
                }
                .then(interactiveHighlight.gestureModifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop.sampled, tabsBackdrop),
                    shape = { Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        lens(
                            tuning.scaledRefractionHeight(10f.dp).toPx() * progress * intensity,
                            tuning.scaledRefractionAmount(14f.dp).toPx() * progress * intensity,
                            chromaticAberration = tuning.chromaticAberration
                        )
                    },
                    highlight = { Highlight.Default.copy(alpha = dampedDragAnimation.pressProgress * tuning.borderAlpha) },
                    shadow = { Shadow(alpha = dampedDragAnimation.pressProgress) },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(radius = 8f.dp * progress, alpha = progress)
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).coerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).coerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(
                            if (isLight) Color.Black.copy(0.1f) else Color.White.copy(0.1f),
                            alpha = 1f - progress
                        )
                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                    }
                )
                .height(innerHeight)
                .fillMaxWidth(1f / tabsCount)
        )
    }
}

@Composable
fun RowScope.LiquidBottomTab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = LocalLiquidBottomTabScale.current
    Column(
        modifier
            .clip(Capsule())
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            },
        verticalArrangement = Arrangement.spacedBy(2f.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}
