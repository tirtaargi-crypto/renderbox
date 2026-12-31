package com.renderkode

import android.app.Activity
import android.app.Presentation
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaMuxer
import android.media.MediaRecorder
import java.nio.ByteBuffer
import android.os.Handler
import android.os.Looper
import android.webkit.*
import androidx.webkit.WebViewAssetLoader
import java.io.File

/** WebView di layar virtual -> langsung direkam encoder H.264 (WebGL & CSS ikut). */
class Recorder(private val act: Activity, private val seconds: Int, private val out: Output, private val done: (String) -> Unit) {
  private val main = Handler(Looper.getMainLooper())
  private val file = File(act.cacheDir, "out.mp4")
  private var rec: MediaRecorder? = null
  private var display: VirtualDisplay? = null
  private var screen: Presentation? = null
  private var web: WebView? = null
  private var recording = false
  private var finished = false

  private var slow = 1
  var onProgress: (Int) -> Unit = {}

  @Suppress("DEPRECATION")
  fun start(url: String) {
    val w = out.width; val h = out.height
    val r = MediaRecorder().apply {
      setVideoSource(MediaRecorder.VideoSource.SURFACE)
      setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
      setVideoEncoder(MediaRecorder.VideoEncoder.H264)
      setVideoSize(w, h); setVideoFrameRate(out.fps); setVideoEncodingBitRate(w * h * out.fps / 4)
      setOutputFile(file.absolutePath); prepare()
    }
    rec = r
    display = act.getSystemService(DisplayManager::class.java).createVirtualDisplay(
      "render", w, h, minOf(w, h) * 160 / 360, r.surface,
      DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY)
    val p = Presentation(act, display!!.display)
    val loader = WebViewAssetLoader.Builder()
      .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(p.context))
      .addPathHandler("/work/", WebViewAssetLoader.InternalStoragePathHandler(p.context, Project.dir(act)))
      .build()
    val v = WebView(p.context)
    v.settings.javaScriptEnabled = true
    v.settings.domStorageEnabled = true
    v.settings.mediaPlaybackRequiresUserGesture = false
    v.webViewClient = object : WebViewClient() {
      override fun shouldInterceptRequest(view: WebView, req: WebResourceRequest) =
        loader.shouldInterceptRequest(req.url)
      override fun onPageFinished(view: WebView, u: String) {
        // halaman Pyodide menunggu judul READY
        view.evaluateJavascript("window.__wait === 1") { if (it != "true") begin() }
      }
    }
    v.webChromeClient = object : WebChromeClient() {
      override fun onConsoleMessage(m: ConsoleMessage): Boolean {
        if (m.messageLevel() == ConsoleMessage.MessageLevel.ERROR)
          Diagnosa.add("${m.message()} (${m.sourceId().substringAfterLast('/')}:${m.lineNumber()})")
        return false
      }
      override fun onReceivedTitle(view: WebView, title: String) {
        if (title.startsWith("READY") && !recording) {
          slow = title.substringAfter(':', "1").toIntOrNull() ?: 1
          begin()
        }
        if (title.startsWith("ERR:")) finish(title)
      }
    }
    web = v
    p.setContentView(v); p.show(); screen = p
    v.loadUrl(url)
    main.postDelayed({ if (!recording) finish("Gagal memuat (cek internet)") }, 300_000)
  }

  private fun begin() {
    if (recording || finished) return
    recording = true
    // titik 1px berkedip supaya frame terus dikirim walau halaman statis
    web?.evaluateJavascript("""(()=>{const d=document.createElement('div');
      d.style.cssText='position:fixed;left:0;top:0;width:1px;height:1px;z-index:99999';
      document.documentElement.appendChild(d);let i=0;
      (function f(){d.style.background=i++%2?'#000':'#010101';requestAnimationFrame(f)})()})()""", null)
    rec?.start()
    main.postDelayed({ finish(null) }, seconds * 1000L * slow)
    val started = android.os.SystemClock.elapsedRealtime()
    val total = seconds * 1000L * slow
    main.post(object : Runnable {
      override fun run() {
        if (finished) return
        onProgress(((android.os.SystemClock.elapsedRealtime() - started) * 90 / total).toInt().coerceAtMost(90))
        main.postDelayed(this, 200)
      }
    })
  }

  /** Percepat rekaman lambat kembali ke kecepatan asli, lalu gabungkan audio. */
  private fun retime(src: File, dst: File, audio: File?) {
    val mux = MediaMuxer(dst.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    val inputs = listOfNotNull(src to slow, audio?.let { it to 1 }).map { (f, div) ->
      val ex = MediaExtractor().apply { setDataSource(f.path); selectTrack(0) }
      Triple(ex, mux.addTrack(ex.getTrackFormat(0)), div)
    }
    mux.start()
    val buf = ByteBuffer.allocate(8 shl 20)
    val info = MediaCodec.BufferInfo()
    for ((ex, track, div) in inputs) {
      var first = -1L
      while (true) {
        val n = ex.readSampleData(buf, 0)
        if (n < 0) break
        if (first < 0) first = ex.sampleTime
        val key = if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
        info.set(0, n, (ex.sampleTime - first) / div, key)
        mux.writeSampleData(track, buf, info)
        ex.advance()
      }
      ex.release()
    }
    mux.stop(); mux.release()
  }

  fun finish(error: String?) {
    if (finished) return
    finished = true
    main.removeCallbacksAndMessages(null)
    var msg = error
    try { if (recording) rec?.stop() } catch (e: Exception) { msg = msg ?: "Gagal: ${e.message}" }
    web?.destroy(); screen?.dismiss(); display?.release(); rec?.release()
    val failed = msg
    if (failed != null) done(failed)
    else onProgress(95)
    if (failed == null) Gallery.saveAsync(act, {
      if (slow > 1) File(act.cacheDir, "smooth.mp4").also { retime(file, it, null) } else file
    }, done)
  }
}
