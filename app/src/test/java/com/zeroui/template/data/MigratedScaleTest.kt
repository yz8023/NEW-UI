package com.zeroui.template.data

import com.zeroui.template.feature.settings.AppearanceExtras
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MigratedScaleTest {
    @Test
    fun storedHundredMigratesToNewDefault() {
        val legacy = AppSettings(
            extras = AppearanceExtras(uiScale = 100),
        )
        val migrated = legacy.migratedScale()
        assertEquals(95, migrated.extras.uiScale)
        assertTrue(migrated.scaleMigrated)
    }

    @Test
    fun migrationIsIdempotentAndKeepsChoices() {
        val already = AppSettings(
            extras = AppearanceExtras(uiScale = 110),
            scaleMigrated = true,
        )
        assertEquals(already, already.migratedScale())

        // A fresh install runs the pass once but keeps the new default.
        val fresh = AppSettings().migratedScale()
        assertTrue(fresh.scaleMigrated)
        assertEquals(95, fresh.extras.uiScale)
    }
}
