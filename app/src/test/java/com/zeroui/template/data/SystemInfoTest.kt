package com.zeroui.template.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemInfoTest {

    @Test
    fun findSuPathsKeepsOnlyExisting() {
        val existing = setOf("/system/xbin/su", "/sbin/su")
        val found = findSuPaths(SuSearchPaths) { it in existing }
        assertEquals(listOf("/system/xbin/su", "/sbin/su"), found)
        assertTrue(found.all { it in SuSearchPaths })
    }

    @Test
    fun findSuPathsEmptyWhenNothingExists() {
        assertEquals(emptyList<String>(), findSuPaths(SuSearchPaths) { false })
    }

    @Test
    fun rootStatusFromSuOrManager() {
        assertTrue(rootStatus(listOf("/system/bin/su"), null))
        assertTrue(rootStatus(emptyList(), "Magisk"))
        assertFalse(rootStatus(emptyList(), null))
    }

    @Test
    fun classifyXposedPrefersManagerThenBridge() {
        assertEquals("LSPosed", classifyXposed(listOf("LSPosed"), bridgeActive = true))
        assertEquals("LSPosed", classifyXposed(listOf("LSPosed"), bridgeActive = false))
        assertEquals("Xposed", classifyXposed(emptyList(), bridgeActive = true))
        assertNull(classifyXposed(emptyList(), bridgeActive = false))
    }

    @Test
    fun xposedBridgeProbeIsSafeWithoutXposed() {
        // Plain JVM tests never have the Xposed API injected.
        assertFalse(isXposedBridgePresent())
    }

    @Test
    fun managerRegistriesAreUniqueAndNamed() {
        assertEquals(RootManagers.map { it.first }.distinct(), RootManagers.map { it.first })
        assertEquals(XposedManagers.map { it.first }.distinct(), XposedManagers.map { it.first })
        assertTrue(RootManagers.all { it.second.isNotBlank() })
        assertTrue(XposedManagers.all { it.second.isNotBlank() })
    }

    @Test
    fun parseMagiskVersionHandlesFormats() {
        assertEquals("28.1", parseMagiskVersion("28.1:28100"))
        assertEquals("28.1", parseMagiskVersion("MAGISK:28.1"))
        assertEquals("29.0", parseMagiskVersion("29.0"))
        assertNull(parseMagiskVersion(null))
        assertNull(parseMagiskVersion(""))
        assertNull(parseMagiskVersion("MAGISK"))
    }

    @Test
    fun classifyManagerProbeRecognizesTargets() {
        assertEquals("KernelSU", classifyManagerProbe("KSU"))
        assertEquals("APatch", classifyManagerProbe("APATCH"))
        assertNull(classifyManagerProbe(null))
        assertNull(classifyManagerProbe(""))
        assertNull(classifyManagerProbe("something else"))
    }

    @Test
    fun suSearchPathsCoverCommonLocations() {
        assertTrue("/system/bin/su" in SuSearchPaths)
        assertTrue("/system/xbin/su" in SuSearchPaths)
        assertTrue(SuSearchPaths.distinct() == SuSearchPaths)
    }

    @Test
    fun registryHasTemplateSections() {
        val keys = SystemInfoRegistry.providers.map { provider ->
            // Providers need a Context; verify the registry wiring only.
            provider.javaClass.simpleName
        }
        assertTrue(keys.contains("DeviceSectionProvider"))
        assertTrue(keys.contains("SecuritySectionProvider"))
        assertTrue(keys.contains("RootSectionProvider"))
        assertTrue(keys.contains("XposedSectionProvider"))
    }
}
