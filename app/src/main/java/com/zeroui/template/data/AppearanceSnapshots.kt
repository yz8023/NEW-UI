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
     * One snapshot payload: the three theme configs plus the link relation
     * between them. [legacy] holds a pre-v2 snapshot (one bare config, saved
     * before per-theme backups existed); it applies to the current theme.
     */
    data class SnapshotPayload(
        val linked: Boolean,
        val configs: Map<GlassMode, AppSettings>,
        val legacy: AppSettings? = null,
    )

    /**
     * Saves the given config PER THEME plus the theme-link flag as a new
     * snapshot; [wallpaper] (nullable) is copied into a small thumbnail for
     * the preview card.
     */
    fun save(
        context: Context,
        configs: Map<GlassMode, AppSettings>,
        wallpaper: File?,
        linked: Boolean,
    ): String {
        val id = "snap${System.currentTimeMillis()}"
        val payload = JSONObject()
        payload.put("schemaVersion", 2)
        payload.put("linked", linked)
        val modes = JSONObject()
        configs.forEach { (mode, settings) ->
            modes.put(mode.name, SettingsCodec.encode(settings))
        }
        payload.put("modes", modes)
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

    /** Decodes the payload of [id]; empty configs with a null legacy = unreadable. */
    fun loadPayload(context: Context, id: String): SnapshotPayload = runCatching {
        val file = File(dir(context), "$id.json")
        if (!file.exists()) return@runCatching SnapshotPayload(true, emptyMap())
        val raw = file.readText()
        val payload = JSONObject(raw)
        val modes = payload.optJSONObject("modes")
        if (modes == null) {
            // Pre-v2 snapshot: one bare encoded config for the current theme.
            val legacy = runCatching { SettingsCodec.decode(raw) { _, _ -> } }.getOrNull()
            SnapshotPayload(true, emptyMap(), legacy)
        } else {
            val configs = GlassMode.entries.mapNotNull { mode ->
                val encoded = modes.optString(mode.name, "")
                if (encoded.isEmpty()) {
                    null
                } else {
                    mode to runCatching { SettingsCodec.decode(encoded) { _, _ -> } }.getOrNull()
                }
            }.toMap().filterValues { it != null }.mapValues { it.value!! }
            SnapshotPayload(payload.optBoolean("linked", true), configs)
        }
    }.getOrDefault(SnapshotPayload(true, emptyMap()))

    /** Themes included in the snapshot, e.g. [Liquid, Off]. */
    fun themes(context: Context, id: String): List<GlassMode> = loadPayload(context, id).configs.keys.toList()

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
