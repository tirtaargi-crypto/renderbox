package com.renderkode

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.widget.*

object Ui {
  const val BG = 0xFFF4F0E6.toInt()
  const val SURFACE = 0xFFFFFFFF.toInt()
  const val TEXT = 0xFF111111.toInt()
  const val MUTED = 0xFF555555.toInt()
  const val ACCENT = 0xFFE5262A.toInt()

  fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

  const val YELLOW = 0xFFFFD400.toInt()

  /** Panel manga: garis tinta tebal dengan bayangan geser. */
  fun box(c: Context, color: Int): android.graphics.drawable.Drawable {
    fun shape(fill: Int) = GradientDrawable().apply { setColor(fill); cornerRadius = dp(c, 4).toFloat(); setStroke(dp(c, 2), TEXT) }
    val d = dp(c, 3)
    return android.graphics.drawable.LayerDrawable(arrayOf(shape(TEXT), shape(color))).apply {
      setLayerInset(0, d, d, 0, 0); setLayerInset(1, 0, 0, d, d)
    }
  }

  /** Latar kertas dengan titik screentone. */
  fun halftone(c: Context): android.graphics.drawable.Drawable {
    val s = dp(c, 9)
    val bmp = android.graphics.Bitmap.createBitmap(s, s, android.graphics.Bitmap.Config.ARGB_8888)
    bmp.eraseColor(BG)
    android.graphics.Canvas(bmp).drawCircle(s / 2f, s / 2f, s / 8f, android.graphics.Paint(1).apply { color = 0x30000000 })
    return android.graphics.drawable.BitmapDrawable(c.resources, bmp).apply {
      setTileModeXY(android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)
    }
  }

  fun button(c: Context, label: String, color: Int = SURFACE, onClick: () -> Unit) = Button(c).apply {
    text = label; isAllCaps = false; typeface = c.resources.getFont(R.font.poppins_bold); maxLines = 1; minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
    setPadding(dp(c, 4), 0, dp(c, 4), 0)
    setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 13f); includeFontPadding = false; gravity = android.view.Gravity.CENTER
    ellipsize = android.text.TextUtils.TruncateAt.END
    setTextColor(if (color == ACCENT) SURFACE else TEXT); background = box(c, color)
    stateListAnimator = null; setOnClickListener { onClick() }
  }

  fun row(c: Context, views: List<android.view.View>) = LinearLayout(c).apply {
    views.forEach { addView(it, LinearLayout.LayoutParams(0, dp(c, 48), 1f).apply { setMargins(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3)) }) }
  }

  /** Tombol yang berganti pilihan tiap diketuk. */
  class Choice(c: Context, private val options: List<String>) {
    var index = 0; private set
    val value get() = options[index]
    val view: Button = button(c, options[0]) { index = (index + 1) % options.size; view.text = value }
  }
}
