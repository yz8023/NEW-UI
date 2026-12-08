package com.zeroui.kit.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import com.zeroui.kit.theme.LocalIsDark
import com.zeroui.kit.theme.isMaterial
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * App-wide glass shell: draws the background (wallpaper, aurora decoration or
 * plain surface) into a single sampling layer and provides it through
 * [LocalCardGlass], so every card, toggle, slider and page in the app refracts
 * the same backdrop — the way the reference template does it, instead of a
 * dock-only material.
 *
 * @param page Wallpaper image for the background layer; null draws the aurora
 *   decoration so the glass always has something to bend.
 * @param liquidEnabled Liquid Glass style is active.
 * @param frostedEnabled Frosted style is active.
 */
@Composable
fun ShellGlassHost(
    page: PageBackground?,
    liquidEnabled: Boolean,
    frostedEnabled: Boolean,
    content: @Composable () -> Unit,
) {
    val base = if (isMaterial()) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MiuixTheme.colorScheme.background
    }
    val dark = LocalIsDark.current
    val liquidActive = liquidEnabled && isLiquidGlassSupported()
    val frostedActive = !liquidActive && frostedEnabled && shaderUsable()
    val aurora = page == null && (liquidEnabled || frostedEnabled)
    val phase = if (aurora) rememberAuroraPhase() else 0f

    // The glass style is resolved BEFORE content composes and content() has
    // exactly ONE call site: a style switch must not move content into another
    // composition slot, or the whole navigation state (back stack, tabs,
    // scroll) resets to the root page on every style change.
    val needsBlurLayer = frostedActive || page != null
    val blurLayer = if (needsBlurLayer) rememberLayerBackdrop() else null
    val glass = when {
        liquidActive -> rememberLiquidBackdrop()?.let { CardGlass(liquid = it) }
        needsBlurLayer && blurLayer != null ->
            remember(blurLayer) { BlurBackdrop(blurLayer) }.let { CardGlass(blur = it) }
        else -> null
    }

    Box(Modifier.fillMaxSize().background(base)) {
        if (glass != null || page != null) {
            val liquidBackdrop = glass?.liquid
            val blurBackdrop = glass?.blur
            val sample: Modifier = when {
                liquidBackdrop != null ->
                    Modifier.matchParentSize().graphicsLayer().liquidSource(liquidBackdrop)
                blurBackdrop != null ->
                    Modifier.matchParentSize().graphicsLayer().blurSource(blurBackdrop)
                else -> Modifier.matchParentSize()
            }
            Box(
                sample.drawBehind {
                    drawRect(base)
                    page?.let { drawPageBackground(it, base) }
                    if (aurora) drawAurora(phase, dark)
                },
            )
        }
        CompositionLocalProvider(LocalCardGlass provides glass) {
            content()
        }
    }
}
