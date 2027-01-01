package com.renderkode

import android.app.Activity
import android.content.*
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import android.view.Gravity
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Key berlaku per HP. APK hanya menyimpan kunci publik, jadi tidak bisa dipakai membuat key. */
object License {
  private const val FREE_URL = "https://renderkode-key.renderkode-a22c58.workers.dev/gratis"
  private const val TIKTOK = "dnreywn_"
  private const val PUBLIC_KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEJLlqlfMJUWZkREzOITWcJ+07HxTrYV6KU8txX213Y/oDjqdqMeQvBXziyd+BNl+QdJ+i7XuSADLk6QxgLXS8RA=="

  fun deviceId(c: Context): String {
    val raw = Settings.Secure.getString(c.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
    return MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).take(6).joinToString("") { "%02X".format(it) }
  }

  /** Format key: TANGGAL.TANDATANGAN, waktu UTC yyyyMMddHHmm (999912312359 = permanen). */
  private fun verify(c: Context, key: String): Boolean = runCatching {
    val (expiry, sign) = key.filterNot { it.isWhitespace() }.split(".")
    val now = SimpleDateFormat("yyyyMMddHHmm", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
    val public = KeyFactory.getInstance("EC")
      .generatePublic(X509EncodedKeySpec(Base64.decode(PUBLIC_KEY, Base64.DEFAULT)))
    Signature.getInstance("SHA256withECDSA").run {
      initVerify(public)
      update("RK1|${deviceId(c)}|$expiry".toByteArray())
      verify(Base64.decode(sign, Base64.URL_SAFE))
    } && expiry.length == 12 && now <= expiry
  }.getOrDefault(false)

  private fun prefs(c: Context) = c.getSharedPreferences("license", 0)

  fun valid(c: Context): Boolean {
    val now = System.currentTimeMillis()
    // jam HP dimundurkan lebih dari 10 menit: kunci lagi
    if (now + 600_000L < prefs(c).getLong("seen", 0L)) return false
    val ok = verify(c, prefs(c).getString("key", "").orEmpty())
    if (ok) prefs(c).edit().putLong("seen", maxOf(now, prefs(c).getLong("seen", 0L))).apply()
    return ok
  }

  /** (true, key) kalau berhasil, (false, alasan) kalau ditolak server. */
  private fun claim(id: String): Pair<Boolean, String> {
    val c = URL(FREE_URL).openConnection() as HttpURLConnection
    try {
      c.requestMethod = "POST"; c.doOutput = true
      c.connectTimeout = 15_000; c.readTimeout = 15_000
      c.setRequestProperty("Content-Type", "application/json")
      c.outputStream.use { it.write(JSONObject().put("id", id).toString().toByteArray()) }
      val ok = c.responseCode == 200
      val body = JSONObject((if (ok) c.inputStream else c.errorStream).bufferedReader().use { it.readText() })
      return ok to body.getString(if (ok) "key" else "error")
    } finally { c.disconnect() }
  }

  fun lockScreen(a: Activity) {
    fun d(v: Int) = Ui.dp(a, v)
    val id = deviceId(a)
    fun label(t: String, size: Float, color: Int) = TextView(a).apply {
      text = t; textSize = size; setTextColor(color); gravity = Gravity.CENTER
      typeface = resources.getFont(if (size > 18f) R.font.poppins_bold else R.font.poppins_medium)
    }
    val input = EditText(a).apply {
      hint = "Tempel key di sini"; setTextColor(Ui.TEXT); setHintTextColor(Ui.MUTED); textSize = 13f
      background = Ui.box(a, Ui.SURFACE); setPadding(d(14), d(12), d(14), d(12)); maxLines = 2
    }
    fun copyId() {
      a.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("ID", id))
      Toast.makeText(a, "ID disalin", Toast.LENGTH_SHORT).show()
    }
    val root = LinearLayout(a).apply {
      orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(d(20), d(12), d(20), d(12))
    }
    fun put(v: android.view.View, top: Int, height: Int = -2) =
      root.addView(v, LinearLayout.LayoutParams(-1, height).apply { topMargin = d(top) })
    put(label("RenderKode", 26f, Ui.TEXT), 0)
    put(label("Masukkan key untuk memakai aplikasi", 14f, Ui.MUTED), 4)
    put(label("ID perangkat: $id\nKetuk untuk salin", 14f, Ui.ACCENT).apply { setOnClickListener { copyId() } }, 12)
    put(input, 12)
    put(Ui.button(a, "Aktifkan", Ui.ACCENT) {
      val key = input.text.toString().trim()
      if (verify(a, key)) {
        val now = System.currentTimeMillis()
        prefs(a).edit().putString("key", key).putLong("seen", maxOf(now, prefs(a).getLong("seen", 0L))).apply()
        a.recreate()
      } else Toast.makeText(a, "Key salah, kedaluwarsa, atau untuk HP lain", Toast.LENGTH_LONG).show()
    }, 10, d(48))
    fun open(url: String) = runCatching { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.isSuccess
    fun copy(pesan: String) =
      a.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("pesan", pesan))
    fun toast(t: String) = Toast.makeText(a, t, Toast.LENGTH_LONG).show()
    fun tiktok(pesan: String) {
      copy(pesan)
      toast("Pesan disalin. Di TikTok, tekan Pesan lalu tempel.")
      if (!open("https://www.tiktok.com/@$TIKTOK")) toast("TikTok: @$TIKTOK. Pesan sudah disalin.")
    }
    fun send(pesan: String) {
      copy(pesan)
      // Telegram belum terpasang: pindah ke TikTok
      if (open("tg://resolve?domain=SyrDanz&text=${Uri.encode(pesan)}")) toast("Kalau chat kosong, tempel saja.")
      else tiktok(pesan)
    }
    fun order(paket: String) = "Halo kak, saya mau beli key RenderKode.\nPaket: $paket\nID perangkat: $id"
    val daftarPaket = listOf("1 hari" to "2k", "10 hari" to "5k", "30 hari" to "10k", "Permanen" to "20k")
    put(label("Beli key di owner", 18f, Ui.TEXT), 14)
    put(Ui.button(a, "Pilih key (mulai 2k)", Ui.ACCENT) {
      Popup.show(a, "Pilih paket", "Setelah dipilih, chat ke owner terbuka.",
        actions = daftarPaket.map { (lama, harga) ->
          Popup.Action("$lama  •  $harga") { send(order("$lama, harga $harga")) }
        })
    }, 6, d(48))
    // logo diambil dari aplikasi TikTok yang terpasang di HP
    fun withLogo(button: Button) = button.apply {
      val icon = listOf("com.ss.android.ugc.trill", "com.zhiliaoapp.musically")
        .firstNotNullOfOrNull { runCatching { a.packageManager.getApplicationIcon(it) }.getOrNull() }
      if (icon != null) {
        icon.setBounds(0, 0, d(24), d(24))
        setCompoundDrawables(icon, null, null, null); setPadding(d(14), 0, d(14), 0)
      }
    }
    put(label("Telegram tidak bisa?", 13f, Ui.MUTED), 8)
    put(withLogo(Ui.button(a, "Chat lewat TikTok") {
      Popup.show(a, "Pilih paket", "Setelah dipilih, pesan disalin dan TikTok terbuka.",
        actions = daftarPaket.map { (lama, harga) ->
          Popup.Action("$lama  •  $harga") { tiktok(order("$lama, harga $harga")) }
        })
    }), 6, d(46))
    var asking = false
    // server mencatat ID perangkat, jadi hapus data atau install ulang tidak memberi key baru
    fun showFree() {
      if (asking) return
      asking = true
      toast("Mengambil key...")
      Thread {
        val result = runCatching { claim(id) }
        a.runOnUiThread {
          asking = false
          if (a.isFinishing) return@runOnUiThread
          result.onSuccess { (ok, value) ->
            if (!ok) Popup.show(a, "Key gratis tidak tersedia", value, actions = listOf(Popup.Action("Tutup")))
            else Popup.show(a, "Key gratis kamu", "$value\n\nBerlaku 24 jam sejak diambil. Hanya 1 kali.", actions = listOf(
              Popup.Action("Salin key", primary = true) {
                copy(value)
                input.setText(value)
                toast("Key disalin dan sudah ditempel. Tekan Aktifkan.")
              }))
          }.onFailure { toast("Gagal menghubungi server. Cek internet lalu coba lagi.") }
        }
      }.start()
    }
    // subunlock: key muncul sendiri setelah pengguna kembali dari TikTok
    root.viewTreeObserver.addOnWindowFocusChangeListener { focus ->
      val since = prefs(a).getLong("followAt", 0L)
      if (focus && since != 0L && System.currentTimeMillis() - since >= 5_000L) {
        prefs(a).edit().remove("followAt").putBoolean("followed", true).apply()
        showFree()
      }
    }
    put(label("Key gratis 1 hari, 1x per HP.\nFollow lalu kembali ke sini.", 13f, Ui.MUTED), 16)
    put(withLogo(Ui.button(a, "Follow @$TIKTOK & ambil key") {
      if (prefs(a).getBoolean("followed", false)) showFree()
      else {
        prefs(a).edit().putLong("followAt", System.currentTimeMillis()).apply()
        if (!open("https://www.tiktok.com/@$TIKTOK")) {
          prefs(a).edit().remove("followAt").apply()
          toast("Tidak bisa membuka TikTok")
        }
      }
    }), 6, d(46))
    a.setContentView(ScrollView(a).apply {
      isFillViewport = true; fitsSystemWindows = true; background = Ui.halftone(a); addView(root)
    })
  }
}
