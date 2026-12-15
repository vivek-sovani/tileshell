package com.tileshell.feature.start

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * The pictures behind a backup: live photos, wallpaper slideshow photos and an imported photo wallpaper are
 * private files whose paths a backup stores, so on a new install they were gone and the restored tiles were
 * blank. The export now carries the pictures themselves (base64 JPEG, keyed by the uri they were stored under)
 * and a restore writes them back as new files and maps the uris to them.
 */
object BackupPhotos {

    // The folder names MediaImport keeps these in.
    const val LIVE_PHOTOS = "livephotos"
    const val SLIDESHOW = "wallpaper_slideshow"
    const val WALLPAPER = "wallpaper"

    /** Most pictures one backup carries (a file this size stays a few tens of MB at most). */
    private const val MAX_FILES = 60

    /** A picture up to this size is embedded as it is (keeps its orientation data); a bigger one is re-encoded smaller. */
    private const val KEEP_AS_IS_BYTES = 1_500_000

    /** uri to base64 JPEG for each of [uris] whose file is there. Blocking: call off the main thread. */
    fun encode(context: Context, uris: List<String>): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (uri in uris.distinct().take(MAX_FILES)) {
            val file = fileOf(uri)?.takeIf { it.isFile } ?: continue
            val bytes = runCatching {
                val raw = file.readBytes()
                if (raw.size <= KEEP_AS_IS_BYTES) raw else reencode(context, uri) ?: raw
            }.getOrNull() ?: continue
            out[uri] = Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
        return out
    }

    /**
     * The uris to use after a restore: a picture still on this phone keeps its uri, one in [files] is written
     * to [dir] and gets its new uri, and one that is in neither is dropped (a tile with no pictures shows its
     * plain face; a path to nothing showed blank). Blocking: call off the main thread.
     */
    fun restore(context: Context, dir: String, prefix: String, uris: List<String>, files: Map<String, String>): List<String> {
        val target = File(context.filesDir, dir).also { it.mkdirs() }
        val now = System.currentTimeMillis()
        return uris.mapIndexedNotNull { i, uri ->
            if (MediaImport.exists(uri)) return@mapIndexedNotNull uri
            val data = files[uri] ?: return@mapIndexedNotNull null
            runCatching {
                val dest = File(target, "${prefix}_${now}_$i.jpg")
                dest.writeBytes(Base64.decode(data, Base64.DEFAULT))
                Uri.fromFile(dest).toString()
            }.getOrNull()
        }
    }

    private fun fileOf(uri: String): File? = runCatching { Uri.parse(uri).path?.let { File(it) } }.getOrNull()

    private fun reencode(context: Context, uri: String): ByteArray? {
        val bitmap = decodeWallpaper(context, uri)?.asAndroidBitmap() ?: return null
        return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
    }
}
