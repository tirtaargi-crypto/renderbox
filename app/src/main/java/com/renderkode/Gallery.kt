package com.renderkode

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import java.io.File

object Gallery {
  var last: android.net.Uri? = null
  fun save(c: Context, file: File): String {
    val values = ContentValues().apply {
      put(MediaStore.Video.Media.DISPLAY_NAME, "render_${System.currentTimeMillis()}.mp4")
      put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
      put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/RenderKode")
    }
    val uri = c.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)!!
    c.contentResolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
    last = uri
    return "Tersimpan di Movies/RenderKode"
  }
}
