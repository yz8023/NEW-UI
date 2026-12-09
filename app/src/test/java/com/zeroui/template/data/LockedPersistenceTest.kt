package com.zeroui.template.data

import com.zeroui.template.feature.settings.AppearanceExtras
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The locked-centre switch was reported reverting after re-entering the page:
 *  prove the value survives the whole persistence path (codec round-trip and
 *  repository reload from storage). */
class LockedPersistenceTest {

    private class MemStorage : SettingsStorage {
        var raw: String? = null
        override fun read(): String? = raw
        override fun write(value: String) { raw = value }
        override fun backup(value: String) {}
    }

    @Test
    fun codecRoundTripKeepsDockFabLocked() {
        val settings = AppSettings(extras = AppearanceExtras(dockFab = true, dockFabOrbit = false, dockFabLocked = true))
        val restored = SettingsCodec.decode(SettingsCodec.encode(settings))
        assertTrue("dockFabLocked lost in codec round-trip", restored.extras.dockFabLocked)
        assertTrue(restored.extras.dockFab)
        assertEquals(false, restored.extras.dockFabOrbit)
    }

    @Test
    fun repositoryReloadKeepsDockFabLocked() {
        val storage = MemStorage()
        val repo = SettingsRepository(storage)
        repo.update { it.copy(extras = it.extras.copy(dockFab = true, dockFabLocked = true)) }
        assertEquals(true, repo.settings.value.extras.dockFabLocked)
        // A fresh repository = process restart reading the same storage.
        val reopened = SettingsRepository(storage)
        assertTrue("dockFabLocked lost across repository reload", reopened.settings.value.extras.dockFabLocked)
    }
}
