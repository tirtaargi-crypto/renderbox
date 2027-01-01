package com.renderkode

import android.app.Activity
import android.app.Dialog
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.widget.*

/** Bottom sheet untuk seluruh app: naik dari bawah, bisa ditarik ke bawah buat menutup. */
object Popup {
  class Action(val label: String, val primary: Boolean = false, val keepOpen: Boolean = false, val run: () -> Unit = {})
  class Handle(val dialog: Dialog, private val body: TextView) {
    fun text(t: String) { body.text = t }
    fun dismiss() = dialog.dismiss()
  }

  fun show(a: Activity, title: String, message: String = "", detail: String = "", input: View? = null,
           cancelable: Boolean = true, actions: List<Action> = emptyList(), onDismiss: () -> Unit = {}): Handle {
    fun d(v: Int) = Ui.dp(a, v)
    val dialog = Dialog(a)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    dialog.setCancelable(cancelable)
    fun label(t: String, size: Float, color: Int, font: Int) = TextView(a).apply {
      text = t; textSize = size; setTextColor(color); typeface = a.resources.getFont(font)
    }
    val sheet = LinearLayout(a).apply {
      orientation = LinearLayout.VERTICAL; background = Ui.sheet(a, Ui.BG); setPadding(d(20), d(10), d(20), d(18))
    }
    // pegangan + judul jadi area tarik
    val header = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
    header.addView(View(a).apply { background = Ui.box(a, Ui.MUTED) },
      LinearLayout.LayoutParams(d(40), d(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = d(14) })
    header.addView(label(title, 18f, Ui.TEXT, R.font.poppins_bold))
    sheet.addView(header, LinearLayout.LayoutParams(-1, -2))
    var startY = 0f
    header.setOnTouchListener { _, e ->
      when (e.actionMasked) {
        MotionEvent.ACTION_DOWN -> startY = e.rawY
        MotionEvent.ACTION_MOVE -> {
          val pull = (e.rawY - startY).coerceAtLeast(0f)
          sheet.translationY = if (cancelable) pull else pull * 0.15f
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
          if (cancelable && sheet.translationY > d(90))
            sheet.animate().translationY(sheet.height.toFloat()).setDuration(160).withEndAction { dialog.dismiss() }
          else sheet.animate().translationY(0f).setDuration(160)
      }
      true
    }
    val root = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
    fun put(v: View, top: Int, height: Int = -2) =
      root.addView(v, LinearLayout.LayoutParams(-1, height).apply { topMargin = d(top) })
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
    sheet.addView(ScrollView(a).apply { addView(root) }, LinearLayout.LayoutParams(-1, -2))
    dialog.setContentView(sheet)
    dialog.setOnDismissListener { onDismiss() }
    dialog.window?.setBackgroundDrawable(ColorDrawable(0))
    dialog.window?.setGravity(Gravity.BOTTOM)
    dialog.window?.setWindowAnimations(0)
    sheet.translationY = a.resources.displayMetrics.heightPixels.toFloat()
    dialog.show()
    dialog.window?.setLayout(-1, -2)
    sheet.post {
      sheet.translationY = sheet.height.toFloat()
      sheet.animate().translationY(0f).setDuration(240)
    }
    return Handle(dialog, body)
  }
}
