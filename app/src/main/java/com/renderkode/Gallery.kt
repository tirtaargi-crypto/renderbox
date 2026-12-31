package com.renderkode

import android.app.Activity
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File

/** Hasil render disimpan sementara; baru keluar dari app lewat Ekspor. */
object Gallery {
  var last: File? = null

  private fun folder(c: android.content.Context) = File(c.filesDir, "history").apply { mkdirs() }
  fun history(c: android.content.Context) = folder(c).listFiles().orEmpty().sortedByDescending { it.name }

  fun saveAsync(act: Activity, prepare: () -> File, done: (String) -> Unit) {
    Thread {
      val msg = try {
        val video = prepare()
        var note = ""
        val file = try { Audio.apply(act, video) } catch (e: Exception) { note = " (tanpa audio: ${e.message})"; video }
        last = file.copyTo(File(folder(act), "render_${System.currentTimeMillis()}.mp4"))
        history(act).drop(20).forEach { it.delete() }
        "Siap diekspor$note"
      } catch (e: Exception) { "Gagal: ${e.message}" }
      act.runOnUiThread { done(msg) }
    }.start()
  }

  fun frame(file: File, ms: Int): Bitmap? {
    val m = MediaMetadataRetriever()
    return try {
      m.setDataSource(file.path)
      m.getFrameAtTime(ms * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
    } finally { m.release() }
  }

  fun export(act: Activity, target: Uri, thumbMs: Int?, progress: (Int) -> Unit): String = try {
    val file = last!!
    act.contentResolver.openOutputStream(target)!!.use { out ->
      if (thumbMs == null) file.inputStream().use { input ->
        val buf = ByteArray(262_144)
        var copied = 0L
        var shown = 0
        while (true) {
          val n = input.read(buf)
          if (n < 0) break
          out.write(buf, 0, n)
          copied += n
          val p = (copied * 100 / file.length()).toInt()
          if (p != shown) { shown = p; progress(p) }
        }
      }
      else frame(file, thumbMs)!!.compress(Bitmap.CompressFormat.JPEG, 92, out)
    }
    "Berhasil diekspor"
  } catch (e: Exception) { "Gagal ekspor: ${e.message}" }
}
