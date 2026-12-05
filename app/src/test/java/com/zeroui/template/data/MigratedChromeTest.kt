package com.zeroui.template.data

import com.zeroui.kit.theme.CardMaterial
import com.zeroui.kit.theme.GlassMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MigratedChromeTest {
    @Test
    fun legacyOpaqueChromeBecomesGlass() {
        val legacy = AppSettings(
            glassMode = GlassMode.Off,
            extras = com.zeroui.template.feature.settings.AppearanceExtras(
                topBarBlur = false,
                bgCards = CardMaterial.Solid,
            ),
        )
        val migrated = legacy.migratedChrome()
        assertEquals(GlassMode.Liquid, migrated.glassMode)
        assertTrue(migrated.extras.topBarBlur)
        assertEquals(CardMaterial.Liquid, migrated.extras.bgCards)
        assertTrue(migrated.chromeMigrated)
    }

    @Test
    fun migrationIsIdempotentAndKeepsChoices() {
        val already = AppSettings(
            glassMode = GlassMode.Frosted,
            extras = com.zeroui.template.feature.settings.AppearanceExtras(
                topBarBlur = false,
                bgCards = CardMaterial.Blur,
            ),
            chromeMigrated = true,
        )
        val again = already.migratedChrome()
        assertEquals(already, again)
        // A fresh install runs the pass once but keeps its new defaults.
        val fresh = AppSettings().migratedChrome()
        assertTrue(fresh.chromeMigrated)
        assertEquals(GlassMode.Liquid, fresh.glassMode)
        assertEquals(CardMaterial.Liquid, fresh.extras.bgCards)
    }
}
