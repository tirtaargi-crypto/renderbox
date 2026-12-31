package com.renderkode

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.widget.*

object Ui {
  const val BG = 0xFF101418.toInt()
  const val SURFACE = 0xFF1A2027.toInt()
  const val TEXT = 0xFFE8EDF2.toInt()
  const val MUTED = 0xFF8A96A3.toInt()
  const val ACCENT = 0xFFFF4D4F.toInt()

  fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

  fun box(c: Context, color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(c, 10).toFloat() }

  fun button(c: Context, label: String, color: Int = SURFACE, onClick: () -> Unit) = Button(c).apply {
    text = label; isAllCaps = false; typeface = c.resources.getFont(R.font.poppins_medium); textSize = 13f; setTextColor(TEXT); background = box(c, color)
    stateListAnimator = null; setOnClickListener { onClick() }
  }

  fun row(c: Context, views: List<android.view.View>) = LinearLayout(c).apply {
    views.forEach { addView(it, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3)) }) }
  }

  /** Tombol yang berganti pilihan tiap diketuk. */
  class Choice(c: Context, private val options: List<String>) {
    var index = 0; private set
    val value get() = options[index]
    val view: Button = button(c, options[0]) { index = (index + 1) % options.size; view.text = value }
  }
}
