package com.zeroui.template.data

import com.zeroui.kit.theme.GlassMode
import com.zeroui.kit.theme.UiStyle
import org.junit.Assert.assertEquals
import org.junit.Test

/** The style-slot model: which archive a config belongs to. */
class StyleSlotTest {

    private fun settings(glassMode: GlassMode, uiStyle: UiStyle) = AppSettings(
        glassMode = glassMode,
        uiStyle = uiStyle,
    )

    @Test
    fun `liquid glass mode owns the liquid slot regardless of ui style`() {
        assertEquals(
            StyleArchive.SlotLiquid,
            settings(GlassMode.Liquid, UiStyle.Miuix).styleSlot(),
        )
        assertEquals(
            StyleArchive.SlotLiquid,
            settings(GlassMode.Liquid, UiStyle.Material).styleSlot(),
        )
    }

    @Test
    fun `frosted glass mode owns the frosted slot`() {
        assertEquals(
            StyleArchive.SlotFrosted,
            settings(GlassMode.Frosted, UiStyle.Miuix).styleSlot(),
        )
    }

    @Test
    fun `glass off maps to the interface style`() {
        assertEquals(
            StyleArchive.SlotMaterial,
            settings(GlassMode.Off, UiStyle.Material).styleSlot(),
        )
        assertEquals(
            StyleArchive.SlotMiuix,
            settings(GlassMode.Off, UiStyle.Miuix).styleSlot(),
        )
    }
}
