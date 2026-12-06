package com.zeroui.template.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.zeroui.kit.components.SettingIconStyle
import com.zeroui.kit.navigation.PredictiveBackMode
import com.zeroui.kit.theme.GlassMode
import com.zeroui.kit.theme.MotionMode
import com.zeroui.kit.theme.UiStyle
import com.zeroui.template.data.AppSettings
import com.zeroui.template.data.StyleArchive
import com.zeroui.template.data.AppearanceCode
import com.zeroui.kit.theme.PaletteStyle

/** Read and write access to [AppSettings] for the settings pages. */
@Stable
class AppController(
    private val settingsState: State<AppSettings>,
    private val backgroundSeedState: IntState,
    private val update: ((AppSettings) -> AppSettings) -> Unit,
    private val reset: () -> Unit,
    private val context: android.content.Context? = null,
) {
    val settings: AppSettings get() = settingsState.value
    val backgroundSeed: Int get() = backgroundSeedState.intValue

    val themeMode: ThemeMode get() = settings.themeMode
    val glassMode: GlassMode get() = settings.glassMode
    val glassIntensity: Int get() = settings.glassIntensity
    val glassBlurRadiusDp: Float get() = settings.glassBlurRadiusDp
    val glassRefractionHeightDp: Float get() = settings.glassRefractionHeightDp
    val glassRefractionAmountDp: Float get() = settings.glassRefractionAmountDp
    val glassTintAlpha: Float get() = settings.glassTintAlpha
    val glassBorderAlpha: Float get() = settings.glassBorderAlpha
    val glassVibrancy: Boolean get() = settings.glassVibrancy
    val glassChromatic: Boolean get() = settings.glassChromatic
    val glassPrimaryMix: Float get() = settings.glassPrimaryMix
    val pressFeedbackScale: Float get() = settings.pressFeedbackScale
    val shakeFeedback: Boolean get() = settings.shakeFeedback
    val reboundDamping: Int get() = settings.reboundDamping
    val wallpaperSource: WallpaperSource get() = settings.wallpaperSource
    val wallpaperUrl: String get() = settings.wallpaperUrl
    val wallpaperCache: Boolean get() = settings.wallpaperCache
    val wallpaperRotate: Boolean get() = settings.wallpaperRotate
    val wallpaperRotateMinutes: Int get() = settings.wallpaperRotateMinutes
    val wallpaperUrlIndex: Int get() = settings.wallpaperUrlIndex
    val predictiveBackMode: PredictiveBackMode get() = settings.predictiveBack
    val iconStyle: SettingIconStyle get() = settings.iconStyle
    val monet: Boolean get() = settings.monet
    val monetKeyColor: Int get() = settings.monetKeyColor
    val monetPaletteStyle: PaletteStyle get() = settings.monetPaletteStyle
    val uiStyle: UiStyle get() = settings.uiStyle
    val homeBackground: String get() = settings.homeBackground
    val homeBackgroundDim: Int get() = settings.homeBackgroundDim
    val pureBlack: Boolean get() = settings.pureBlack
    val reduceMotionMode: MotionMode get() = settings.reduceMotion
    val extras: AppearanceExtras get() = settings.extras

    fun setThemeMode(value: ThemeMode) = update { it.copy(themeMode = value) }
    /**
     * Switches the glass theme with per-theme configs: the outgoing theme's
     * full customization is archived, the incoming theme restores ITS archived
     * config — three independent themes, no parameter bleed on switch.
     */
    fun setGlassMode(value: GlassMode) {
        val currentMode = settings.glassMode
        if (value == currentMode) return
        val ctx = context
        if (ctx == null) {
            update { it.copy(glassMode = value) }
            return
        }
        StyleArchive.store(ctx, currentMode, settings)
        val stored = StyleArchive.read(ctx, value)
        if (stored != null) {
            update { stored.copy(glassMode = value, welcomeCompleted = it.welcomeCompleted) }
        } else {
            update { it.copy(glassMode = value) }
        }
    }
    fun setGlassIntensity(value: Int) = update { it.copy(glassIntensity = value) }
    fun setGlassBlurRadiusDp(value: Float) = update { it.copy(glassBlurRadiusDp = value) }
    fun setGlassRefractionHeightDp(value: Float) = update { it.copy(glassRefractionHeightDp = value) }
    fun setGlassRefractionAmountDp(value: Float) = update { it.copy(glassRefractionAmountDp = value) }
    fun setGlassTintAlpha(value: Float) = update { it.copy(glassTintAlpha = value) }
    fun setGlassBorderAlpha(value: Float) = update { it.copy(glassBorderAlpha = value) }
    fun setGlassVibrancy(value: Boolean) = update { it.copy(glassVibrancy = value) }
    fun setGlassChromatic(value: Boolean) = update { it.copy(glassChromatic = value) }
    fun setGlassPrimaryMix(value: Float) = update { it.copy(glassPrimaryMix = value.coerceIn(0f, 0.5f)) }
    fun setPressFeedbackScale(value: Float) = update { it.copy(pressFeedbackScale = value.coerceIn(1f, 0.92f)) }
    fun setShakeFeedback(value: Boolean) = update { it.copy(shakeFeedback = value) }
    fun setReboundDamping(value: Int) = update { it.copy(reboundDamping = value) }
    fun setWallpaperSource(value: WallpaperSource) = update { it.copy(wallpaperSource = value) }
    fun setWallpaperUrl(value: String) = update { it.copy(wallpaperUrl = value) }
    fun setWallpaperCache(value: Boolean) = update { it.copy(wallpaperCache = value) }
    fun setWallpaperRotate(value: Boolean) = update { it.copy(wallpaperRotate = value) }
    fun setWallpaperRotateMinutes(value: Int) = update { it.copy(wallpaperRotateMinutes = value) }
    fun setWallpaperUrlIndex(value: Int) = update { it.copy(wallpaperUrlIndex = value) }
    fun setPredictiveBackMode(value: PredictiveBackMode) = update { it.copy(predictiveBack = value) }
    fun setIconStyle(value: SettingIconStyle) = update { it.copy(iconStyle = value) }
    fun setMonet(value: Boolean) = update { it.copy(monet = value) }
    fun setMonetKeyColor(value: Int) = update { it.copy(monetKeyColor = value) }
    fun setMonetPaletteStyle(value: PaletteStyle) = update { it.copy(monetPaletteStyle = value) }
    fun setUiStyle(value: UiStyle) = update { it.copy(uiStyle = value) }
    fun setHomeBackground(value: String) = update { it.copy(homeBackground = value) }
    fun setHomeBackgroundDim(value: Int) = update { it.copy(homeBackgroundDim = value) }
    fun setPureBlack(value: Boolean) = update { it.copy(pureBlack = value) }
    fun setReduceMotionMode(value: MotionMode) = update { it.copy(reduceMotion = value) }
    fun setExtras(value: AppearanceExtras) = update { it.copy(extras = value) }

    /** Restores a saved appearance wholesale; onboarding state stays. */
    fun restoreSnapshot(value: AppSettings) =
        update { current -> value.copy(welcomeCompleted = current.welcomeCompleted) }
    fun updateDockTuning(transform: (DockGlassTuning) -> DockGlassTuning) =
        update { it.copy(extras = it.extras.copy(dockTuning = transform(it.extras.dockTuning))) }
    fun setLanguage(value: Int) = update { it.copy(language = value) }
    fun setCrashLog(value: Boolean) = update { it.copy(crashLog = value) }
    fun setAutoCheckUpdate(value: Boolean) = update { it.copy(autoCheckUpdate = value) }
    fun setLastUpdateCheck(value: Long) = update { it.copy(lastUpdateCheck = value) }
    fun setNavLayout(order: String, hidden: String) = update { it.copy(navOrder = order, navHidden = hidden) }
    fun setHomeLayout(order: String, hidden: String) = update { it.copy(homeOrder = order, homeHidden = hidden) }
    fun setHomeInfoSections(value: String) = update { it.copy(homeInfoSections = value) }
    fun setLogExportDir(value: String) = update { it.copy(logExportDir = value) }
    fun replayWelcome() = update { it.copy(welcomeCompleted = false) }

    /** Restores the default appearance. */
    fun resetAppearance() = reset()

    /** Applies the appearance code in [text]; returns false when there is none. */
    fun importAppearance(text: String): Boolean {
        val next = AppearanceCode.apply(settings, text) ?: return false
        update { next }
        return true
    }
}

/** Reads one value from the settings; the caller recomposes when that value changes. */
@Composable
fun <T> AppController.observe(selector: (AppSettings) -> T): T =
    remember(this) { derivedStateOf { selector(settings) } }.value

/** Settings access for the current composition. */
val LocalAppController = staticCompositionLocalOf<AppController> {
    error("AppController is not provided")
}
