package com.renderkode

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.InputType
import android.view.Gravity
import android.view.WindowManager
import android.widget.*
import android.view.View
import android.content.res.ColorStateList
import java.io.File

class MainActivity : Activity() {
  private lateinit var code: EditText
  private lateinit var secs: EditText
  private lateinit var status: TextView
  private lateinit var render: Button
  private var picked: Uri? = null
  private var pickedName = ""
  private var recorder: Recorder? = null

  private lateinit var ratio: Ui.Choice
  private lateinit var quality: Ui.Choice
  private lateinit var fps: Ui.Choice
  private lateinit var busy: ProgressBar

  private lateinit var music: Button
  private lateinit var mode: Ui.Choice
  private var job = 0
  private var pythonRunning = false

  override fun onCreate(s: Bundle?) {
    super.onCreate(s)
    window.statusBarColor = Ui.BG; window.navigationBarColor = Ui.BG
    val pad = Ui.dp(this, 16)
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad)
    }
    fun label(t: String, size: Float, color: Int) = TextView(this).apply {
      text = t; textSize = size; setTextColor(color); typeface = resources.getFont(if (size > 20f) R.font.poppins_bold else R.font.poppins_medium); setPadding(0, 0, 0, pad / 2)
    }
    code = EditText(this).apply {
      hint = "Tempel HTML, CSS, three.js, Remotion, Python, atau C++"
      setTextColor(Ui.TEXT); setHintTextColor(Ui.MUTED); textSize = 13f
      typeface = android.graphics.Typeface.MONOSPACE; gravity = Gravity.TOP
      background = Ui.box(this@MainActivity, Ui.SURFACE); setPadding(pad, pad, pad, pad)
      inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    }
    secs = EditText(this).apply {
      hint = "Auto"; setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 13f); setPadding(0, 0, 0, 0); includeFontPadding = false; inputType = InputType.TYPE_CLASS_NUMBER; gravity = Gravity.CENTER
      setTextColor(Ui.TEXT); setHintTextColor(Ui.MUTED); background = Ui.box(this@MainActivity, Ui.SURFACE)
    }
    ratio = Ui.Choice(this, listOf("9:16", "16:9", "1:1"))
    quality = Ui.Choice(this, listOf("720p", "1080p"))
    fps = Ui.Choice(this, listOf("30 fps", "60 fps"))
    mode = Ui.Choice(this, listOf("HP", "Cloud"))
    mode.view.setOnLongClickListener { settings(); true }
    status = label("Siap", 13f, Ui.MUTED)
    busy = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
      isIndeterminate = true; visibility = View.INVISIBLE
      indeterminateTintList = ColorStateList.valueOf(Ui.ACCENT)
    }
    render = Ui.button(this, "Render video", Ui.ACCENT) { go() }
    val templates = TEMPLATES.map { (name, body) ->
      Ui.button(this, name) { code.setText(body); picked = null; pickedName = "" }
    }
    val file = Ui.button(this, "Export file") {
      startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1)
    }
    music = Ui.button(this, "Audio") {
      startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), 2)
    }
    music.setOnLongClickListener { Audio.picked = null; music.text = "Audio"; true }
    val stop = Ui.button(this, "Batalkan") {
      if (pythonRunning) { job++; pythonRunning = false; end("Dibatalkan") }; recorder?.finish("Dibatalkan") }
    val play = Ui.button(this, "Review hasil") { review() }
    val send = Ui.button(this, "Bagikan") { share() }

    root.addView(label("RENDERKODE!", 30f, Ui.TEXT).apply { setShadowLayer(1f, 7f, 7f, Ui.ACCENT) })
    val clear = Ui.button(this, "Bersihkan") { code.setText(""); picked = null; pickedName = ""; status.text = "Siap" }
    (templates + clear).chunked(3).forEach { root.addView(Ui.row(this, it)) }
    root.addView(code, LinearLayout.LayoutParams(-1, 0, 1f).apply {
      val m = Ui.dp(this@MainActivity, 3); setMargins(m, m, m, m)
    })
    root.addView(Ui.row(this, listOf(ratio.view, quality.view, fps.view, mode.view, secs)))
    root.addView(Ui.row(this, listOf(file, music, stop)))
    root.addView(Ui.row(this, listOf(render)))
    root.addView(busy); root.addView(status)
    root.addView(Ui.row(this, listOf(play, send)))
    setContentView(Shell.wrap(this, root) { Gallery.last = it; review() })
    if (s == null) Splash.show(this)
    @Suppress("DEPRECATION")
    window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
  }

  private fun output(): Output {
    val short = if (quality.index == 0) 720 else 1080
    val long = short * 16 / 9
    val f = if (fps.index == 0) 30 else 60
    return when (ratio.index) { 0 -> Output(short, long, f); 1 -> Output(long, short, f); else -> Output(short, short, f) }
  }

  private fun share() {
    val file = Gallery.last ?: return run { status.text = "Belum ada hasil render" }
    val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.files", file)
    val intent = Intent(Intent.ACTION_SEND).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      .setType("video/mp4").putExtra(Intent.EXTRA_STREAM, uri)
    startActivity(Intent.createChooser(intent, null))
  }

  override fun onActivityResult(req: Int, res: Int, data: Intent?) {
    val uri = data?.data ?: return
    if (res != RESULT_OK) return
    if (req == 3 || req == 4) {
      val ms = if (req == 4) Preview.thumbMs else null
      val dialog = android.app.AlertDialog.Builder(this).setMessage("Mengekspor 0%").setCancelable(false).show()
      Thread {
        val msg = Gallery.export(this, uri, ms) { p -> runOnUiThread { dialog.setMessage("Mengekspor $p%") } }
        runOnUiThread { dialog.dismiss(); Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
      }.start()
      return
    }
    if (req == 2) {
      try {
        val copy = File(cacheDir, "picked_audio")
        contentResolver.openInputStream(uri)!!.use { a -> copy.outputStream().use { a.copyTo(it) } }
        Audio.picked = copy
        music.text = "Audio ✓"
        status.text = "Audio dipilih (tekan lama tombolnya untuk hapus)"
      } catch (e: Exception) { status.text = "Gagal buka audio: ${e.message}" }
      return
    }
    picked = uri
    contentResolver.query(uri, null, null, null, null)?.use {
      if (it.moveToFirst()) pickedName = it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
    }
    code.setText("")
    status.text = "File: $pickedName"
  }

  private fun settings() {
    val prefs = getSharedPreferences("cloud", 0)
    fun field(tip: String, value: String?) = EditText(this).apply { hint = tip; setText(value); isSingleLine = true }
    val repo = field("pemilik/nama-repo", prefs.getString("repo", ""))
    val token = field("Token GitHub", prefs.getString("token", "")).apply {
      inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
    }
    val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(repo); addView(token) }
    android.app.AlertDialog.Builder(this).setTitle("Render Cloud").setView(box)
      .setPositiveButton("Simpan") { _, _ ->
        prefs.edit().putString("repo", repo.text.toString().trim()).putString("token", token.text.toString().trim()).apply()
        status.text = "Tersimpan. Tekan Render video."
      }.setNegativeButton("Batal", null).show()
  }

  private fun cloud() {
    val prefs = getSharedPreferences("cloud", 0)
    val repo = prefs.getString("repo", "").orEmpty()
    val token = prefs.getString("token", "").orEmpty()
    if (!Regex("[\\w.-]+/[\\w.-]+").matches(repo) || token.isEmpty()) return settings()
    val text = code.text.toString()
    val uri = picked
    val isZip = pickedName.endsWith(".zip", true)
    require(text.isNotBlank() || (uri != null && (isZip || pickedName.endsWith(".py", true)))) { "Pilih zip atau main.py dulu" }
    val id = ++job
    pythonRunning = true
    render.isEnabled = false; busy.visibility = View.VISIBLE
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    Thread {
      try {
        val bytes = if (text.isNotBlank()) Cloud.zipOf(text) else {
          val raw = contentResolver.openInputStream(uri!!)!!.use { it.readBytes() }
          if (isZip) raw else Cloud.zipOf(String(raw))
        }
        val video = Cloud.render(this, repo, token, bytes, { id == job }) { label, p ->
          runOnUiThread { if (id == job) { busy.isIndeterminate = false; busy.progress = p; status.text = "$label $p%" } }
        }
        runOnUiThread {
          if (id == job) {
            pythonRunning = false
            Project.dir(this).deleteRecursively()
            Gallery.saveAsync(this, { video }, ::end)
          }
        }
      } catch (e: Exception) {
        runOnUiThread { if (id == job) { pythonRunning = false; end("Gagal: ${e.message}") } }
      }
    }.start()
  }

  private fun go() {
    try {
      if (mode.index == 1) return cloud()
      var text = code.text.toString()
      var script: File? = null
      var url: String? = null
      if (text.isBlank()) {
        val uri = picked ?: error("Isi kode atau pilih file dulu")
        contentResolver.openInputStream(uri)!!.use {
          if (pickedName.endsWith(".zip", true)) {
            url = runCatching { Project.fromZip(this, it) }.getOrNull()
            script = Project.dir(this).walkTopDown().firstOrNull { f -> f.name == "main.py" }
            if (url?.contains("auto=1") == true) script = null
            val cpp = Project.dir(this).walkTopDown().firstOrNull { f -> f.name == "main.cpp" }
            if (url == null && script == null && cpp != null) text = cpp.readText()
            require(url != null || script != null || cpp != null) { "Zip butuh index.html, main.py, atau main.cpp" }
          } else text = it.bufferedReader().readText()
        }
      }
      val isPy = pickedName.endsWith(".py") && code.text.isBlank() && "def draw(" !in text
      if (script == null && (isPy || "__main__" in text || "environ[\"OUT\"]" in text)) {
        Project.fromCode(this, "<p>", "index.html")
        script = File(Project.dir(this), "main.py").apply { writeText(text) }
      }
      val source = text.ifBlank {
        Project.dir(this).walkTopDown()
          .filter { it.isFile && it.extension in setOf("js", "html", "css", "jsx", "tsx") && it.length() < 500_000 }
          .joinToString("\n") { it.readText() }
      }
      val n = (secs.text.toString().toIntOrNull() ?: Duration.detect(source) ?: Audio.seconds() ?: 10).coerceIn(1, 300)
      render.isEnabled = false; busy.visibility = View.VISIBLE
      window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      val py = script
      val out = output()
      when {
        py != null -> {
          status.text = "Menjalankan main.py..."
          val id = ++job
          pythonRunning = true
          Thread {
            try {
              val (player, length) = NativePython.run(this, py, out.fps)
              runOnUiThread { if (id == job) { pythonRunning = false; record(player, length) } }
            } catch (e: Exception) { runOnUiThread { if (id == job) { pythonRunning = false; end("Gagal: ${e.message}") } } }
          }.start()
        }
        Regex("from\\s+['\"]remotion['\"]").containsMatchIn(text) -> {
          val url0 = Project.fromCode(this, "<div id=\"root\"></div><script>window.__wait=1</script><script src=\"$BASE/assets/remotion.js\"></script>", "index.html")
          File(Project.dir(this), "comp.txt").writeText(text)
          File(Project.dir(this), "cfg.json").writeText(
            """{"width":${out.width},"height":${out.height},"fps":${out.fps},"durationInFrames":${n * out.fps}}""")
          record(url0, n)
        }
        else -> record(url?.let { if ("auto=1" in it) "$it&fps=${out.fps}" else it } ?: Project.fromCode(this, text, if (code.text.isBlank()) pickedName else "", n), n)
      }
      Unit
    } catch (e: Exception) { end(e.message ?: "Gagal") }
  }

  private fun record(url: String, seconds: Int) {
    try {
      status.text = "Menyiapkan render $seconds detik, jangan tutup app..."
      recorder = Recorder(this, seconds, output(), ::end).also { it.onProgress = ::progress; it.start(url) }
    } catch (e: Exception) { recorder?.finish(e.message); end("Gagal: ${e.message}") }
  }

  private fun review() {
    val file = Gallery.last ?: return run { status.text = "Belum ada hasil render" }
    Preview.show(this, file, { create("video/mp4", "render.mp4", 3) }, { create("image/jpeg", "thumbnail.jpg", 4) }, ::share)
  }

  private fun create(type: String, name: String, req: Int) {
    startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
      .setType(type).putExtra(Intent.EXTRA_TITLE, name), req)
  }

  private fun progress(p: Int) {
    busy.isIndeterminate = false; busy.progress = p
    status.text = if (p < 95) "Merender $p%, jangan tutup app..." else "Memproses video $p%..."
  }

  private fun end(msg: String) {
    busy.isIndeterminate = true
    status.text = msg; render.isEnabled = true; busy.visibility = View.INVISIBLE
    if (msg.startsWith("Siap diekspor")) review()
  }

  override fun onStop() {
    super.onStop(); recorder?.finish("Dibatalkan")
  }
}
