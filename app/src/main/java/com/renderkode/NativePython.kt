package com.renderkode

import android.content.Context
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.io.File

object NativePython {
  /** main.py menyimpan frame PNG ke os.environ["OUT"]; tiap PNG jadi satu frame video. */
  fun run(c: Context, script: File): List<File> {
    val out = File(Project.dir(c), "frames").apply { deleteRecursively(); mkdirs() }
    if (!Python.isStarted()) Python.start(AndroidPlatform(c.applicationContext))
    val count = Python.getInstance().getModule("runner")
      .callAttr("run", script.absolutePath, out.absolutePath).toInt()
    require(count > 0) { "main.py tidak menghasilkan PNG di folder OUT" }
    return out.listFiles()!!.filter { it.name.endsWith(".png") }.sortedBy { it.name }
  }
}
