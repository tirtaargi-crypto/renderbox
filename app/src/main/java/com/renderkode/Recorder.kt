package com.renderkode

import android.app.Activity
import android.app.Presentation
import android.graphics.BitmapFactory
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import android.webkit.*
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File

/**
 * Render di HP, frame demi frame: halaman dimajukan dengan jam virtual yang sama dengan Cloud,
 * digambar GPU di layar virtual, lalu langsung masuk encoder. Tidak ada frame yang hilang.
 */
class Recorder(private val act: Activity, private val seconds: Int, private val out: Output,
               private val auto: Boolean, private val done: (String) -> Unit) {
  companion object {
    const val MAX_MINUTES = 8  // lebih lama dari ini, app menyarankan Cloud
  }

  private val main = Handler(Looper.getMainLooper())
  private val thread = HandlerThread("render").apply { start() }
  private val gpu = Handler(thread.looper)
  private val file = File(act.cacheDir, "out.mp4")
  private var encoder: Encoder? = null  // hanya dipakai di thread gpu
  private var display: VirtualDisplay? = null
  private var screen: Presentation? = null
  private var web: WebView? = null
  @Volatile private var finished = false
  @Volatile private var expect = 0  // kode penanda frame yang ditunggu
  @Volatile private var mode = "step"

  private var index = 0
  private var total = 0
  private var slow = 1
  private var paused = false
  private var asked = false
  private var loading = true
  private var measureFrom = 0L
  private var lastMove = 0L
  private var shown = -1

  var onProgress: (Int) -> Unit = {}
  /** Dipanggil kalau perkiraan waktu melewati batas: (menit, lanjutkan di HP). */
  var onSlow: (Int, () -> Unit) -> Unit = { _, resume -> resume() }

  private val scale = minOf(out.width, out.height) / 360f  // sama dengan layar virtual Cloud
  private val markWidth = Math.ceil((4 * scale).toDouble()).toInt()
  private val markHeight = Math.ceil((2 * scale).toDouble()).toInt()

  /** Halaman yang bisa lompat ke waktu mana pun (aturan yang sama dengan render.py). */
  private fun seekable(): Boolean {
    val kinds = setOf("html", "htm", "js", "mjs", "jsx", "tsx", "ts")
    val code = Project.dir(act).walkTopDown()
      .filter { it.isFile && (it.extension.lowercase() in kinds || it.name == "comp.txt") && "node_modules" !in it.path &&
        !it.name.endsWith(".min.js") && it.length() < 2_000_000 }
      .joinToString("\n") { it.readText() }
    fun has(pattern: String) = Regex(pattern).containsMatchIn(code)
    return has("window\\.__seek\\s*=") || (has("window\\.renderFrame\\s*=") && has("window\\.DUR\\s*="))
  }

  fun start(url: String) {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT))
      return finish("Android System WebView terlalu lama. Perbarui di Play Store, atau pakai mode Cloud")
    gpu.post {
      guard {
        val e = Encoder(out.width, out.height, out.fps, file)
        encoder = e
        e.texture.setOnFrameAvailableListener({ frameReady() }, gpu)
        main.post { if (!finished) guard { open(url, e) } }
      }
    }
  }

  /** Gambar PNG dari main.py langsung ke encoder, satu PNG satu frame (sama dengan Cloud). */
  fun start(images: List<File>) {
    gpu.post {
      guard {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(images.first().path, size)
        val e = runCatching { Encoder(size.outWidth / 2 * 2, size.outHeight / 2 * 2, out.fps, file) }
          .getOrElse { Encoder(out.width, out.height, out.fps, file) }
        encoder = e
        for ((i, image) in images.withIndex()) {
          if (finished) return@guard
          val bitmap = BitmapFactory.decodeFile(image.path) ?: error("PNG rusak: ${image.name}")
          e.drawImage(bitmap)
          bitmap.recycle()
          e.submit()
          val p = (i + 1) * 90 / images.size
          if (p != shown) { shown = p; main.post { if (!finished) onProgress(p) } }
        }
        complete()
      }
    }
  }

  private inline fun guard(work: () -> Unit) {
    try { work() } catch (e: Throwable) { main.post { finish("Gagal: ${e.message ?: e.javaClass.simpleName}") } }
  }

  private fun asset(name: String) = act.assets.open(name).bufferedReader().use { it.readText() }

  private fun open(url: String, e: Encoder) {
    val seek = seekable()
    val address = if (seek) url + (if ('?' in url) "&" else "?") + "render=1" else url
    display = act.getSystemService(DisplayManager::class.java).createVirtualDisplay(
      "render", out.width, out.height, minOf(out.width, out.height) * 160 / 360, e.screen,
      DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY)
    val p = Presentation(act, display!!.display)
    val loader = WebViewAssetLoader.Builder()
      .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(p.context))
      .addPathHandler("/work/", WebViewAssetLoader.InternalStoragePathHandler(p.context, Project.dir(act)))
      .build()
    val v = WebView(p.context)
    web = v
    v.settings.javaScriptEnabled = true
    v.settings.domStorageEnabled = true
    v.settings.textZoom = 100  // setelan ukuran font HP tidak mengubah tata letak video
    v.settings.mediaPlaybackRequiresUserGesture = false
    v.isVerticalScrollBarEnabled = false
    v.isHorizontalScrollBarEnabled = false
    val script = asset("cloud/clock.js").replace("__EPOCH__", System.currentTimeMillis().toString()) + "\n;" + asset("phone.js")
    WebViewCompat.addDocumentStartJavaScript(v, script, setOf(BASE))
    v.addJavascriptInterface(Bridge(), "RKBridge")
    var started = false
    v.webViewClient = object : WebViewClient() {
      override fun shouldInterceptRequest(view: WebView, req: WebResourceRequest) =
        loader.shouldInterceptRequest(req.url)
      override fun onPageFinished(view: WebView, u: String) {
        if (!started) { started = true; waitReady(seek) }
      }
      override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        finish("HP tidak kuat (memori habis). Pakai mode Cloud")
        return true
      }
    }
    v.webChromeClient = object : WebChromeClient() {
      override fun onConsoleMessage(m: ConsoleMessage): Boolean {
        if (m.messageLevel() == ConsoleMessage.MessageLevel.ERROR)
          Diagnosa.add("${m.message()} (${m.sourceId().substringAfterLast('/')}:${m.lineNumber()})")
        return false
      }
      override fun onReceivedTitle(view: WebView, title: String) {
        if (title.startsWith("ERR:")) finish(title)
      }
    }
    p.setContentView(v)
    p.window?.setWindowAnimations(0)  // tanpa animasi muncul, supaya frame pertama tidak pudar
    p.show()
    screen = p
    v.post { v.loadUrl(address) }  // setelah layar punya ukuran
    lastMove = SystemClock.elapsedRealtime()
    watch()
  }

  private fun evaluate(js: String, result: (String) -> Unit) {
    web?.evaluateJavascript(js) { raw ->
      if (!finished) result(JSONTokener(raw).nextValue() as? String ?: "")
    }
  }

  private fun waitReady(seek: Boolean) {
    if (finished) return
    evaluate("window.__rk?__rk.poll($seek):'ERR:perekam tidak terpasang'") { state ->
      when {
        state.startsWith("ERR:") -> finish(state)
        state.isEmpty() -> main.postDelayed({ waitReady(seek) }, 10)
        else -> evaluate("__rk.info($seek)") { text ->
          val info = JSONObject(text)
          mode = info.getString("mode")
          slow = info.getInt("slow")
          val duration = info.getDouble("dur")
          val length = if (auto && mode != "step" && duration > 0) minOf(duration, 1800.0) else seconds.toDouble()
          total = Math.round(length * out.fps).toInt().coerceAtLeast(1)
          loading = false
          lastMove = SystemClock.elapsedRealtime()
          next()
        }
      }
    }
  }

  /** Minta halaman menggambar frame ke-index. */
  private fun next() {
    if (finished || paused) return
    if (index >= total) {
      gpu.post { guard { complete() } }
      return
    }
    val code = index % 3 + 1  // selalu beda dari frame sebelumnya
    val time = index.toDouble() / out.fps
    val js = when (mode) {
      "data" -> "__rk.data($index,$time)"
      "seek" -> { expect = code; "__rk.seek($time,$code)" }
      else -> { expect = code; "__rk.step(${1000.0 * slow / out.fps},$code)" }
    }
    web?.evaluateJavascript(js, null)
  }

  /** Thread gpu: layar virtual mengirim gambar baru. */
  private fun frameReady() {
    if (finished) return
    guard {
      val e = encoder ?: return
      e.texture.updateTexImage()
      val wanted = expect
      if (wanted == 0) return
      e.drawScreen()
      if (e.marker(markWidth, markHeight) != wanted) return  // masih frame lama
      expect = 0
      e.patch(markWidth, markHeight)
      e.submit()
      main.post { advance() }
    }
  }

  private inner class Bridge {
    /** renderFrame(t) mengembalikan gambar: pakai langsung, persis seperti Cloud. */
    @JavascriptInterface
    fun frame(number: Int, data: String) {
      gpu.post {
        if (finished) return@post
        guard {
          if (data.isEmpty()) {
            mode = "seek"  // tidak mengembalikan gambar: ambil dari layar
            main.post { next() }
          } else {
            val bytes = Base64.decode(data.substringAfter(','), Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: error("gambar renderFrame rusak")
            encoder!!.drawImage(bitmap)
            bitmap.recycle()
            encoder!!.submit()
            main.post { if (number == index) advance() }
          }
        }
      }
    }
  }

  private fun advance() {
    if (finished) return
    index++
    val now = SystemClock.elapsedRealtime()
    lastMove = now
    val p = index * 90 / total
    if (p != shown) { shown = p; onProgress(p) }
    if (index == 3) measureFrom = now  // frame awal lebih lambat, tidak dihitung
    // perkirakan di awal, lalu cek lagi di seperempat jalan (HP bisa melambat karena panas)
    if (!asked && (index == 63 || (index > 63 && index == total / 4))) {
      val minutes = (now - measureFrom).toDouble() / (index - 3) * total / 60_000
      if (minutes > MAX_MINUTES) {
        asked = true
        paused = true
        onSlow(Math.ceil(minutes).toInt()) {
          if (!finished) {
            paused = false
            val resumed = SystemClock.elapsedRealtime()
            measureFrom += resumed - now
            lastMove = resumed
            next()
          }
        }
        return
      }
    }
    next()
  }

  /** Jaga-jaga kalau halaman atau layar berhenti mengirim gambar. */
  private fun watch() {
    main.postDelayed({
      if (finished) return@postDelayed
      val idle = SystemClock.elapsedRealtime() - lastMove
      if (loading && idle > 300_000) finish("Gagal memuat, halaman tidak pernah siap (cek internet)")
      else if (!loading && !paused && idle > 90_000) finish("HP tidak kuat: satu frame tidak selesai. Pakai mode Cloud")
      else {
        if (!loading && idle > 3_000) web?.invalidate()
        watch()
      }
    }, 2_000)
  }

  /** Thread gpu: semua frame sudah masuk. */
  private fun complete() {
    if (finished) return
    encoder!!.finish()
    main.post {
      if (finished) return@post
      close()
      onProgress(95)
      Gallery.saveAsync(act, { file }, done)
    }
  }

  private fun close() {
    finished = true
    main.removeCallbacksAndMessages(null)
    web?.destroy(); web = null
    screen?.dismiss()
    display?.release()
    gpu.post {
      encoder?.release()
      encoder = null
      thread.quitSafely()
    }
  }

  fun finish(error: String?) {
    if (finished) return
    close()
    done(error ?: "Dibatalkan")
  }
}
