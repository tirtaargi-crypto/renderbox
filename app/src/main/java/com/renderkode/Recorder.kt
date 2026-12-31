package com.renderkode

import android.app.Activity
import android.app.Presentation
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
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
      override fun onReceivedTitle(view: WebView, title: String) {
        if (title == "READY") begin()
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
    main.postDelayed({ finish(null) }, seconds * 1000L)
  }

  fun finish(error: String?) {
    if (finished) return
    finished = true
    main.removeCallbacksAndMessages(null)
    var msg = error
    try {
      if (recording) rec?.stop()
      if (msg == null) msg = Gallery.save(act, file)
    } catch (e: Exception) { msg = "Gagal: ${e.message}" }
    web?.destroy(); screen?.dismiss(); display?.release(); rec?.release()
    done(msg ?: "Selesai")
  }
}
