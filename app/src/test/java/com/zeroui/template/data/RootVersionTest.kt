package com.zeroui.template.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Manager variants and version formatting for the root section. */
class RootVersionTest {

    @Test
    fun tidyVersionDropsToolNamePrefix() {
        assertEquals("3.0.0-r1 (uapi: 6)", tidyVersion("ksud 3.0.0-r1 (uapi: 6)"))
        assertEquals("3.0.0-r1", tidyVersion("vksud 3.0.0-r1"))
        assertEquals("28.1", tidyVersion("28.1"))
        assertEquals("41185", tidyVersion("  41185  "))
        assertNull(tidyVersion(null))
        assertNull(tidyVersion(""))
        assertNull(tidyVersion("   "))
        assertEquals("ksud", tidyVersion("ksud"))
    }

    @Test
    fun solutionFromMapsManagerFamilies() {
        assertEquals("SukiSU", solutionFrom("SukiSU Nova"))
        assertEquals("SukiSU", solutionFrom("SukiSU Ultra"))
        assertEquals("KazeSU", solutionFrom("KazeSU"))
        assertEquals("YukiSU", solutionFrom("YukiSU"))
        assertEquals("Magisk", solutionFrom("Magisk (HuskyDG)"))
        assertEquals("Magisk", solutionFrom("Kitsune Magisk"))
        assertEquals("KernelSU", solutionFrom("KernelSU"))
        assertEquals("KernelSU", solutionFrom("KernelSU Next"))
        assertEquals("APatch", solutionFrom("APatch"))
        assertEquals("SuperSU", solutionFrom("SuperSU"))
        assertNull(solutionFrom(null))
    }

    @Test
    fun rootManagersCoverCommonVariants() {
        val packages = RootManagers.map { it.first }
        assertTrue("com.sukisu.nova" in packages)
        assertTrue("com.sukisu.ultra" in packages)
        assertTrue("com.sukisu.ultra.pr" in packages)
        assertTrue("com.kazesu.manager" in packages)
        assertTrue("org.rouyashiki.yukisu" in packages)
        assertTrue("io.github.jordan231111.magisk" in packages)
        assertTrue("com.rifsxd.ksunext" in packages)
        assertTrue("me.bmax.apatch" in packages)
    }
}
