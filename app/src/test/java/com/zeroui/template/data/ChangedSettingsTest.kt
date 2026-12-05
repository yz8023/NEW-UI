package com.zeroui.template.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangedSettingsTest {
    @Test
    fun noChangesYieldsNothing() {
        val settings = AppSettings()
        assertTrue(changedSettings(settings, settings).isEmpty())
    }

    @Test
    fun changedFieldsAreNamed() {
        val old = AppSettings()
        val new = old.copy(glassIntensity = 7, homeInfoSections = "device,root")
        val changed = changedSettings(old, new)
        assertEquals(2, changed.size)
        assertTrue(changed.any { it.startsWith("glassIntensity:") })
        assertTrue(changed.any { it.startsWith("homeInfoSections:") })
        assertTrue(changed.any { it.contains("device,root") })
    }

    @Test
    fun logExportDirIsTracked() {
        val old = AppSettings()
        val new = old.copy(logExportDir = "/sdcard/ZeroUI-Logs")
        val changed = changedSettings(old, new)
        assertEquals(1, changed.size)
        assertTrue(changed.single().startsWith("logExportDir:"))
    }
}
