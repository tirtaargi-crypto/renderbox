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

  fun button(c: Context, label: String, color: Int = SURFACE, onClick: () -> Unit) = Button(c).apply {
    text = label; isAllCaps = false; maxLines = 1; minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
    typeface = c.resources.getFont(if (color == ACCENT) R.font.poppins_bold else R.font.poppins_medium)
    setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, if (color == ACCENT) 16f else 13f)
    setPadding(dp(c, 8), 0, dp(c, 8), 0); includeFontPadding = false; gravity = android.view.Gravity.CENTER
    ellipsize = android.text.TextUtils.TruncateAt.END
    setTextColor(if (color == ACCENT) BG else TEXT); background = ripple(c, color, if (color == ACCENT) 26 else 10)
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
