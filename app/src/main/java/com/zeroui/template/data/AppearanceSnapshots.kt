package com.zeroui.template.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
     * Saves [settings] as a new snapshot; [wallpaper] (nullable) is copied
     * into a small thumbnail for the preview card.
     */
    fun save(context: Context, settings: AppSettings, wallpaper: File?): String {
        val id = "snap${System.currentTimeMillis()}"
        File(dir(context), "$id.json").writeText(SettingsCodec.encode(settings))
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

    /** Decodes the stored settings of [id]; null when unreadable. */
    fun load(context: Context, id: String): AppSettings? = runCatching {
        val file = File(dir(context), "$id.json")
        if (!file.exists()) return@runCatching null
        SettingsCodec.decode(file.readText()) { _, _ -> }
    }.getOrNull()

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
