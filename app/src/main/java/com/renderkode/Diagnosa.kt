package com.renderkode

/** Ubah pesan error jadi catatan perbaikan berbahasa Indonesia. */
object Diagnosa {
  val log = java.util.Collections.synchronizedList(mutableListOf<String>())
  var catatan = ""
  var actionsUrl = ""  // halaman log GitHub Actions dari render cloud yang gagal
  fun add(s: String) { if (log.size < 40) log.add(s.take(400)) }

  private val RULES = listOf(
    "resolve host|UnknownHost|Unable to connect|failed to connect|Connection reset|Software caused" to
      ("HP tidak tersambung ke GitHub" to "Cek internet. Matikan VPN atau DNS pribadi, lalu coba lagi."),
    "GitHub menolak|Gagal pasang workflow|Aktifkan Actions" to
      ("GitHub menolak akses" to "Sambungkan ulang dengan token baru (izin repo dan workflow), lalu pastikan tab Actions aktif."),
    "tekstur tidak ada" to ("Tekstur Blender tidak ikut" to "Di Blender: File > External Data > Pack Resources, simpan, lalu zip lagi."),
    "tidak punya kamera" to ("Scene tanpa kamera" to "Tambahkan kamera dan jadikan kamera aktif."),
    "50 MB" to ("File lebih dari 50 MB" to "Kecilkan atau buang aset yang tidak dipakai."),
    "ModuleNotFoundError|No module named" to ("Library Python tidak ada" to "Mode Cloud: tulis di requirements.txt. Mode HP hanya numpy dan pillow."),
    "is not defined|ReferenceError" to ("Ada nama yang tidak ditemukan" to "Pastikan semua file ikut di zip dan ejaannya benar."),
    "SyntaxError|Unexpected token" to ("Ada salah ketik di kode" to "Periksa baris yang disebut di log."),
    "tidak menghasilkan PNG" to ("Skrip tidak menghasilkan gambar" to "Simpan PNG ke os.environ['OUT']."),
    "index.html tidak ada|Zip butuh" to ("Isi zip tidak dikenali" to "Perlu index.html, main.py, main.cpp, film.js, atau file Blender."),
    "WebView terlalu lama" to ("WebView perlu diperbarui" to "Perbarui Android System WebView di Play Store, atau pakai mode Cloud."),
    "OutOfMemory|MemoryError|HP tidak kuat|Encoder HP|CodecException" to
      ("HP tidak kuat" to "Tutup aplikasi lain, atau pakai mode Cloud."),
    "shader|WebGL" to ("WebGL error" to "Lihat log, atau coba mode Cloud."),
    "Gagal memuat|net::|tidak pernah siap|timed out" to ("Halaman tidak pernah siap" to "Cek internet dan pastikan halaman mengubah judul jadi READY."))

  var judul = ""
  var saran = ""

  fun buat(pesan: String, mode: String): String {
    val isi = (listOf(pesan) + synchronized(log) { log.toList() }).joinToString("\n")
    // cukup satu penyebab paling spesifik; pesan utama didahulukan daripada log
    fun cari(t: String) = RULES.firstOrNull { Regex(it.first, RegexOption.IGNORE_CASE).containsMatchIn(t) }
    val cocok = cari(pesan) ?: cari(isi)
    judul = cocok?.second?.first ?: "Render gagal"
    saran = cocok?.second?.second ?: "Penyebabnya belum dikenali. Buka log atau tanya AI."
    catatan = "RENDER GAGAL (mode $mode)\n$judul. $saran\n\nLog asli:\n${isi.takeLast(3000)}"
    return catatan
  }
}
