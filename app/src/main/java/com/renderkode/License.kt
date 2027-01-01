package com.renderkode

import android.app.Activity
import android.content.*
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import android.view.Gravity
import android.widget.*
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
    // jam HP dimundurkan lebih dari 2 hari: kunci lagi
    if (now + 172_800_000L < prefs(c).getLong("seen", 0L)) return false
    val ok = verify(c, prefs(c).getString("key", "").orEmpty())
    if (ok) prefs(c).edit().putLong("seen", maxOf(now, prefs(c).getLong("seen", 0L))).apply()
    return ok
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
      background = Ui.box(a, Ui.SURFACE); setPadding(d(14), d(12), d(14), d(12)); maxLines = 4
    }
    fun copyId() {
      a.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("ID", id))
      Toast.makeText(a, "ID disalin", Toast.LENGTH_SHORT).show()
    }
    val root = LinearLayout(a).apply {
      orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(d(24), d(24), d(24), d(24))
    }
    fun put(v: android.view.View, top: Int, height: Int = -2) =
      root.addView(v, LinearLayout.LayoutParams(-1, height).apply { topMargin = d(top) })
    put(label("RenderKode", 26f, Ui.TEXT), 0)
    put(label("Masukkan key untuk memakai aplikasi", 14f, Ui.MUTED), 4)
    put(label("ID perangkat: $id", 16f, Ui.ACCENT).apply { setOnClickListener { copyId() } }, 24)
    put(Ui.button(a, "Salin ID") { copyId() }, 8, d(40))
    put(input, 16)
    put(Ui.button(a, "Aktifkan", Ui.ACCENT) {
      val key = input.text.toString().trim()
      if (verify(a, key)) {
        prefs(a).edit().putString("key", key).putLong("seen", System.currentTimeMillis()).apply()
        a.recreate()
      } else Toast.makeText(a, "Key salah, kedaluwarsa, atau untuk HP lain", Toast.LENGTH_LONG).show()
    }, 16, d(52))
    fun buy(paket: String) {
      copyId()
      val url = Shell.TELEGRAM + "?text=" + Uri.encode("Beli key RenderKode $paket. ID: $id")
      runCatching { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(a, "Telegram: @SyrDanz", Toast.LENGTH_LONG).show() }
    }
    put(label("Beli key di owner", 18f, Ui.TEXT), 28)
    listOf("1 hari" to "2k", "10 hari" to "5k", "30 hari" to "10k", "Permanen" to "20k").forEach { (lama, harga) ->
      put(Ui.button(a, "$lama  •  $harga") { buy("$lama ($harga)") }, 8, d(46))
    }
    a.setContentView(ScrollView(a).apply {
      isFillViewport = true; fitsSystemWindows = true; background = Ui.halftone(a); addView(root)
    })
  }
}
