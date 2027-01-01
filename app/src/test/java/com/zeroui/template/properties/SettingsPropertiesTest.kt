package com.zeroui.template.properties

import com.zeroui.template.data.AppSettings
import com.zeroui.template.data.SettingsCodec
import com.zeroui.template.data.SettingsRepository
import com.zeroui.template.data.migratedChrome
import com.zeroui.template.feature.settings.AppearanceExtras
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/*
 * Property tests generalizing the fixed-bug regression suite. Each property
 * states an invariant over an INPUT SPACE, not single examples, and names the
 * incident it pins down. Every property would FAIL on the pre-fix version
 * (mechanism noted per property).
 */

private class MemStorage : com.zeroui.template.data.SettingsStorage {
    var raw: String? = null
    override fun read(): String? = raw
    override fun write(value: String) { raw = value }
    override fun backup(value: String) {}
}

/** Generator: exercises every scalar axis of AppSettings (never reflective). */
private fun arbitrarySettings(rnd: Random): AppSettings {
    val extras = AppearanceExtras(
        dockFab = rnd.nextBoolean(),
        dockFabOrbit = rnd.nextBoolean(),
        dockFabLocked = rnd.nextBoolean(),
        uiScale = rnd.nextInt(60, 190),
        topBarBlur = rnd.nextBoolean(),
        bottomBarBlur = rnd.nextBoolean(),
        haptics = rnd.nextBoolean(),
    )
    return AppSettings(
        themeMode = com.zeroui.template.feature.settings.ThemeMode.entries[rnd.nextInt(3)],
        uiStyle = com.zeroui.kit.theme.UiStyle.entries[rnd.nextInt(com.zeroui.kit.theme.UiStyle.entries.size)],
        monet = rnd.nextBoolean(),
        monetGlobalDye = rnd.nextBoolean(),
        colorSpec = rnd.nextInt(3),
        glassMode = com.zeroui.kit.theme.GlassMode.entries[rnd.nextInt(com.zeroui.kit.theme.GlassMode.entries.size)],
        glassIntensity = rnd.nextInt(0, 101),
        language = rnd.nextInt(4),
        textureStrength = rnd.nextInt(101),
        extras = extras,
    )
}

class SettingsPropertiesTest {

    /**
     * P1 | codec round-trip identity.
     * Source bug: R45 lock-revert investigation — persistence was proven with
     * one instance; this property generalizes it to the whole input space.
     * Invariant: for every serializable settings value x, decode(encode(x)) == x.
     */
    @Test
    fun p1_codecRoundTripIsIdentity() {
        val rnd = Random(20261210)
        repeat(200) {
            val x = arbitrarySettings(rnd)
            assertEquals(x, SettingsCodec.decode(SettingsCodec.encode(x)))
        }
    }

    /**
     * P2 | decode is TOTAL: no input string escapes as an exception.
     * Source bug: settings-corruption path (backup + defaults). Pre-mechanism
     * code threw on corrupt storage and the app lost every setting.
     * Invariant: for any string s, decode(s) never throws.
     */
    @Test
    fun p2_decodeNeverThrows() {
        val corpus = mutableListOf(
            "", " ", "null", "{", "{\"schemaVersion\":1}", "{schemaVersion:1}",
            "{\"schemaVersion\":99,\"future_field\":true}", "﻿{\"schemaVersion\":1}",
            "[1,2,3]", "x".repeat(100_000), "{\"extras\":{\"dockFabLocked\":\"yes\"}}",
        )
        val rnd = Random(7)
        val chars = ('a'..'z').toList() + ('0'..'9').toList() + "{}\",:[]".toList()
        repeat(500) { corpus.add(List(rnd.nextInt(0, 40)) { chars.random(rnd) }.joinToString("")) }
        for (s in corpus) SettingsCodec.decode(s) // must not throw; corrupt -> defaults
    }

    /**
     * P3 | migrations are IDEMPOTENT.
     * Source bug: the uiScale-100→95 and chrome migration shipped as one-time
     * passes; running them twice must be a no-op or user choices would drift
     * on every launch.
     * Invariant: for all x, migratedChrome(migratedChrome(x)) == migratedChrome(x).
     */
    @Test
    fun p3_migrationsAreIdempotent() {
        val rnd = Random(42)
        repeat(100) {
            val x = arbitrarySettings(rnd)
            val once = x.migratedChrome()
            assertEquals(once, once.migratedChrome())
        }
    }

    /**
     * P9 | updateExtras COMPOSES — no stale-snapshot overwrite.
     * Source bug: R46. 19 UI callbacks captured `controller.extras` at
     * composition time and wrote `setExtras(snapshot.copy(...))`, so a later
     * write resurrected the captured snapshot and silently reverted switches
     * the user had flipped (the reported "开关打开后自动关闭"). The property:
     * ANY sequence of field updates through updateExtras keeps every earlier
     * field. On pre-R46 code this test FAILS: the second write below would
     * reset uiScale to its page-entry value.
     * Regression gate: tools/check asserts zero `setExtras(extras.copy(`.
     */
    @Test
    fun p9_sequentialUpdateExtrasCompose() {
        val storage = MemStorage()
        val repo = SettingsRepository(storage)
        val state = androidx.compose.runtime.mutableStateOf(repo.settings.value)
        val seed = androidx.compose.runtime.mutableIntStateOf(0)
        // context = null routes edit() straight to update() (linked mode);
        // exactly the path the real UI takes with styles linked (default).
        val controller = com.zeroui.template.feature.settings.AppController(
            settingsState = state,
            backgroundSeedState = seed,
            update = { transform ->
                repo.update(transform)
                state.value = repo.settings.value
            },
            reset = { repo.resetAppearance() },
        )
        val rnd = Random(9)
        repeat(50) {
            repo.update { AppSettings() }
            state.value = repo.settings.value
            val a = rnd.nextInt(60, 190)
            val lockIt = rnd.nextBoolean()
            controller.updateExtras { it.copy(uiScale = a) }
            state.value = repo.settings.value
            controller.updateExtras { it.copy(dockFabLocked = lockIt) }
            state.value = repo.settings.value
            assertEquals(a, repo.settings.value.extras.uiScale)
            assertEquals(lockIt, repo.settings.value.extras.dockFabLocked)
        }
    }
}
