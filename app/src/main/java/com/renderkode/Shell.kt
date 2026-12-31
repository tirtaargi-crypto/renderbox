package com.renderkode

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Navbar bawah: Render, Riwayat, Tentang. */
object Shell {
  fun wrap(act: Activity, render: View, open: (File) -> Unit): View {
    val body = FrameLayout(act)
    val history = page(act)
    val about = page(act)
    val pages = listOf(render, ScrollView(act).apply { addView(history) }, ScrollView(act).apply { addView(about) })
    pages.forEach { body.addView(it) }
    fillAbout(act, about)
    val names = listOf("Render", "Riwayat", "Tentang")
    val icons = listOf(R.drawable.nav_render, R.drawable.nav_history, R.drawable.nav_about)
    val panel = LinearLayout(act).apply { background = Ui.box(act, Ui.SURFACE) }
    panel.setPadding(Ui.dp(act, 2), Ui.dp(act, 2), Ui.dp(act, 5), Ui.dp(act, 5))
    val tabs = names.mapIndexed { i, n ->
      LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; contentDescription = n
        addView(ImageView(act).apply { setImageResource(icons[i]) }, LinearLayout.LayoutParams(Ui.dp(act, 22), Ui.dp(act, 22)))
        addView(TextView(act).apply {
          text = n; setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 11f); setTextColor(Ui.TEXT)
          typeface = resources.getFont(R.font.poppins_bold); gravity = Gravity.CENTER; includeFontPadding = false
          setPadding(0, Ui.dp(act, 3), 0, 0)
        })
        panel.addView(this, LinearLayout.LayoutParams(0, Ui.dp(act, 54), 1f))
      }
    }
    fun select(i: Int) {
      pages.forEachIndexed { n, p -> p.visibility = if (n == i) View.VISIBLE else View.GONE }
      tabs.forEachIndexed { n, t -> val tab = t as LinearLayout
        val color = if (n == i) Ui.ACCENT else Ui.MUTED
        (tab.getChildAt(0) as ImageView).setColorFilter(color); (tab.getChildAt(1) as TextView).setTextColor(color) }
      if (i == 1) fillHistory(act, history, open)
    }
    tabs.forEachIndexed { i, t -> t.setOnClickListener { select(i) } }
    select(0)
    return LinearLayout(act).apply {
      orientation = LinearLayout.VERTICAL; fitsSystemWindows = true
      background = Ui.halftone(act)
      addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
      addView(panel, LinearLayout.LayoutParams(-1, -2).apply {
        val m = Ui.dp(act, 10); setMargins(m, 0, m, m)
      })
    }
  }

  private fun page(act: Activity) = LinearLayout(act).apply {
    orientation = LinearLayout.VERTICAL
    val p = Ui.dp(act, 16); setPadding(p, p, p, p)
  }

  private fun text(act: Activity, value: String, size: Float) = TextView(act).apply {
    text = value; textSize = size; setTextColor(Ui.TEXT)
    typeface = resources.getFont(if (size > 18f) R.font.poppins_bold else R.font.poppins_medium)
    setPadding(0, Ui.dp(act, 4), 0, Ui.dp(act, 4))
  }

  private fun card(act: Activity) = page(act).apply {
    background = Ui.box(act, Ui.SURFACE)
    val p = Ui.dp(act, 14); setPadding(p, p, p, p)
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.dp(act, 12) }
  }

  private fun fillAbout(act: Activity, root: LinearLayout) {
    val version = act.packageManager.getPackageInfo(act.packageName, 0).versionName
    root.addView(text(act, "Tentang", 28f))
    root.addView(card(act).apply {
      addView(text(act, "RenderKode", 22f))
      addView(text(act, "Ubah kode jadi video MP4.", 14f))
      addView(text(act, "Versi: $version", 14f))
      addView(text(act, "Developer: danrey", 14f))
      addView(text(act, "Platform: Android", 14f))
    })
    root.addView(card(act).apply {
      orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
      addView(ImageView(act).apply { setImageResource(R.drawable.telegram) }, LinearLayout.LayoutParams(Ui.dp(act, 48), Ui.dp(act, 48)))
      addView(text(act, "  Hubungi owner\n  Telegram @SyrDanz", 14f))
      setOnClickListener {
        runCatching { act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/SyrDanz"))) }
      }
    })
  }

  private fun fillHistory(act: Activity, root: LinearLayout, open: (File) -> Unit) {
    root.removeAllViews()
    root.addView(text(act, "Riwayat", 28f))
    val files = Gallery.history(act)
    if (files.isEmpty()) root.addView(text(act, "Belum ada render.", 14f))
    val date = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id"))
    files.forEach { file ->
      root.addView(card(act).apply {
        addView(ImageView(act).apply { setImageBitmap(runCatching { Gallery.frame(file, 1000) }.getOrNull()) },
          LinearLayout.LayoutParams(-1, Ui.dp(act, 150)))
        addView(text(act, date.format(Date(file.lastModified())), 13f))
        addView(Ui.row(act, listOf(
          Ui.button(act, "Buka") { open(file) },
          Ui.button(act, "Hapus") {
            AlertDialog.Builder(act).setMessage("Hapus render ini?")
              .setPositiveButton("Hapus") { _, _ -> file.delete(); fillHistory(act, root, open) }
              .setNegativeButton("Batal", null).show()
          })))
      })
    }
  }
}
