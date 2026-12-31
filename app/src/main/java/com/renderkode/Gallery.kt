package com.renderkode

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import java.io.File

object Gallery {
  var last: android.net.Uri? = null
  fun saveThumb(c: Context, bmp: android.graphics.Bitmap) {
    val values = ContentValues().apply {
      put(MediaStore.Images.Media.DISPLAY_NAME, "thumb_${System.currentTimeMillis()}.jpg")
      put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
      put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/RenderKode")
    }
    val uri = c.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
    c.contentResolver.openOutputStream(uri)!!.use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it) }
  }
  /** Simpan di thread latar supaya UI tidak macet saat audio diproses. */
  fun saveAsync(act: android.app.Activity, prepare: () -> File, done: (String) -> Unit) {
    Thread {
      val msg = try { save(act, prepare()) } catch (e: Exception) { "Gagal simpan: ${e.message}" }
      act.runOnUiThread { done(msg) }
    }.start()
  }

  fun save(c: Context, video: File): String {
    var note = ""
    val file = try { Audio.apply(c, video) } catch (e: Exception) { note = " (tanpa audio: ${e.message})"; video }
    val values = ContentValues().apply {
      put(MediaStore.Video.Media.DISPLAY_NAME, "render_${System.currentTimeMillis()}.mp4")
      put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
      put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/RenderKode")
    }
    val uri = c.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)!!
    c.contentResolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
    last = uri
    return "Tersimpan di Movies/RenderKode$note"
  }
}
