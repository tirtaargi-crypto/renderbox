package com.renderkode

/** Ubah pesan error jadi catatan perbaikan berbahasa Indonesia. */
object Diagnosa {
  val log = java.util.Collections.synchronizedList(mutableListOf<String>())
  var catatan = ""
  var actionsUrl = ""  // halaman log GitHub Actions dari render cloud yang gagal
  fun add(s: String) { if (log.size < 40) log.add(s.take(400)) }

  private val RULES = listOf(
    "is not defined|ReferenceError" to ("Ada nama fungsi/variabel yang dipakai tapi tidak ditemukan." to "Pastikan semua file .js ikut di zip dan dimuat berurutan (engine dulu, film.js terakhir). Cek ejaan nama yang disebut di log."),
    "SyntaxError|Unexpected token" to ("Ada salah ketik di kode." to "Buka baris yang disebut di log: cek kurung, koma, dan tanda kutip."),
    "ModuleNotFoundError|No module named" to ("Library Python belum tersedia." to "Di mode Cloud tulis nama library di requirements.txt. Mode HP hanya punya numpy dan pillow."),
    "tidak menghasilkan PNG" to ("main.py selesai tanpa hasil." to "Simpan frame PNG ke folder os.environ['OUT'], atau hasilkan file MP4."),
    "index.html tidak ada|Zip butuh" to ("Isi zip tidak dikenali." to "Zip harus berisi index.html, main.py, main.cpp, atau film.js."),
    "Failed to fetch|Gagal memuat|net::|resolve host|timeout|timed out|tidak pernah siap" to ("Halaman tidak siap: internet putus, file hilang, atau kode macet." to "Cek internet, pastikan semua file ada di zip, dan halaman yang memakai window.__wait=1 mengubah document.title jadi READY."),
    "GitHub menolak|Gagal pasang workflow|Aktifkan Actions" to ("Masalah akses GitHub, bukan di kode animasi." to "Buat token baru dengan izin repo + workflow, sambungkan ulang, dan aktifkan tab Actions di repo renderbox."),
    "50 MB" to ("File terlalu besar." to "Perkecil gambar/audio atau hapus file yang tidak dipakai sampai zip di bawah 50 MB."),
    "OutOfMemory|MemoryError|memory|MediaRecorder|start failed|stop failed|prepare failed" to ("HP kehabisan memori atau encoder tidak kuat." to "Tutup aplikasi lain lalu coba lagi, atau pakai mode Cloud (kualitas tetap sama)."),
    "shader|WebGL|0:\\d+" to ("Shader atau WebGL error." to "Perbaiki baris GLSL yang disebut di log, atau coba mode Cloud."))

  fun buat(pesan: String, mode: String): String {
    val isi = (listOf(pesan) + synchronized(log) { log.toList() }).joinToString("\n")
    val cocok = RULES.filter { Regex(it.first, RegexOption.IGNORE_CASE).containsMatchIn(isi) }.take(3)
    catatan = buildString {
      append("RENDER GAGAL (mode $mode)\n\n")
      if (cocok.isEmpty()) append("Penyebab belum dikenali.\nPerbaiki: baca log di bawah, atau kirim ke ChatGPT / Claude.\n")
      cocok.forEachIndexed { i, r -> append("${i + 1}. Penyebab: ${r.second.first}\n   Perbaiki: ${r.second.second}\n") }
      append("\nLog asli:\n${isi.takeLast(3000)}")
    }
    return catatan
  }
}
