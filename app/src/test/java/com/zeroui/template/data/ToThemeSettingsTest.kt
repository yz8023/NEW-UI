package com.zeroui.template.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** The glass detail knobs live in AppSettings; they only reach the UI through
 *  toThemeSettings, so a dropped line there silently freezes every slider. */
class ToThemeSettingsTest {
    @Test
    fun glassDetailKnobsReachTheTheme() {
        val settings = AppSettings(
            glassBlurRadiusDp = 12f,
            glassRefractionHeightDp = 20f,
            glassRefractionAmountDp = 30f,
            glassTintAlpha = 0.5f,
            glassBorderAlpha = 0.25f,
            glassVibrancy = false,
            glassChromatic = false,
            reboundDamping = 80,
        ).toThemeSettings(backgroundSeed = 0)

        assertEquals(12f, settings.glassBlurRadiusDp, 0f)
        assertEquals(20f, settings.glassRefractionHeightDp, 0f)
        assertEquals(30f, settings.glassRefractionAmountDp, 0f)
        assertEquals(0.5f, settings.glassTintAlpha, 0f)
        assertEquals(0.25f, settings.glassBorderAlpha, 0f)
        assertEquals(false, settings.glassVibrancy)
        assertEquals(false, settings.glassChromatic)
        assertEquals(80, settings.reboundDamping)
    }

    @Test
    fun defaultsSurviveTheMapping() {
        val settings = AppSettings().toThemeSettings(backgroundSeed = 0)

        assertEquals(8f, settings.glassBlurRadiusDp, 0f)
        assertEquals(16f, settings.glassRefractionHeightDp, 0f)
        assertEquals(24f, settings.glassRefractionAmountDp, 0f)
        assertEquals(0.35f, settings.glassTintAlpha, 0f)
        assertEquals(1f, settings.glassBorderAlpha, 0f)
        assertEquals(true, settings.glassVibrancy)
        assertEquals(true, settings.glassChromatic)
        assertEquals(50, settings.reboundDamping)
    }
}
