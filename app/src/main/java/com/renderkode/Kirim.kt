package com.renderkode

import android.app.Activity
import android.content.*
import android.net.Uri
import android.widget.Toast
import java.io.File

/** Kirim file + prompt langsung ke aplikasi ChatGPT / Claude. */
object Kirim {
  const val CHATGPT = "com.openai.chatgpt"
  const val CLAUDE = "com.anthropic.claude"

  private val ATURAN = """Tolong perbaiki file terlampir supaya bisa dirender jadi video di APK Android "RenderKode", tanpa menurunkan kualitas visual, resolusi, fps, durasi, atau menghapus adegan.
Repo GitHub RenderKode (kode sumber aplikasi): https://github.com/tirtaargi-crypto/renderbox.git
Kalau ragu soal cara kerja renderer atau engine, cek kode di repo itu (engine toon3d ada di app/src/main/assets/toon3d/). Kalau repo tidak bisa kamu buka, bilang terus terang, jangan menebak isinya, dan ikuti aturan di bawah.
Format yang didukung:
- ZIP berisi index.html, main.py, main.cpp, build.py (mode Cloud, menghasilkan MP4), atau film.js (engine toon3d: rig.js, fx.js, stage.js, opsional rig2.js di folder yang sama atau engine/).
- Blender (mode Cloud): file .blend atau skrip .py dengan `import bpy` yang menyusun scene dan kamera (Blender 4.5 LTS).
- HTML/JS: animasi pakai requestAnimationFrame atau setTimeout; sisi pendek layar 360 px. Jika perlu memuat dulu: set window.__wait=1 lalu document.title='READY' (atau 'ERR:pesan').
- Python: def draw(ctx,t,w,h) (ctx = canvas 2D), atau skrip yang menyimpan PNG ke os.environ['OUT'].
- C++: void draw(uint32_t* px,int w,int h,float t).
- Durasi maks 300 detik, zip maks 50 MB.
Balas dengan file lengkap yang sudah diperbaiki (bukan potongan) dan jelaskan singkat dalam bahasa Indonesia apa yang diubah."""

  fun prompt() = ATURAN + if (Diagnosa.catatan.isEmpty()) "" else "\n\nCatatan error terakhir:\n" + Diagnosa.catatan

  fun send(a: Activity, pkg: String, code: String, uri: Uri?, name: String) {
    try {
      val dir = File(a.cacheDir, "ai").apply { deleteRecursively(); mkdirs() }
      val file = when {
        code.isNotBlank() -> File(dir, "kode.txt").apply { writeText(code) }
        uri != null -> File(dir, File(name.ifBlank { "file.txt" }).name).also { f ->
          a.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { i.copyTo(it) } }
        }
        else -> return toast(a, "Isi kode atau pilih file dulu")
      }
      val link = androidx.core.content.FileProvider.getUriForFile(a, "${a.packageName}.files", file)
      val text = prompt()
      // cadangan: sebagian aplikasi mengabaikan teks saat menerima file
      a.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("prompt", text))
      val intent = Intent(Intent.ACTION_SEND).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        .setType(if (file.extension.equals("zip", true)) "application/zip" else "text/plain")
        .putExtra(Intent.EXTRA_STREAM, link).putExtra(Intent.EXTRA_TEXT, text)
      intent.clipData = ClipData.newRawUri("file", link)
      toast(a, "Prompt sudah disalin")
      try { a.startActivity(Intent(intent).setPackage(pkg)) }
      catch (e: ActivityNotFoundException) {
        toast(a, "Pilih aplikasi tujuan. Prompt sudah disalin.")
        a.startActivity(Intent.createChooser(intent, "Kirim ke"))
      }
    } catch (e: Exception) { toast(a, "Gagal kirim: ${e.message}") }
  }

  private fun toast(a: Activity, s: String) = Toast.makeText(a, s, Toast.LENGTH_LONG).show()

  /** Logo diambil dari aplikasi yang terpasang di HP. */
  fun button(a: Activity, label: String, pkg: String, click: () -> Unit) = Ui.button(a, label, onClick = click).apply {
    runCatching {
      val icon = a.packageManager.getApplicationIcon(pkg)
      val s = Ui.dp(a, 24); icon.setBounds(0, 0, s, s)
      setCompoundDrawables(icon, null, null, null)
      setPadding(Ui.dp(a, 10), 0, Ui.dp(a, 6), 0)
    }
  }
}
