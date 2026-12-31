package com.renderkode

import android.app.Activity
import android.util.Base64
import android.view.ViewGroup
import android.webkit.*
import androidx.webkit.WebViewAssetLoader
import java.io.File

class RemotionRender(private val act: Activity, private val status: (String) -> Unit, private val done: (String) -> Unit) {
  private val file = File(act.cacheDir, "remotion.mp4")
  private var web: WebView? = null

  fun start(code: String, out: Output, seconds: Int) {
    Project.fromCode(act, "<script src=\"$BASE/assets/remotion.js\"></script>", "index.html")
    File(Project.dir(act), "comp.txt").writeText(code)
    File(Project.dir(act), "cfg.json").writeText(
      """{"width":${out.width},"height":${out.height},"fps":${out.fps},"durationInFrames":${seconds * out.fps}}""")
    file.delete()
    val loader = WebViewAssetLoader.Builder()
      .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(act))
      .addPathHandler("/work/", WebViewAssetLoader.InternalStoragePathHandler(act, Project.dir(act)))
      .build()
    val v = WebView(act)
    v.settings.javaScriptEnabled = true
    v.webViewClient = object : WebViewClient() {
      override fun shouldInterceptRequest(view: WebView, req: WebResourceRequest) =
        loader.shouldInterceptRequest(req.url)
    }
    v.addJavascriptInterface(this, "Android")
    act.addContentView(v, ViewGroup.LayoutParams(2, 2))
    web = v
    v.loadUrl("$BASE/work/index.html")
  }

  @JavascriptInterface fun progress(s: String) = act.runOnUiThread { status("Remotion: frame $s") }
  @JavascriptInterface fun chunk(data: String) = file.appendBytes(Base64.decode(data, Base64.DEFAULT))
  @JavascriptInterface fun fail(msg: String) = act.runOnUiThread { finish("Gagal: $msg") }
  @JavascriptInterface fun done() = act.runOnUiThread {
    val v = web ?: return@runOnUiThread
    web = null
    (v.parent as? ViewGroup)?.removeView(v)
    v.destroy()
    Gallery.saveAsync(act, { file }, done)
  }

  fun finish(msg: String) {
    val v = web ?: return
    web = null
    (v.parent as? ViewGroup)?.removeView(v)
    v.destroy()
    done(msg)
  }
}
