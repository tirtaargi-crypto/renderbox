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
    if (!License.valid(this)) return License.lockScreen(this)
    val pad = Ui.dp(this, 16)
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad)
    }
    fun label(t: String, size: Float, color: Int) = TextView(this).apply {
      text = t; textSize = size; setTextColor(color); typeface = resources.getFont(if (size > 20f) R.font.poppins_bold else R.font.poppins_medium); setPadding(0, 0, 0, pad / 2)
    }
    code = EditText(this).apply {
      hint = "Tempel HTML, CSS, three.js, Remotion, Python, Blender, atau C++"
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
    mode.onHold { settings() }
    status = label("Siap", 13f, Ui.MUTED)
    busy = Strip(this).apply { isIndeterminate = true; visibility = View.INVISIBLE }
    render = Ui.button(this, "Render video", Ui.ACCENT) { go() }
    val templates = TEMPLATES.map { (name, body) ->
      Ui.button(this, name) { code.setText(body); picked = null; pickedName = "" }
    }
    val file = Ui.button(this, "Pilih file") {
      startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1)
    }
    music = Ui.button(this, "Audio") {
      startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"), 2)
    }
    music.setOnLongClickListener { Audio.picked = null; Ui.label(music, "Audio"); true }
    val github = Ui.button(this, "GitHub") { settings() }
    val stop = Ui.button(this, "Batalkan") {
      if (pythonRunning) { job++; pythonRunning = false; end("Dibatalkan") }; recorder?.finish("Dibatalkan") }
    val play = Ui.button(this, "Review hasil") { review() }
    val send = Ui.button(this, "Bagikan") { share() }

    if (config() != null) mode.select(1)
    fun d(v: Int) = Ui.dp(this, v)
    fun line(height: Int, vararg items: Pair<View, Float>) = LinearLayout(this).apply {
      items.forEach { (v, weight) ->
        addView(v, LinearLayout.LayoutParams(if (weight == 0f) -2 else 0, d(height), weight).apply { setMargins(d(3), d(3), d(3), d(3)) })
      }
    }
    val title = label("RenderKode", 22f, Ui.TEXT).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, 0) }
    root.addView(line(40, title to 1f, github to 0f))
    val clear = Ui.button(this, "Bersihkan") { code.setText(""); picked = null; pickedName = ""; status.text = "Siap" }
    val chips = LinearLayout(this)
    (templates + clear).forEach { chips.addView(it, LinearLayout.LayoutParams(-2, d(34)).apply { setMargins(d(3), d(3), d(3), d(3)) }) }
    root.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(chips) })
    // editor dan lampiran jadi satu panel
    code.background = null; code.setPadding(d(14), d(12), d(14), d(8))
    val editor = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL; background = Ui.box(this@MainActivity, 0xFF10142A.toInt()); setPadding(d(3), 0, d(3), d(3))
      addView(code, LinearLayout.LayoutParams(-1, 0, 1f))
      addView(line(38, file to 1f, music to 1f))
    }
    root.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f).apply { setMargins(d(3), d(6), d(3), d(6)) })
    secs.hint = "Detik: auto"
    root.addView(line(40, ratio.view to 3f, quality.view to 2f))
    root.addView(line(40, fps.view to 3f, mode.view to 3f, secs to 2f))
    root.addView(line(52, render to 1f))
    root.addView(busy, LinearLayout.LayoutParams(-1, d(10)).apply { setMargins(d(3), d(4), d(3), 0) })
    status.setPadding(0, 0, 0, 0); status.gravity = Gravity.CENTER_VERTICAL; status.maxLines = 2
    root.addView(line(36, status to 1f, stop to 0f))
    val note = Ui.button(this, "Catatan") { showNote() }
    fun ai(label: String, pkg: String) = Kirim.button(this, label, pkg) { Kirim.send(this, pkg, code.text.toString(), picked, pickedName) }
    root.addView(Ui.row(this, listOf(play, send, note), 38))
    root.addView(Ui.row(this, listOf(ai("Tanya ChatGPT", Kirim.CHATGPT), ai("Tanya Claude", Kirim.CLAUDE)), 40))
    setContentView(Shell.wrap(this, root) { Gallery.last = it; review() })
    if (s == null) Splash.show(this)
    @Suppress("DEPRECATION")
    window.decorView.systemUiVisibility = 0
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
      val dialog = Popup.show(this, "Mengekspor video", "0%", cancelable = false)
      Thread {
        val msg = Gallery.export(this, uri, ms) { p -> runOnUiThread { dialog.text("$p%") } }
        runOnUiThread { dialog.dismiss(); Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
      }.start()
      return
    }
    if (req == 2) {
      try {
        val copy = File(cacheDir, "picked_audio")
        contentResolver.openInputStream(uri)!!.use { a -> copy.outputStream().use { a.copyTo(it) } }
        Audio.picked = copy
        Ui.label(music, "Audio ✓")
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

  private var loginJob = 0

  private fun settings() {
    if (Cloud.CLIENT_ID.isEmpty()) tokenDialog() else login()
  }

  private fun login() {
    val id = ++loginJob
    status.text = "Menghubungi GitHub..."
    Thread {
      try {
        val l = Cloud.startLogin()
        runOnUiThread {
          if (id != loginJob || isFinishing) return@runOnUiThread
          fun open() {
            getSystemService(android.content.ClipboardManager::class.java)
              .setPrimaryClip(android.content.ClipData.newPlainText("kode", l.code))
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(l.url)))
          }
          val dialog = Popup.show(this, "Kode login: ${l.code}", "Sudah disalin. Tempel di halaman GitHub, lalu tekan Authorize.",
            cancelable = false, actions = listOf(
              Popup.Action("Buka GitHub", primary = true, keepOpen = true) { open() },
              Popup.Action("Batal") { loginJob++; status.text = "Siap" }))
          Thread {
            try {
              val token = Cloud.waitLogin(l) { id == loginJob }
              runOnUiThread { if (id == loginJob) { dialog.dismiss(); connect(token) } }
            } catch (e: Exception) {
              runOnUiThread { if (id == loginJob) { dialog.dismiss(); status.text = "Gagal: ${e.message}" } }
            }
          }.start()
        }
      } catch (e: Exception) { runOnUiThread { status.text = "Gagal: ${e.message}" } }
    }.start()
  }

  private fun tokenDialog() {
    val token = EditText(this).apply {
      hint = "Tempel token di sini"; isSingleLine = true
      inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
    }
    token.setTextColor(Ui.TEXT); token.setHintTextColor(Ui.MUTED); token.background = Ui.box(this, Ui.SURFACE)
    token.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10))
    Popup.show(this, "Sambungkan GitHub", "Dipakai untuk render di mode Cloud.", input = token, actions = listOf(
      Popup.Action("Sambungkan", primary = true) { connect(token.text.toString().trim()) },
      Popup.Action("Buat token baru") {
        // halaman token dengan izin sudah tercentang
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/settings/tokens/new?scopes=repo,workflow&description=RenderKode")))
        tokenDialog()
      }))
  }

  private fun connect(token: String) {
    if (token.isEmpty()) return tokenDialog()
    status.text = "Menyambungkan..."
    Thread {
      try {
        val repo = Cloud.setup(token)
        getSharedPreferences("cloud", 0).edit().putString("repo", repo).putString("token", token).apply()
        runOnUiThread {
          if (mode.index == 0) mode.select(1)
          status.text = "Tersambung. Tekan Render video."
        }
      } catch (e: Exception) { runOnUiThread { status.text = "Gagal: ${e.message}" } }
    }.start()
  }

  private fun config(): Pair<String, String>? {
    val prefs = getSharedPreferences("cloud", 0)
    val repo = prefs.getString("repo", "").orEmpty()
    val token = prefs.getString("token", "").orEmpty()
    return if (Regex("[\\w.-]+/[\\w.-]+").matches(repo) && token.isNotEmpty()) repo to token else null
  }

  /** Durasi boleh mengikuti halaman kalau kolom detik kosong. */
  private fun auto() = secs.text.toString().toIntOrNull() == null

  private fun cloud(type: String, entry: String, out: Output, seconds: Int) {
    val (repo, token) = config() ?: return settings()
    val id = ++job
    pythonRunning = true
    render.isEnabled = false; busy.visibility = View.VISIBLE
    status.text = "Menyiapkan file..."
    val auto = auto()
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    Thread {
      try {
        val bytes = Cloud.pack(this, type, entry, out, seconds, auto)
        val video = Cloud.render(this, repo, token, bytes, { id == job }) { label, p ->
          runOnUiThread { if (id == job) { busy.isIndeterminate = false; busy.progress = p; status.text = "$label $p%" } }
        }
        runOnUiThread {
          if (id == job) {
            pythonRunning = false
            // folder kerja dibiarkan supaya audio di dalam zip ikut digabung
            Gallery.saveAsync(this, { video }, ::end)
          }
        }
      } catch (e: Exception) {
        runOnUiThread { if (id == job) { pythonRunning = false; end("Gagal: ${e.message}") } }
      }
    }.start()
  }

  private var noteDialog: Popup.Handle? = null

  private fun showNote() {
    if (Diagnosa.catatan.isEmpty()) return run { status.text = "Belum ada catatan gagal" }
    noteDialog?.dismiss()
    fun to(pkg: String) = Kirim.send(this, pkg, code.text.toString(), picked, pickedName)
    val url = Diagnosa.actionsUrl
    fun askAi() {
      Popup.show(this, "Tanya AI", "File dan log ikut dikirim.", actions = listOf(
        Popup.Action("Claude", primary = true) { to(Kirim.CLAUDE) },
        Popup.Action("ChatGPT") { to(Kirim.CHATGPT) }))
    }
    val actions = mutableListOf(Popup.Action("Tanya AI", primary = true, keepOpen = true) { askAi() })
    if (url.isNotEmpty()) actions.add(Popup.Action("Buka log di GitHub", keepOpen = true) {
      runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(this, "Tidak ada browser", Toast.LENGTH_LONG).show() }
    })
    actions.add(Popup.Action("Tutup"))
    noteDialog = Popup.show(this, Diagnosa.judul, Diagnosa.saran, detail = Diagnosa.catatan, actions = actions)
  }

  /** Siapkan input Blender kalau ada; null berarti bukan pekerjaan Blender. */
  private fun blender(): File? {
    val text = code.text.toString()
    if (text.isNotBlank())
      return if (Project.isBpy(text)) Project.single(this, "main.py", text.byteInputStream()) else null
    val uri = picked ?: return null
    val ext = pickedName.substringAfterLast('.', "").lowercase()
    fun input() = contentResolver.openInputStream(uri)!!
    return when (ext) {
      "blend" -> Project.single(this, "scene.blend", input())
      "py", "txt" -> input().bufferedReader().use { it.readText() }
        .takeIf { Project.isBpy(it) }?.let { Project.single(this, "main.py", it.byteInputStream()) }
      "zip" -> {
        // zip Blender tidak punya index.html, jadi error "index.html tidak ada" diabaikan
        input().use { runCatching { Project.fromZip(this, it) } }
        Project.blenderEntry(this)
      }
      else -> null
    }
  }

  private fun go() {
    if (!License.valid(this)) return recreate()
    Diagnosa.log.clear(); Diagnosa.catatan = ""; Diagnosa.actionsUrl = ""
    try {
      if (mode.index == 1 && config() == null) return settings()
      val blend = blender()
      if (blend != null) {
        if (mode.index == 0) mode.select(1)  // Blender tidak bisa jalan di HP
        if (config() == null) return settings()
        // resolusi, fps, dan durasi mengikuti file Blender
        cloud("blender", blend.relativeTo(Project.dir(this)).invariantSeparatorsPath, output(), 0)
        return
      }
      var text = code.text.toString()
      val ext = pickedName.substringAfterLast('.', "").lowercase()
      var script: File? = null
      var url: String? = null
      if (text.isBlank() && ext in Media.ALL) {
        url = Media.page(this, picked ?: error("Pilih file dulu"), ext)
      } else if (text.isBlank()) {
        val uri = picked ?: error("Isi kode atau pilih file dulu")
        contentResolver.openInputStream(uri)!!.use {
          if (pickedName.endsWith(".zip", true)) {
            url = runCatching { Project.fromZip(this, it) }.getOrNull()
            script = Project.dir(this).walkTopDown().firstOrNull { f -> f.name == "main.py" }
            if (url?.contains("auto=1") == true) script = null
            // Cloud: build.py dijalankan persis seperti di PC (suara & color grade ikut)
            if (mode.index == 1) Project.dir(this).walkTopDown().firstOrNull { f -> f.name == "build.py" }?.let { b -> script = b }
            val cpp = Project.dir(this).walkTopDown().firstOrNull { f -> f.name == "main.cpp" }
            if (url == null && script == null && cpp != null) text = cpp.readText()
            require(url != null || script != null || cpp != null) { "Zip butuh index.html, film.js, main.py, main.cpp, atau build.py (mode Cloud)" }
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
      val n = (secs.text.toString().toIntOrNull() ?: Duration.detect(source) ?: Audio.seconds() ?: 10).coerceIn(1, 1800)
      val py = script
      val out = output()
      if (mode.index == 0) {
        render.isEnabled = false; busy.visibility = View.VISIBLE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      }
      // Cloud: file yang sudah disiapkan di atas dikirim ke GitHub, bukan direkam di HP
      fun run(url: String) =
        if (mode.index == 1) cloud("web", url.removePrefix("$BASE/"), out, n) else record(n) { it.start(url) }
      when {
        py != null && mode.index == 1 ->
          cloud("python", py.relativeTo(Project.dir(this)).invariantSeparatorsPath, out, n)
        py != null -> {
          status.text = "Menjalankan main.py..."
          val id = ++job
          pythonRunning = true
          Thread {
            try {
              val images = NativePython.run(this, py)
              runOnUiThread { if (id == job) { pythonRunning = false; record { it.start(images) } } }
            } catch (e: Exception) { runOnUiThread { if (id == job) { pythonRunning = false; end("Gagal: ${e.message}") } } }
          }.start()
        }
        Regex("from\\s+['\"]remotion['\"]").containsMatchIn(text) -> {
          val url0 = Project.fromCode(this, "<div id=\"root\"></div><script>window.__wait=1</script><script src=\"$BASE/assets/remotion.js\"></script>", "index.html")
          File(Project.dir(this), "comp.txt").writeText(text)
          File(Project.dir(this), "cfg.json").writeText(
            """{"width":${out.width},"height":${out.height},"fps":${out.fps},"durationInFrames":${n * out.fps}}""")
          run(url0)
        }
        else -> run(url?.let { if ("auto=1" in it) "$it&fps=${out.fps}" else it } ?: Project.fromCode(this, text, if (code.text.isBlank()) pickedName else "", n))
      }
      Unit
    } catch (e: Exception) { end(e.message ?: "Gagal") }
  }

  private fun record(seconds: Int = 0, begin: (Recorder) -> Unit) {
    try {
      status.text = "Menyiapkan render, jangan tutup app..."
      val r = Recorder(this, seconds, output(), auto(), ::end)
      recorder = r
      r.onProgress = ::progress
      r.onSlow = ::suggestCloud
      begin(r)
    } catch (e: Exception) { recorder?.finish(e.message); end("Gagal: ${e.message}") }
  }

  /** HP tidak cukup cepat: tawarkan pindah ke Cloud. */
  private fun suggestCloud(minutes: Int, resume: () -> Unit) {
    Popup.show(this, "HP ini kurang kuat",
      "Perkiraan $minutes menit di HP (batas ${Recorder.MAX_MINUTES} menit). Disarankan pakai Cloud, hasilnya sama.",
      cancelable = false, actions = listOf(
        Popup.Action("Pakai Cloud", primary = true) {
          recorder?.finish("Dibatalkan")
          mode.select(1)
          go()
        },
        Popup.Action("Tetap di HP") { resume() }))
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
    else if (msg != "Dibatalkan" && !msg.startsWith("Isi kode") && !isFinishing) {
      Diagnosa.buat(msg, mode.value); showNote()
    }
  }

  override fun onStop() {
    super.onStop(); recorder?.finish("Dibatalkan")
  }
}
