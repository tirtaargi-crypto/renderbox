package com.renderkode

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.*
import android.widget.*

/** Tema ruang edit: biru tinta, teks dingin, aksen amber seperti lampu rekam. */
object Ui {
  const val BG = 0xFF171C36.toInt()
  const val SURFACE = 0xFF242B4E.toInt()
  const val TEXT = 0xFFEEF0FF.toInt()
  const val MUTED = 0xFF959DC4.toInt()
  const val ACCENT = 0xFFFFB224.toInt()

  fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

  private fun shape(c: Context, color: Int, radius: Int) =
    GradientDrawable().apply { setColor(color); cornerRadius = dp(c, radius).toFloat() }

  fun box(c: Context, color: Int): Drawable = shape(c, color, 14)
  /** Sudut membulat hanya di atas, untuk sheet dan navbar. */
  fun sheet(c: Context, color: Int): Drawable = GradientDrawable().apply {
    setColor(color); val r = dp(c, 22).toFloat()
    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
  }
  fun halftone(c: Context): Drawable = ColorDrawable(BG)

  private fun ripple(c: Context, color: Int, radius: Int) =
    RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), shape(c, color, radius), shape(c, -1, radius))

  private val ICONS = mapOf(
    "GitHub" to R.drawable.ic_github,
    "Mograph" to R.drawable.ic_mograph,
    "3D" to R.drawable.ic_cube,
    "Remotion" to R.drawable.ic_remotion,
    "C++" to R.drawable.ic_code,
    "Python" to R.drawable.ic_python,
    "Bersihkan" to R.drawable.ic_clear,
    "Hapus" to R.drawable.ic_clear,
    "Pilih file" to R.drawable.ic_file,
    "Audio" to R.drawable.ic_audio,
    "Audio ✓" to R.drawable.ic_audio,
    "Render video" to R.drawable.ic_render,
    "Batalkan" to R.drawable.ic_stop,
    "Review hasil" to R.drawable.ic_play,
    "Bagikan" to R.drawable.ic_share,
    "Catatan" to R.drawable.ic_note,
    "Buka" to R.drawable.ic_open)

  /** Teks tombol + ikon, tetap di tengah. */
  fun label(b: Button, text: String) {
    val id = ICONS[text] ?: run { b.text = text; return }
    val icon = b.context.getDrawable(id)!!.mutate()
    val s = dp(b.context, if (text == "Render video") 20 else 16)
    icon.setBounds(0, 0, s, s); icon.setTint(b.currentTextColor)
    b.text = android.text.SpannableString("\u00A0\u2002$text").apply {
      setSpan(android.text.style.ImageSpan(icon, android.text.style.ImageSpan.ALIGN_CENTER), 0, 1, 33)
    }
    b.contentDescription = text
  }

  /** Tombol premium: gradasi halus dan garis tepi tipis. */
  private fun premium(c: Context, main: Boolean): Drawable {
    val radius = if (main) 26 else 12
    val colors = if (main) intArrayOf(0xFFFFD36B.toInt(), ACCENT, 0xFFFF9A1F.toInt()) else intArrayOf(0xFF333C6B.toInt(), 0xFF222949.toInt())
    val face = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors).apply {
      cornerRadius = dp(c, radius).toFloat(); setStroke(dp(c, 1), if (main) 0x66FFFFFF else 0x2EFFFFFF)
    }
    return RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), face, shape(c, -1, radius))
  }

  fun button(c: Context, label: String, color: Int = SURFACE, onClick: () -> Unit) = Button(c).apply {
    isAllCaps = false; maxLines = 1; minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
    typeface = c.resources.getFont(if (color == ACCENT) R.font.poppins_bold else R.font.poppins_medium)
    setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, if (color == ACCENT) 16f else 13f)
    setPadding(dp(c, 8), 0, dp(c, 8), 0); includeFontPadding = false; gravity = android.view.Gravity.CENTER
    ellipsize = android.text.TextUtils.TruncateAt.END
    setTextColor(if (color == ACCENT) BG else TEXT); background = if (color == ACCENT || color == SURFACE) premium(c, color == ACCENT) else ripple(c, color, 10)
    label(this, label)
    stateListAnimator = null; setOnClickListener { onClick() }
  }

  fun row(c: Context, views: List<android.view.View>, height: Int = 42) = LinearLayout(c).apply {
    views.forEach { addView(it, LinearLayout.LayoutParams(0, dp(c, height), 1f).apply { setMargins(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3)) }) }
  }

  /** Pilihan tersegmen: semua opsi terlihat, yang aktif terang. */
  class Choice(private val c: Context, private val options: List<String>) {
    var index = 0; private set
    val value get() = options[index]
    val view = LinearLayout(c).apply { background = shape(c, SURFACE, 10); setPadding(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3)) }
    private val items = options.mapIndexed { i, o ->
      button(c, o) { select(i) }.also { it.setPadding(0, 0, 0, 0); view.addView(it, LinearLayout.LayoutParams(0, -1, 1f)) }
    }
    init { select(0) }
    fun select(i: Int) {
      index = i
      items.forEachIndexed { n, b ->
        b.setTextColor(if (n == i) BG else MUTED); b.background = ripple(c, if (n == i) TEXT else 0, 8)
        b.isSelected = n == i
      }
    }
    fun onHold(action: () -> Unit) = items.forEach { it.setOnLongClickListener { action(); true } }
  }
}
