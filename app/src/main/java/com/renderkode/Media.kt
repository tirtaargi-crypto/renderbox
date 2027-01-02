package com.renderkode

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.File

/** Gambar, GIF, dan video: dibungkus halaman yang bisa lompat ke waktu mana pun. */
object Media {
  private val VIDEO = setOf("mp4", "webm", "mov", "mkv", "m4v", "3gp")
  val ALL = VIDEO + setOf("png", "jpg", "jpeg", "webp", "bmp", "gif")

  fun page(c: Context, uri: Uri, ext: String): String {
    val dir = Project.dir(c).apply { deleteRecursively(); mkdirs() }
    val file = File(dir, "media.$ext")
    c.contentResolver.openInputStream(uri)!!.use { a -> file.outputStream().use { a.copyTo(it) } }
    val kind = if (ext in VIDEO) "video" else if (ext == "gif") "gif" else "image"
    if (kind == "video" && hasAudio(file)) file.copyTo(File(dir, "audio.m4a"))
    File(dir, "media.json").writeText("""{"kind":"$kind","file":"media.$ext"}""")
    File(dir, "index.html").writeText(c.assets.open("media.html").bufferedReader().use { it.readText() }
      .replace("__KIND__", kind).replace("__FILE__", "media.$ext"))
    return "$BASE/work/index.html"
  }

  private fun hasAudio(f: File) = runCatching {
    val x = MediaExtractor()
    try {
      x.setDataSource(f.path)
      (0 until x.trackCount).any { x.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/") }
    } finally { x.release() }
  }.getOrDefault(false)
}
