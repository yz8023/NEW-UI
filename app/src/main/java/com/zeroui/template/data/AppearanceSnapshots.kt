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
     * One snapshot payload: the per-STYLE configs plus the link relation
     * between them. [legacy] holds a pre-v2 snapshot (one bare config, saved
     * before per-style backups existed); it applies to the current style.
     */
    data class SnapshotPayload(
        val linked: Boolean,
        val configs: Map<String, AppSettings>,
        val legacy: AppSettings? = null,
    )

    /**
     * Saves the given config PER STYLE plus the link flag as a new snapshot;
     * [wallpaper] (nullable) is copied into a small thumbnail for the preview
     * card.
     */
    fun save(
        context: Context,
        configs: Map<String, AppSettings>,
        wallpaper: File?,
        linked: Boolean,
    ): String {
        val id = "snap${System.currentTimeMillis()}"
        val payload = JSONObject()
        payload.put("schemaVersion", 2)
        payload.put("linked", linked)
        val modes = JSONObject()
        configs.forEach { (slot, settings) ->
            modes.put(slot, SettingsCodec.encode(settings))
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
            // Pre-v2 snapshot: one bare encoded config for the current style.
            val legacy = runCatching { SettingsCodec.decode(raw) { _, _ -> } }.getOrNull()
            SnapshotPayload(true, emptyMap(), legacy)
        } else {
            val configs = StyleArchive.Slots.mapNotNull { slot ->
                val encoded = modes.optString(slot, "")
                if (encoded.isNotEmpty()) {
                    slot to runCatching { SettingsCodec.decode(encoded) { _, _ -> } }.getOrNull()
                } else {
                    null
                }
            }.toMap().filterValues { it != null }.mapValues { it.value!! }
            // v2.0 snapshots keyed by glass mode: re-slot each config by its
            // own style fields (the config carries uiStyle + glassMode).
            val bridged = configs.ifEmpty {
                GlassMode.entries.mapNotNull { mode ->
                    val encoded = modes.optString(mode.name, "")
                    if (encoded.isEmpty()) {
                        null
                    } else {
                        runCatching { SettingsCodec.decode(encoded) { _, _ -> } }.getOrNull()
                    }
                }.filterNotNull().associateBy { it.styleSlot() }
            }
            SnapshotPayload(payload.optBoolean("linked", true), bridged)
        }
    }.getOrDefault(SnapshotPayload(true, emptyMap()))

    /** Styles included in the snapshot, in display order. */
    fun themes(context: Context, id: String): List<String> =
        loadPayload(context, id).configs.keys
            .sortedBy { StyleArchive.Slots.indexOf(it).coerceAtLeast(999) }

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
