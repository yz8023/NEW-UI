package com.zeroui.template.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Downloads a wallpaper image over HTTPS with a20MB cap, decodes it with a
 * downsample so the result never exceeds2560px on the long edge, and imports
 * it into the local history through [HomeBackground].
 */
object NetworkWallpaper {

    private const val ConnectTimeout =12000
    private const val ReadTimeout =20000
    private const val MaxBytes =20 *1024 *1024
    private const val MaxDimension =2560

    /** Splits a multiline URL list into valid https URLs. */
    fun urls(raw: String): List<String> =
        raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filter { isHttpUrl(it) }
            .toList()

    private fun isHttpUrl(value: String): Boolean = try {
        URL(value).protocol.equals("https", ignoreCase = true)
    } catch (_: Throwable) {
        false
    }

    /** Downloads [url] into the local wallpaper history; keeps [keep] name. */
    suspend fun import(context: Context, url: String, keep: String): String? =
        withContext(Dispatchers.IO) {
            val file = File(context.cacheDir, "wallpaper_download.tmp")
            try {
                download(URL(url.trim()), file)
                HomeBackground.importWallpaper(context, file, keep)
            } finally {
                file.delete()
            }
        }

    /** Downloads and decodes [url] into a downsampled bitmap. */
    suspend fun fetchBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
        val file = File.createTempFile("wallpaper_mem_", ".tmp")
        try {
            download(URL(url.trim()), file)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            check(bounds.outWidth >0 && bounds.outHeight >0) { "not an image" }
            var sample =1
            while (bounds.outWidth / sample > MaxDimension || bounds.outHeight / sample > MaxDimension) {
                sample *=2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.path, options)
                ?: error("decode failed")
        } finally {
            file.delete()
        }
    }

    /** Streams [url] into [target]; https only, capped at [MaxBytes]. */
    private fun download(url: URL, target: File) {
        require(url.protocol.equals("https", ignoreCase = true)) { "only https is supported" }
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = ConnectTimeout
            connection.readTimeout = ReadTimeout
            connection.instanceFollowRedirects = true
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "image/*")
            connection.setRequestProperty("User-Agent", "ZeroUI-Wallpaper/1.0")
            connection.connect()
            val code = connection.responseCode
            require(code in 200..299) { "HTTP $code" }
            val declared = connection.contentLengthLong
            require(declared <=0 || declared <= MaxBytes) { "image over20MB" }
            connection.getInputStream().use { input ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(16384)
                    var total =0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <0) break
                        total += read
                        require(total <= MaxBytes) { "image over20MB" }
                        output.write(buffer,0,read)
                    }
                    require(total >0) { "empty response" }
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
