package com.renderkode

import android.content.Context
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

const val BASE = "https://appassets.androidplatform.net"

object Project {
  fun dir(c: Context) = File(c.filesDir, "work")
  private var dirCache: File? = null
  private fun reset(c: Context) = dir(c).apply { deleteRecursively(); mkdirs(); dirCache = this }

  /** Ekstrak zip, kembalikan URL index.html */
  fun fromZip(c: Context, input: InputStream): String {
    val root = reset(c)
    val prefix = root.canonicalPath + File.separator
    ZipInputStream(input).use { z ->
      generateSequence { z.nextEntry }.filterNot { it.isDirectory }.forEach {
        val f = File(root, it.name)
        require(f.canonicalPath.startsWith(prefix)) { "Zip berbahaya" }
        f.parentFile!!.mkdirs()
        f.outputStream().use { out -> z.copyTo(out) }
      }
    }
    val film = root.walkTopDown().firstOrNull { it.name == "film.js" }
    if (film != null) {
      val d = film.parentFile!!
      fun asset(n: String) = c.assets.open("toon3d/$n").use { it.readBytes() }
      fun copy(n: String) { val f = File(d, n); if (!f.exists()) f.writeBytes(asset(n)) }
      listOf("rig.js", "fx.js", "stage.js").forEach { copy(it) }
      if ("'street'" in film.readText()) listOf("street.jpg", "street_t.png").forEach { copy(it) }
      // suara bawaan hanya untuk film toon3d asli
      if (film.readText().trim() == String(asset("film.js")).trim()) copy("audio.m4a")
      val index = File(d, "index.html")
      if (!index.exists()) {
        val engine = listOf("rig.js", "fx.js", "stage.js")
        val others = d.listFiles().orEmpty().map { it.name }.filter { it.endsWith(".js") && it !in engine && it != "film.js" }.sorted()
        val tags = (engine + others + "film.js").joinToString("") { "<script src=\"$it\"></script>" }
        index.writeText(String(asset("index.html")).replace("<!--SCRIPTS-->", tags))
      }
      return "$BASE/work/" + File(d, "index.html").relativeTo(root).invariantSeparatorsPath + "?auto=1"
    }
    val index = root.walkTopDown().filter { it.name == "index.html" }
      .minByOrNull { it.path.length } ?: error("index.html tidak ada di zip")
    return "$BASE/work/" + index.relativeTo(root).invariantSeparatorsPath
  }

  fun fromCode(c: Context, code: String, name: String, seconds: Int = 10): String {
    val t = code.trimStart()
    val ext = name.substringAfterLast('.', "").lowercase()
    reset(c)
    if (Extra.isShader(code, ext) || Extra.isShowOnly(code, ext)) {
      File(dirCache!!, "source.txt").writeText(code)
      val page = if (Extra.isShader(code, ext)) Extra.SHADER else Extra.TYPING
      File(dirCache!!, "index.html").writeText("<meta charset=\"utf-8\">" + page)
      return "$BASE/work/index.html?d=$seconds"
    }
    val html = when {
      ext == "html" || t.startsWith("<") -> code
      ext in listOf("cpp", "cc", "c") || "void draw(" in code -> cpp(code)
      ext == "py" || "def draw(" in code -> python(code)
      ext == "css" || (ext == "" && Regex("^[.#@:\\w*][^\\n;=()]*\\{").containsMatchIn(t)) ->
        "<style>body{margin:0;height:100vh;display:grid;place-items:center;background:#000}$code</style><div class=\"box\"></div>"
      else -> js(code)
    }
    File(dirCache!!, "index.html").writeText("<meta charset=\"utf-8\">" + html)
    return "$BASE/work/index.html"
  }

  private fun js(code: String) = """
<style>body{margin:0;overflow:hidden;background:#000}</style>
<script type="importmap">{"imports":{"three":"$BASE/assets/three/three.module.js"}}</script>
<script type="module">
${if (Regex("from\\s+['\"]three['\"]").containsMatchIn(code)) "" else "import * as THREE from 'three';"}
$code
</script>"""

  // C++: user menulis void draw(uint32_t* px, int w, int h, float t), warna 0xAABBGGRR
  private fun cpp(code: String): String {
    File(dirCache!!, "main.cpp").writeText("#include <cstdint>\n#include <cmath>\n#include <vector>\n" + code +
      "\nextern \"C\" uint32_t* frame(int w,int h,float t){static std::vector<uint32_t> v;v.resize(w*h);draw(v.data(),w,h,t);return v.data();}\n")
    return """
<style>body{margin:0;background:#000}canvas{width:100vw;height:100vh}</style><canvas id="c"></canvas>
<script>window.__wait=1</script>
<script type="module">
try{
 const {runClang}=await import('https://cdn.jsdelivr.net/npm/@yowasp/clang@21.1.4-3/gen/bundle.js');
 const {WASI}=await import('https://cdn.jsdelivr.net/npm/@bjorn3/browser_wasi_shim@0.4.1/+esm');
 const src=await (await fetch('main.cpp')).text();
 let log='';const dec=new TextDecoder();
 let out;
 try{out=await runClang(['clang++','main.cpp','-O2','-fno-exceptions','-mexec-model=reactor','-Wl,--export=frame','-o','a.wasm'],
   {'main.cpp':src},{stderr:b=>{if(b)log+=dec.decode(b)}})}catch(e){throw new Error(log||e.message)}
 const wasi=new WASI([],[],[]);
 const {instance}=await WebAssembly.instantiate(out['a.wasm'],{wasi_snapshot_preview1:wasi.wasiImport});
 wasi.initialize(instance);
 const c=document.getElementById('c');c.width=innerWidth*devicePixelRatio;c.height=innerHeight*devicePixelRatio;
 const x=c.getContext('2d'),w=c.width,h=c.height;let start;
 function loop(n){start??=n;const p=instance.exports.frame(w,h,(n-start)/1000);
  x.putImageData(new ImageData(new Uint8ClampedArray(instance.exports.memory.buffer,p,w*h*4),w,h),0,0);requestAnimationFrame(loop)}
 document.title='READY';requestAnimationFrame(loop);
}catch(e){document.title='ERR:'+String(e.message).slice(0,300)}
</script>"""
  }

  // Python: user menulis def draw(ctx, t, w, h)
  private fun python(code: String): String {
    val safe = code.replace("\\", "\\\\").replace("`", "\\`").replace("\${", "\\\${")
    return """
<style>body{margin:0;background:#000}canvas{width:100vw;height:100vh}</style><canvas id="c"></canvas>
<script src="https://cdn.jsdelivr.net/pyodide/v0.28.3/full/pyodide.js"></script>
<script>window.__wait=1;
(async()=>{try{
 const c=document.getElementById('c');c.width=innerWidth*devicePixelRatio;c.height=innerHeight*devicePixelRatio;
 const x=c.getContext('2d'), py=await loadPyodide(), src=`$safe`;
 await py.loadPackagesFromImports(src); await py.runPythonAsync(src);
 const draw=py.globals.get('draw'); let start;
 function loop(n){start??=n;draw(x,(n-start)/1000,c.width,c.height);requestAnimationFrame(loop)}
 document.title='READY';requestAnimationFrame(loop);
}catch(e){document.title='ERR:'+e.message.slice(-200)}})();
</script>"""
  }
}

data class Output(val width: Int, val height: Int, val fps: Int)
