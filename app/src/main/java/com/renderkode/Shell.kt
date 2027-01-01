package com.renderkode

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Navbar bawah: Render, Riwayat, Tentang. */
object Shell {
  const val TELEGRAM = "https://t.me/SyrDanz"
  private var generation = 0

  fun telegram(act: Activity) {
    runCatching { act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TELEGRAM))) }
      .onFailure { Toast.makeText(act, "Telegram: @SyrDanz", Toast.LENGTH_LONG).show() }
  }

  /** Judul tetap di atas, isinya saja yang discroll. */
  private fun sticky(act: Activity, title: String, hint: String, content: View) = LinearLayout(act).apply {
    orientation = LinearLayout.VERTICAL
    addView(LinearLayout(act).apply {
      orientation = LinearLayout.VERTICAL; background = Ui.halftone(act); elevation = Ui.dp(act, 4).toFloat()
      setPadding(Ui.dp(act, 16), Ui.dp(act, 10), Ui.dp(act, 16), Ui.dp(act, 8))
      addView(text(act, title, 26f))
      addView(text(act, hint, 12f).apply { setTextColor(Ui.MUTED) })
    }, LinearLayout.LayoutParams(-1, -2))
    addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
  }

  fun wrap(act: Activity, render: View, open: (File) -> Unit): View {
    val body = FrameLayout(act)
    val history = page(act)
    val about = page(act)
    val refresh = SwipeRefreshLayout(act).apply {
      setColorSchemeColors(Ui.ACCENT); setProgressBackgroundColorSchemeColor(Ui.SURFACE)
      addView(SnapScroll(act).apply { isFillViewport = true; addView(history) })
    }
    refresh.setOnRefreshListener { fillHistory(act, history, open) { refresh.isRefreshing = false } }
    val pages = listOf(render,
      sticky(act, "Riwayat", "Tarik untuk muat ulang. Geser kartu untuk menghapus.", refresh),
      sticky(act, "Tentang", "RenderKode", ScrollView(act).apply { addView(about) }))
    pages.forEach { body.addView(it) }
    fillAbout(act, about)

    // floating action button
    val fabIcon = ImageView(act).apply { scaleType = ImageView.ScaleType.CENTER_INSIDE }
    val fabPlus = TextView(act).apply {
      text = "+"; textSize = 28f; gravity = Gravity.CENTER; setTextColor(Ui.BG); includeFontPadding = false
    }
    val fab = FrameLayout(act).apply {
      background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Ui.ACCENT) }
      elevation = Ui.dp(act, 8).toFloat()
      addView(fabPlus, FrameLayout.LayoutParams(-1, -1))
      addView(fabIcon, FrameLayout.LayoutParams(Ui.dp(act, 34), Ui.dp(act, 34), Gravity.CENTER))
    }
    body.addView(fab, FrameLayout.LayoutParams(Ui.dp(act, 58), Ui.dp(act, 58), Gravity.BOTTOM or Gravity.END).apply {
      setMargins(0, 0, Ui.dp(act, 18), Ui.dp(act, 18))
    })

    // bottom navigation, menempel di tepi bawah
    val names = listOf("Render", "Riwayat", "Tentang")
    val icons = listOf(R.drawable.nav_render, R.drawable.nav_history, R.drawable.nav_about)
    val panel = LinearLayout(act).apply { background = Ui.sheet(act, Ui.SURFACE); elevation = Ui.dp(act, 10).toFloat() }
    panel.setPadding(0, Ui.dp(act, 4), 0, Ui.dp(act, 4))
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
      tabs.forEachIndexed { n, tab ->
        val color = if (n == i) Ui.ACCENT else Ui.MUTED
        (tab.getChildAt(0) as ImageView).setColorFilter(color); (tab.getChildAt(1) as TextView).setTextColor(color) }
      // FAB disembunyikan di halaman Render supaya tidak menutupi tombol
      fab.visibility = if (i == 0) View.GONE else View.VISIBLE
      fabPlus.visibility = if (i == 1) View.VISIBLE else View.GONE
      fabIcon.visibility = if (i == 2) View.VISIBLE else View.GONE
      if (i == 2) fabIcon.setImageResource(R.drawable.telegram)
      fab.contentDescription = if (i == 1) "Buat video baru" else "Hubungi owner"
      fab.setOnClickListener { if (i == 1) select(0) else telegram(act) }
      if (i == 1) fillHistory(act, history, open)
    }
    tabs.forEachIndexed { i, t -> t.setOnClickListener { select(i) } }
    select(0)
    return LinearLayout(act).apply {
      orientation = LinearLayout.VERTICAL; fitsSystemWindows = true
      background = Ui.halftone(act)
      addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
      addView(panel, LinearLayout.LayoutParams(-1, -2))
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
      setOnClickListener { telegram(act) }
    })
  }

  private fun fillHistory(act: Activity, root: LinearLayout, open: (File) -> Unit, done: () -> Unit = {}) {
    val current = ++generation
    root.removeAllViews()
    val files = Gallery.history(act)
    if (files.isEmpty()) root.addView(text(act, "Belum ada render. Tekan + untuk membuat video.", 14f))
    val date = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id"))
    val slots = files.map { file ->
      val slot = FrameLayout(act)
      slot.addView(skeleton(act), FrameLayout.LayoutParams(-1, -1))
      val content = card(act).apply {
        addView(slot, LinearLayout.LayoutParams(-1, Ui.dp(act, 150)))
        addView(text(act, date.format(Date(file.lastModified())), 13f))
        addView(Ui.row(act, listOf(
          Ui.button(act, "Buka") { open(file) },
          Ui.button(act, "Hapus") { confirmDelete(act, file, root, open) })))
      }
      val swipe = SwipeCard(act) { confirmDelete(act, file, root, open) { it.restore() } }
      content.layoutParams = FrameLayout.LayoutParams(-1, -2)
      swipe.addView(content)
      root.addView(swipe, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.dp(act, 12) })
      file to slot
    }
    Thread {
      slots.forEach { (file, slot) ->
        if (current != generation) return@forEach
        val thumb = runCatching {
          Gallery.frame(file, 1000)?.let { Bitmap.createScaledBitmap(it, 480, (480 * it.height / it.width).coerceAtLeast(1), true) }
        }.getOrNull()
        act.runOnUiThread {
          if (current != generation) return@runOnUiThread
          slot.getChildAt(0)?.clearAnimation()
          slot.removeAllViews()
          slot.addView(ImageView(act).apply { setImageBitmap(thumb) }, FrameLayout.LayoutParams(-1, -1))
        }
      }
      act.runOnUiThread { done() }
    }.start()
  }

  /** [cancelled] dipanggil kalau sheet ditutup tanpa menghapus. */
  private fun confirmDelete(act: Activity, file: File, root: LinearLayout, open: (File) -> Unit, cancelled: () -> Unit = {}) {
    Popup.show(act, "Hapus render ini?", "File tidak bisa dikembalikan.", actions = listOf(
      Popup.Action("Hapus", primary = true) { file.delete(); fillHistory(act, root, open) },
      Popup.Action("Batal")), onDismiss = { cancelled() })
  }
}
