package com.zeroui.kit.glass

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Fullscreen floating ball with an ORBIT expansion (the second dock form).
 *
 * The ball floats anywhere on screen (not bound to the bottom bar). Drag it
 * freely; on release it snaps to the nearest edge with the "surface tension"
 * feel borrowed from BW16's island: an UNDERDAMPED position spring whose
 * overshoot past the edge is converted into a squash deformation (the ball
 * compresses along the edge normal down to 0.62 and bulges 1.1x along the
 * edge) instead of sliding off-screen.
 *
 * Tap the ball and the dock items ORBIT out around it: each item spirals from
 * behind the ball (0.18x) along the arc to its slot while spinning a full
 * turn (self-rotation) and growing to full size with a soft rebound. The
 * items fan away from the snapped edge; tap one to pick it, tap the ball or
 * anywhere else to collapse.
 *
 * Material chain identical to the bottom ball: liquid > blur > plain.
 */
@Composable
fun LiquidOrbitFab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    icons: List<ImageVector>,
    labels: List<String>,
    selectedIndex: () -> Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    liquid: LiquidBackdrop? = null,
    blur: BlurBackdrop? = null,
    ballSize: Dp = 56f.dp,
    intensity: Float = 1f,
) {
    val tuning = LocalDockGlassTuning.current
    val bottomBlur = LocalBottomBarBlur.current
    val containerColor = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f)
    val plainColor = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
    val primary = MiuixTheme.colorScheme.primary
    val scope = rememberCoroutineScope()

    // Ball CENTRE, absolute px inside this overlay. Saved for the session.
    var cx by rememberSaveable { mutableFloatStateOf(-1f) }
    var cy by rememberSaveable { mutableFloatStateOf(-1f) }
    var pressed by remember { mutableStateOf(false) }
    // BW16 edge-snap deformation: scale along the edge normal / tangent.
    var squashNormal by remember { mutableFloatStateOf(1f) }
    var squashTangent by remember { mutableFloatStateOf(1f) }
    var squashNormalIsX by remember { mutableStateOf(true) }
    // The settle spring's job. A previous settle MUST be cancelled when a new
    // drag starts, or the spring keeps writing cx/cy while the finger drags:
    // the ball fights the finger (unfollowable, heavy) and renders two
    // positions in alternating frames (the flicker/ghosting).
    val settleJob = remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    BoxWithConstraints(modifier, contentAlignment = Alignment.TopStart) {
        val density = LocalDensity.current
        val ballPx = with(density) { ballSize.toPx() }
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val half = ballPx / 2f
        val margin = with(density) { 12f.dp.toPx() }
        val topMargin = with(density) { 84f.dp.toPx() }
        val minX = margin + half
        val maxX = (w - margin - half).coerceAtLeast(minX)
        val minY = topMargin + half
        val maxY = (h - margin - half).coerceAtLeast(minY)

        // First composition: park the ball at bottom-centre.
        LaunchedEffect(w, h) {
            if (cx < 0f || cy < 0f) {
                cx = w / 2f
                cy = h - with(density) { 72f.dp.toPx() }
            }
            cx = cx.coerceIn(minX, maxX)
            cy = cy.coerceIn(minY, maxY)
        }

        fun clampBall() {
            cx = cx.coerceIn(minX, maxX)
            cy = cy.coerceIn(minY, maxY)
        }

        /** BW16 snap: underdamped spring to the nearest edge; the overshoot
         *  past the edge becomes squash instead of leaving the screen. */
        fun settle() {
            settleJob.value?.cancel()
            clampBall()
            val dLeft = cx - minX
            val dRight = maxX - cx
            val dTop = cy - minY
            val dBottom = maxY - cy
            val minD = minOf(dLeft, dRight, dTop, dBottom)
            val axisX = minD == dLeft || minD == dRight
            val rest = when {
                minD == dLeft -> minX
                minD == dRight -> maxX
                minD == dTop -> minY
                else -> maxY
            }
            squashNormalIsX = axisX
            val start = if (axisX) cx else cy
            val anim = Animatable(start)
            // Beyond the edge = below rest for left/top, above for right/bottom.
            val overshoot: (Float) -> Float =
                if (rest == minX || rest == minY) ({ v -> rest - v }) else ({ v -> v - rest })
            settleJob.value = scope.launch {
                anim.animateTo(rest, spring(dampingRatio = 0.78f, stiffness = 900f)) {
                    val v = value
                    val over = overshoot(v)
                    if (over > 0f) {
                        val pen = (over / ballPx).coerceAtMost(0.38f)
                        squashNormal = (1f - pen).coerceAtLeast(0.62f)
                        squashTangent = 1f + pen * 1.1f
                        if (axisX) cx = rest else cy = rest
                    } else {
                        squashNormal = 1f
                        squashTangent = 1f
                        if (axisX) cx = v else cy = v
                    }
                }
                squashNormal = 1f
                squashTangent = 1f
            }
        }

        val dragGesture = Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pressed = true
                var claimed = false
                var longFired = false
                val anchor = down.position
                val origin = Offset(cx, cy)
                val longJob = scope.launch {
                    delay(viewConfiguration.longPressTimeoutMillis)
                    longFired = true
                    onExpandedChange(true)
                }
                try {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (longFired) change.consume()
                        if (!change.pressed) break
                        if (!claimed && !longFired) {
                            val d = change.position - down.position
                            if (sqrt(d.x * d.x + d.y * d.y) >= viewConfiguration.touchSlop) {
                                longJob.cancel()
                                settleJob.value?.cancel()
                                claimed = true
                            }
                        }
                        if (claimed) {
                            val d = change.position - anchor
                            cx = origin.x + d.x
                            cy = origin.y + d.y
                            clampBall()
                            change.consume()
                        }
                    }
                    if (claimed) settle()
                } finally {
                    longJob.cancel()
                    pressed = false
                }
            }
        }

        val ballMaterial = when {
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

        AnimatedContent(
            targetState = expanded,
            transitionSpec = {
                (scaleIn(initialScale = 0.6f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 375f)) + fadeIn()) togetherWith
                    (scaleOut(targetScale = 0.6f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 375f)) + fadeOut())
            },
            label = "orbitFab",
            modifier = Modifier.matchParentSize(),
        ) { isExpanded ->
            if (isExpanded) {
                Box(Modifier.matchParentSize()) {
                    // Fullscreen tap-catcher UNDER the items: a tap anywhere
                    // outside collapses. Items come after it, so they win.
                    Box(
                        Modifier
                            .matchParentSize()
                            .pointerInput(Unit) { detectTapGestures { onExpandedChange(false) } },
                    )
                    val selected = selectedIndex().coerceIn(0, (icons.size - 1).coerceAtLeast(0))
                    // SLOTS ON AN ARC WRAPPING THE BALL (a real orbit): ~150°
                    // centred on the direction away from the nearest edge.
                    // Slots are RANKED BY HEIGHT so item 0 is the topmost —
                    // the orbit reads top -> bottom like the bar reads
                    // left -> right.
                    val radius = with(density) { 86f.dp.toPx() }
                    val itemPx = with(density) { 48f.dp.toPx() }
                    val n = icons.size
                    val dLeft = cx - minX
                    val dRight = maxX - cx
                    val dTop = cy - minY
                    val dBottom = maxY - cy
                    val inward = when {
                        dLeft <= dRight && dLeft <= dTop && dLeft <= dBottom -> 0f
                        dRight <= dTop && dRight <= dBottom -> Math.PI.toFloat()
                        dTop <= dBottom -> (Math.PI / 2).toFloat()
                        else -> (-Math.PI / 2).toFloat()
                    }
                    val spread = if (n > 1) (150.0 * Math.PI / 180.0).toFloat() else 0f
                    val rawAngles = (0 until n).map { i ->
                        val frac = if (n > 1) i.toFloat() / (n - 1) else 0.5f
                        inward + spread * (frac - 0.5f)
                    }
                    // rank r -> item index; rank 0 = highest slot.
                    val rankToItem = (0 until n).sortedBy { i -> cy + radius * sin(rawAngles[i]) }
                    val slotOfItem = IntArray(n)
                    rankToItem.forEachIndexed { rank, itemIdx -> slotOfItem[itemIdx] = rank }
                    icons.forEachIndexed { index, icon ->
                        val slotAngle = rawAngles[slotOfItem[index]]
                        val rank = slotOfItem[index]
                        // Top slot leaves first; the item ORBITS the ball from
                        // its far side along the arc (revolution) while
                        // spinning half a turn (self-rotation) and growing.
                        val progress = remember(index) { Animatable(0f) }
                        LaunchedEffect(index) {
                            delay((rank * 45L).coerceAtMost(180L))
                            progress.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 300f))
                        }
                        val p = progress.value
                        val ease = 1f - (1f - p) * (1f - p)
                        // Revolution: start BEHIND the ball (opposite of the
                        // slot, small radius) and ride the arc out to the
                        // slot at full radius.
                        val startAngle = slotAngle + Math.PI.toFloat()
                        val angle = startAngle + (slotAngle - startAngle) * ease
                        val r = radius * (0.25f + 0.75f * ease)
                        val bx = cx + r * cos(angle)
                        val by = cy + r * sin(angle)
                        val scale = (0.2f + 0.8f * ease).coerceAtLeast(0.05f)
                        val itemMaterial = when {
                            liquid != null -> Modifier.drawBackdrop(
                                backdrop = liquid.sampled,
                                shape = { Capsule() },
                                effects = {
                                    if (tuning.vibrancy) vibrancy()
                                    lens(
                                        tuning.scaledRefractionHeight(14f.dp).toPx() * intensity,
                                        tuning.scaledRefractionAmount(14f.dp).toPx() * intensity,
                                    )
                                },
                                highlight = { Highlight.Default.copy(alpha = tuning.borderAlpha) },
                                onDrawSurface = { drawRect(containerColor) },
                            )
                            blur != null -> Modifier.frostedGlass(
                                backdrop = blur,
                                shape = Capsule(),
                                tint = plainColor,
                            )
                            else -> Modifier
                                .shadow(4f.dp, Capsule())
                                .clip(Capsule())
                                .background(plainColor)
                        }
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        bx.coerceIn(itemPx / 2f, w - itemPx / 2f).roundToInt() - (itemPx / 2f).roundToInt(),
                                        by.coerceIn(itemPx / 2f, h - itemPx / 2f).roundToInt() - (itemPx / 2f).roundToInt(),
                                    )
                                }
                                .size(48f.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    rotationZ = 180f * (1f - ease)
                                    alpha = p.coerceIn(0f, 1f)
                                }
                                .then(itemMaterial)
                                .then(
                                    if (index == selected) {
                                        Modifier.border(2.dp, primary, Capsule())
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable(
                                    interactionSource = null,
                                    indication = null,
                                    role = Role.Tab,
                                ) {
                                    onSelect(index)
                                    onExpandedChange(false)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = labels.getOrNull(index),
                                tint = if (index == selected) {
                                    primary
                                } else {
                                    MiuixTheme.colorScheme.onSurfaceContainer
                                },
                                modifier = Modifier.size(22f.dp),
                            )
                        }
                    }
                }
            }
        }

        // The ball itself, on top (items emerge from behind it).
        val current = selectedIndex().coerceIn(0, (icons.size - 1).coerceAtLeast(0))
        val ballLabel = stringResource(
            if (expanded) R.string.dock_fab_collapse else R.string.dock_fab_expand
        )
        Box(
            modifier = Modifier
                .offset { IntOffset((cx - half).roundToInt(), (cy - half).roundToInt()) }
                .size(ballSize)
                .semantics { contentDescription = ballLabel }
                .then(dragGesture)
                .clickable(
                    interactionSource = null,
                    indication = null,
                    role = Role.Button,
                ) { onExpandedChange(!expanded) }
                .graphicsLayer {
                    val sx = if (squashNormalIsX) squashNormal else squashTangent
                    val sy = if (squashNormalIsX) squashTangent else squashNormal
                    val press = if (pressed) 0.9f else 1f
                    scaleX = sx * press
                    scaleY = sy * press
                }
                .then(ballMaterial),
            contentAlignment = Alignment.Center,
        ) {
            icons.getOrNull(current)?.let { icon ->
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceContainer,
                    modifier = Modifier.size(26f.dp),
                )
            }
        }
    }
}
