package com.zeroui.template.data

import android.content.Context
import com.zeroui.kit.theme.GlassMode

/**
 * Per-theme configuration archive. The three glass themes (liquid / frosted /
 * off) each keep their OWN customization: switching themes swaps the whole
 * stored config instead of resetting parameters to a shared baseline.
 */
object StyleArchive {

    private const val FileName = "style_archive"

    private fun prefs(context: Context) =
        context.getSharedPreferences(FileName, Context.MODE_PRIVATE)

    /** Stores [settings] as the config of [mode]. */
    fun store(context: Context, mode: GlassMode, settings: AppSettings) {
        prefs(context).edit()
            .putString(mode.name, SettingsCodec.encode(settings))
            .apply()
    }

    /** The archived config of [mode]; null when that theme was never customized. */
    fun read(context: Context, mode: GlassMode): AppSettings? =
        prefs(context).getString(mode.name, null)?.let { raw ->
            runCatching { SettingsCodec.decode(raw) { _, _ -> } }.getOrNull()
        }

    /** Config to save for [mode]: its archive, or the current one as fallback. */
    fun configFor(context: Context, mode: GlassMode, current: AppSettings): AppSettings =
        if (mode == current.glassMode) current else read(context, mode) ?: current

    /** Applies [settings] as the config of [mode]; activates it when current. */
    fun apply(context: Context, mode: GlassMode, settings: AppSettings, current: GlassMode, restore: (AppSettings) -> Unit) {
        store(context, mode, settings)
        if (mode == current) restore(settings.copy(glassMode = mode))
    }
}
