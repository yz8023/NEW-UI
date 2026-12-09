package com.zeroui.template

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Box
import com.zeroui.kit.components.GlassDialogHost
import com.zeroui.kit.motion.LocalPressFeedbackScale
import com.zeroui.kit.motion.LocalShakeFeedback
import com.zeroui.kit.components.LocalGlassDialogHost
import com.zeroui.kit.components.HighRefreshRateEffect
import com.zeroui.kit.components.LocalCardAlpha
import com.zeroui.kit.components.LocalRefreshRatePreference
import com.zeroui.kit.glass.GlassTuning
import com.zeroui.kit.glass.LocalBottomBarBlur
import com.zeroui.kit.glass.LocalDockGlassTuning
import com.zeroui.kit.glass.LocalPageBackground
import com.zeroui.kit.glass.LocalShellBackground
import com.zeroui.kit.glass.ShellGlassHost
import com.zeroui.kit.glass.isLiquidGlassSupported
import com.zeroui.kit.theme.GlassMode
import com.zeroui.kit.glass.LocalCardMaterial
import com.zeroui.kit.theme.ZeroTheme
import com.zeroui.template.data.HomeBackground
import com.zeroui.template.feature.home.rememberPageBackground
import com.zeroui.template.data.LocaleHelper
import com.zeroui.template.data.toThemeSettings
import com.zeroui.template.feature.settings.BackgroundScope
import com.zeroui.template.feature.settings.AppController
import com.zeroui.template.feature.settings.LocalAppController
import com.zeroui.template.feature.settings.LocalAppearanceExtras
import com.zeroui.template.feature.settings.LocalMonetEnabled
import com.zeroui.template.feature.settings.languageOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Single activity host. */
class MainActivity : ComponentActivity() {
    // The locale has to be in place before the activity loads any resource, and this
    // is the earliest hook there is. Compose is not running yet, hence languageOf.
    override fun attachBaseContext(newBase: Context) {
        // API 33+: the system per-app locale is the single source of truth —
        // it can also be changed from system settings, which the stored
        // preference cannot see. Mirror it into the preference (so the
        // settings UI agrees) and let the system locale through untouched.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val manager = newBase.getSystemService(LocaleManager::class.java)
            val system = manager?.applicationLocales
            if (system != null && !system.isEmpty) {
                val index = when (system[0].language) {
                    "zh" -> 1; "en" -> 2; "ru" -> 3; else -> 0
                }
                val repository = (newBase.applicationContext as ZeroApp).container.settings
                if (index != repository.settings.value.language) {
                    repository.update { it.copy(language = index) }
                }
                super.attachBaseContext(newBase)
                return
            }
        }
        super.attachBaseContext(LocaleHelper.wrap(newBase, languageOf(newBase)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as ZeroApp).container.settings
        setContent {
            val settingsState = repository.settings.collectAsStateWithLifecycle()
            val settings = settingsState.value
            val backgroundSeed = remember { mutableIntStateOf(0) }
            // Decodes the image, so it stays off the main thread; the theme starts on seed 0
            // and switches once the value arrives.
            LaunchedEffect(settings.homeBackground) {
                backgroundSeed.intValue = withContext(Dispatchers.IO) {
                    HomeBackground.cachedSeed(this@MainActivity, settings.homeBackground)
                }
            }
            HighRefreshRateEffect(settings.extras.refreshRate)
            val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
            val controller = remember(repository) {
                AppController(
                    settingsState = settingsState,
                    backgroundSeedState = backgroundSeed,
                    update = repository::update,
                    reset = repository::resetAppearance,
                    context = appContext,
                )
            }
            ZeroTheme(settings.toThemeSettings(backgroundSeed.intValue)) {
                CompositionLocalProvider(
                    LocalAppController provides controller,
                    LocalAppearanceExtras provides settings.extras,
                    LocalMonetEnabled provides settings.monet,
                    LocalRefreshRatePreference provides settings.extras.refreshRate,
                ) {
                    // One background sampling layer for the whole app: cards,
                    // toggles and pages all refract the same shell (see
                    // ShellGlassHost), instead of only the dock getting glass.
                    val pageBackground = rememberPageBackground()
                        ?.takeIf { settings.extras.bgScope == BackgroundScope.All }
                    CompositionLocalProvider(
                        // Root scope: every page and every top bar reads the same
                        // wallpaper, so a pushed page covers the entry below it
                        // instead of showing through a transparent scaffold.
                        LocalPageBackground provides pageBackground,
                        LocalShellBackground provides (pageBackground != null),
                        LocalCardAlpha provides settings.extras.bgCardAlpha / 100f,
                        LocalBottomBarBlur provides settings.extras.bottomBarBlur,
                        LocalCardMaterial provides settings.extras.bgCards,
                        LocalDockGlassTuning provides GlassTuning(
                            blurRadiusDp = settings.extras.dockTuning.blurRadiusDp,
                            refractionHeightDp = settings.extras.dockTuning.refractionHeightDp,
                            refractionAmountDp = settings.extras.dockTuning.refractionAmountDp,
                            tintAlpha = settings.extras.dockTuning.tintAlpha,
                            borderAlpha = settings.extras.dockTuning.borderAlpha,
                            vibrancy = settings.extras.dockTuning.vibrancy,
                            chromaticAberration = settings.extras.dockTuning.chromaticAberration,
                            primaryMix = settings.glassPrimaryMix,
                        ).clamped(),
                        LocalPressFeedbackScale provides settings.pressFeedbackScale,
                        LocalShakeFeedback provides settings.shakeFeedback,
                    ) {
                        val glassDialogHost = remember { GlassDialogHost() }
                        ShellGlassHost(
                            page = pageBackground,
                            liquidEnabled = settings.glassMode == GlassMode.Liquid &&
                                isLiquidGlassSupported(),
                            frostedEnabled = settings.glassMode == GlassMode.Frosted,
                        ) {
                            // Same-window overlay root: glass dialogs and bottom
                            // sheets must live in THIS window or their backdrop
                            // sampling degrades to a tint.
                            CompositionLocalProvider(LocalGlassDialogHost provides glassDialogHost) {
                                Box {
                                    AppRoot(
                                        welcomeCompleted = settings.welcomeCompleted,
                                        pageTransition = settings.extras.pageTransition,
                                    )
                                    glassDialogHost.items.forEach { it() }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
