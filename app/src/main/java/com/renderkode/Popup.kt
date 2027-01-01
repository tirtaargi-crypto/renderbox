package com.renderkode

import android.app.Activity
import android.app.Dialog
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.Window
import android.widget.*

/** Satu gaya popup untuk seluruh app: judul pendek, satu penjelasan, tombol jelas. */
object Popup {
  class Action(val label: String, val primary: Boolean = false, val keepOpen: Boolean = false, val run: () -> Unit = {})
  class Handle(val dialog: Dialog, private val body: TextView) {
    fun text(t: String) { body.text = t }
    fun dismiss() = dialog.dismiss()
  }

  fun show(a: Activity, title: String, message: String = "", detail: String = "", input: View? = null,
           cancelable: Boolean = true, actions: List<Action> = emptyList()): Handle {
    fun d(v: Int) = Ui.dp(a, v)
    val dialog = Dialog(a)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dialog.setCancelable(cancelable)
    fun label(t: String, size: Float, color: Int, font: Int) = TextView(a).apply {
      text = t; textSize = size; setTextColor(color); typeface = a.resources.getFont(font)
    }
    val root = LinearLayout(a).apply {
      orientation = LinearLayout.VERTICAL; background = Ui.box(a, Ui.BG); setPadding(d(20), d(18), d(20), d(14))
    }
    fun put(v: View, top: Int, height: Int = -2) =
      root.addView(v, LinearLayout.LayoutParams(-1, height).apply { topMargin = d(top) })
    put(label(title, 18f, Ui.TEXT, R.font.poppins_bold), 0)
    val body = label(message, 14f, Ui.MUTED, R.font.poppins_medium)
    if (message.isNotEmpty()) put(body, 8)
    if (input != null) put(input, 12)
    if (detail.isNotEmpty()) {
      val log = label(detail, 11f, Ui.MUTED, R.font.poppins_medium).apply {
        typeface = Typeface.MONOSPACE; setTextIsSelectable(true); setPadding(d(10), d(8), d(10), d(8))
      }
      val scroll = ScrollView(a).apply { background = Ui.box(a, Ui.SURFACE); addView(log); visibility = View.GONE }
      val toggle = label("Lihat log", 13f, Ui.ACCENT, R.font.poppins_medium).apply { setPadding(0, d(8), 0, d(4)) }
      toggle.setOnClickListener {
        val open = scroll.visibility != View.VISIBLE
        scroll.visibility = if (open) View.VISIBLE else View.GONE
        toggle.text = if (open) "Sembunyikan log" else "Lihat log"
      }
      put(toggle, 6); put(scroll, 2, d(180))
    }
    actions.forEachIndexed { i, x ->
      val button = Ui.button(a, x.label, if (x.primary) Ui.ACCENT else Ui.SURFACE) {
        if (!x.keepOpen) dialog.dismiss()
        x.run()
      }
      put(button, if (i == 0) 16 else 8, d(44))
    }
    dialog.setContentView(ScrollView(a).apply { addView(root) })
    dialog.window?.setBackgroundDrawable(ColorDrawable(0))
    dialog.show()
    dialog.window?.setLayout((a.resources.displayMetrics.widthPixels * 0.88f).toInt(), -2)
    return Handle(dialog, body)
  }
}
