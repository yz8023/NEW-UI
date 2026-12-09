package com.zeroui.template.data

import androidx.test.core.app.ApplicationProvider
import com.zeroui.template.feature.settings.AppearanceExtras
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The user toggles with styles UNLINKED (the shipped default flow of the
 * three-theme setup): the write goes through the edit path, which archives
 * into StyleArchive with a real Context. Prove the value survives a full
 * reload from the same storage afterwards.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LockedStyleArchiveTest {

    @Test
    fun unlinkedEditSurvivesArchiveAndReload() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val storage = SharedPreferencesSettingsStorage(context)
        storage.write(SettingsCodec.encode(AppSettings().migratedChrome().migratedScale()))
        val repo = SettingsRepository(storage)

        // Simulate the switch handler exactly: setExtras(extras.copy(locked=true)).
        repo.update { it.copy(extras = it.extras.copy(dockFab = true, dockFabOrbit = false, dockFabLocked = true)) }
        assertTrue(repo.settings.value.extras.dockFabLocked)

        // The unlinked edit additionally archives the CURRENT slot.
        val slot = repo.settings.value.styleSlot()
        StyleArchive.store(context, slot, repo.settings.value)

        // Fresh repository + fresh archive read = app restart / page re-entry.
        val reopened = SettingsRepository(storage)
        assertTrue("locked lost after reload", reopened.settings.value.extras.dockFabLocked)
        val archived = StyleArchive.read(context, slot)
        assertTrue("locked lost in style archive", archived?.extras?.dockFabLocked == true)
    }
}
