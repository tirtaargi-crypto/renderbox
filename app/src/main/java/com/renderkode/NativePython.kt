package com.renderkode

import android.content.Context
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.io.File

object NativePython {
  /** main.py menyimpan frame PNG ke os.environ["OUT"]; diputar 30 fps lalu direkam. */
  fun run(c: Context, script: File, fps: Int): Pair<String, Int> {
    val out = File(Project.dir(c), "frames").apply { deleteRecursively(); mkdirs() }
    if (!Python.isStarted()) Python.start(AndroidPlatform(c.applicationContext))
    val count = Python.getInstance().getModule("runner")
      .callAttr("run", script.absolutePath, out.absolutePath).toInt()
    require(count > 0) { "main.py tidak menghasilkan PNG di folder OUT" }
    val names = out.list()!!.filter { it.endsWith(".png") }.sorted().joinToString(",") { "\"$it\"" }
    File(Project.dir(c), "player.html").writeText("""
<style>body{margin:0;background:#000}img{width:100vw;height:100vh;object-fit:contain}</style><img id="i">
<script>const f=[$names];let s;function l(n){s??=n;
i.src='frames/'+f[Math.min(f.length-1,Math.floor((n-s)*${fps / 1000.0}))];requestAnimationFrame(l)}requestAnimationFrame(l)</script>""")
    return "$BASE/work/player.html" to (count + fps - 1) / fps
  }
}
