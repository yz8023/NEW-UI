package com.zeroui.template.properties

import com.zeroui.template.data.NetworkWallpaper
import com.zeroui.template.data.OpLog
import com.zeroui.template.data.GithubReleaseChecker
import com.zeroui.template.data.styleSlot
import com.zeroui.kit.theme.GlassMode
import com.zeroui.kit.theme.UiStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class IngressPropertiesTest {

    /**
     * P4 | version comparison is IRREFLEXIVE and garbage-tolerant.
     * Source bug: R36/R37 — the shipped APK carried versionName 2.15 while the
     * release notes claimed 2.16; update nudging must never loop on equal or
     * malformed versions.
     * Invariant: for any version-ish string v, isNewer(v, v) == false, and no
     * corpus input throws.
     */
    @Test
    fun p4_isNewerIrreflexiveAndTotal() {
        val corpus = listOf("", "v", "2.26", "2.26.0", "2.26.0.0", "10.0.0-beta", "abc", "2.a.3", "-1.-1", "0", "9999999999.1")
        for (v in corpus) {
            assertFalse("irreflexivity violated for '$v'", GithubReleaseChecker.isNewer(v, v))
            GithubReleaseChecker.isNewer(v, "2.26") // must not throw
            GithubReleaseChecker.isNewer("2.26", v)
        }
    }

    /**
     * P5 | comparison respects segment order.
     * Source bug: same incident as P4 (update prompt correctness).
     * Invariant: for generated adjacent versions a<b, isNewer(a,b) && !isNewer(b,a).
     */
    @Test
    fun p5_isNewerOrdersSegments() {
        val rnd = Random(5)
        repeat(100) {
            val a = listOf(rnd.nextInt(0, 50), rnd.nextInt(0, 50), rnd.nextInt(0, 50))
            val b = a.toMutableList().also { it[2] = it[2] + 1 }
            val sa = a.joinToString(".").let { if (rnd.nextBoolean()) "v$it" else it }
            val sb = b.joinToString(".")
            assertTrue(GithubReleaseChecker.isNewer(sb, sa))
            assertFalse(GithubReleaseChecker.isNewer(sa, sb))
        }
    }

    /**
     * P6 | wallpaper URL ingress is https-ONLY.
     * Source bug: R39 — share APIs returned http image URLs that flowed into
     * downloads under a global cleartext allow. Invariant: for any multiline
     * input, urls(t) returns only https URLs, and only ones present in t.
     */
    @Test
    fun p6_wallpaperUrlsAreHttpsOnly() {
        val rnd = Random(11)
        repeat(200) {
            val lines = List(rnd.nextInt(0, 8)) {
                listOf(
                    "https://cdn.example.com/i.jpg", "http://cdn.example.com/i.jpg",
                    "ftp://x/y", "file:///sd/a.png", "https://", "not a url",
                    "  https:// spaced.png  ", "HTTPS://UPPER.PNG",
                ).random(rnd)
            }
            val picked = NetworkWallpaper.urls(lines.joinToString("\n"))
            // The security invariant is "no cleartext ingress": the URL
            // protocol must be https (case-insensitive per java.net.URL).
            assertTrue(picked.all { it.startsWith("https://", ignoreCase = true) })
            assertTrue(picked.all { lines.any { l -> l.trim() == it } })
        }
    }

    /**
     * P7 | the op log ring is BOUNDED and keeps the newest entry.
     * Source bug: log growth would have ballooned storage on repro sessions.
     * Invariant: after n arbitrary records (n >> cap), snapshot().size <= 300
     * and the last recorded line is present.
     */
    @Test
    fun p7_opLogRingBounded() {
        OpLog.clear()
        val rnd = Random(13)
        var last = ""
        repeat(1200) {
            last = "op-${rnd.nextInt(1000)}"
            OpLog.record(last)
        }
        val snap = OpLog.snapshot()
        assertTrue(snap.size <= 300)
        // Lines are timestamp-prefixed; the NEWEST entry is the tail.
        assertTrue(snap.last().endsWith(last))
    }

    /**
     * P8 | style slots cover the ENTIRE config domain deterministically.
     * Source bug: the three-theme architecture (R21+) routes per-style writes
     * through styleSlot; a config falling through every branch would archive
     * into the wrong slot and bleed styles.
     * Invariant: for every GlassMode × UiStyle combination, styleSlot() yields
     * one of the four slots, twice.
     */
    @Test
    fun p8_styleSlotTotalOverDomain() {
        for (g in GlassMode.entries) for (u in UiStyle.entries) {
            val s = AppSettingsForSlot(g, u)
            val slot = s.styleSlot()
            assertTrue(slot in listOf("liquid", "frosted", "material", "miuix"))
            assertEquals(slot, s.styleSlot())
        }
    }

    private fun AppSettingsForSlot(g: GlassMode, u: UiStyle) =
        com.zeroui.template.data.AppSettings(glassMode = g, uiStyle = u)
}
