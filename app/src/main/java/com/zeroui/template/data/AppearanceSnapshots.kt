package com.zeroui.template.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.zeroui.kit.theme.GlassMode
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONObject

/**
 * Appearance snapshots: full parameter backups of the current look. A
 * snapshot stores the encoded settings plus a wallpaper thumbnail, so the
 * gallery can show a preview ("what you get") before reusing it.
 */
object AppearanceSnapshots {

    private const val DIR = "appearance_snapshots"
    private const val MAX = 12

    /** One saved appearance; [id] names the JSON and its thumbnail. */
    data class Snapshot(val id: String, val time: Long)

    private fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    /** All snapshots, newest first. */
    fun all(context: Context): List<Snapshot> =
        dir(context).listFiles { file -> file.extension == "json" }
            ?.map { Snapshot(it.nameWithoutExtension, it.lastModified()) }
            ?.sortedByDescending { it.time }
            ?: emptyList()

    /**
     * Saves one config PER THEME (glass mode) as a new snapshot; [wallpaper]
     * (nullable) is copied into a small thumbnail for the preview card.
     */
    fun save(context: Context, configs: Map<GlassMode, AppSettings>, wallpaper: File?): String {
        val id = "snap${System.currentTimeMillis()}"
        val payload = JSONObject()
        configs.forEach { (mode, settings) ->
            payload.put(mode.name, SettingsCodec.encode(settings))
        }
        File(dir(context), "$id.json").writeText(payload.toString())
        if (wallpaper != null && wallpaper.exists()) {
            runCatching {
                val bitmap = HomeBackground.decode(wallpaper, 360) ?: return@runCatching
                File(dir(context), "$id.png").outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 88, out)
                }
                bitmap.recycle()
            }
        }
        all(context).drop(MAX).forEach { delete(context, it.id) }
        return id
    }

    /** Decodes the per-theme configs of [id]; empty when unreadable. */
    fun loadConfigs(context: Context, id: String): Map<GlassMode, AppSettings> = runCatching {
        val file = File(dir(context), "$id.json")
        if (!file.exists()) return@runCatching emptyMap()
        val payload = JSONObject(file.readText())
        GlassMode.entries.mapNotNull { mode ->
            val raw = payload.optString(mode.name, "")
            if (raw.isEmpty()) {
                null
            } else {
                mode to runCatching { SettingsCodec.decode(raw) { _, _ -> } }.getOrNull()
            }
        }.toMap().filterValues { it != null }.mapValues { it.value!! }
    }.getOrDefault(emptyMap())

    /** Theme labels included in the snapshot, e.g. ["Liquid","Off"]. */
    fun themes(context: Context, id: String): List<GlassMode> = loadConfigs(context, id).keys.toList()

    /** Thumbnail file of [id]; null when the snapshot has no wallpaper. */
    fun thumb(context: Context, id: String): File? =
        File(dir(context), "$id.png").takeIf { it.exists() }

    fun delete(context: Context, id: String) {
        File(dir(context), "$id.json").delete()
        File(dir(context), "$id.png").delete()
    }

    /** Label shown on the preview card, e.g. "06-07 14:22". */
    fun label(time: Long): String =
        SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(time))
}
