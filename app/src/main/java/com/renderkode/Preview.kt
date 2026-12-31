package com.renderkode

import android.app.Activity
import android.app.Dialog
import android.view.Gravity
import android.widget.*
import java.io.File

/** Layar review: putar video, geser untuk memilih frame thumbnail, lalu ekspor. */
object Preview {
  var thumbMs = 0

  fun show(act: Activity, file: File, exportVideo: () -> Unit, exportThumb: () -> Unit, share: () -> Unit) {
    val dialog = Dialog(act, android.R.style.Theme_Material_NoActionBar)
    val pad = Ui.dp(act, 12)
    val video = VideoView(act)
    val seek = SeekBar(act)
    val image = ImageView(act)
    fun pick(ms: Int) { thumbMs = ms; image.setImageBitmap(Gallery.frame(file, ms)) }
    video.setVideoPath(file.path)
    video.setOnPreparedListener {
      it.isLooping = true
      seek.max = video.duration
      pick(video.duration * 2 / 3)
      seek.progress = thumbMs
      video.start()
    }
    video.setOnClickListener { if (video.isPlaying) video.pause() else video.start() }
    seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
      override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
        if (fromUser) { video.pause(); video.seekTo(p) }
      }
      override fun onStartTrackingTouch(s: SeekBar) {}
      override fun onStopTrackingTouch(s: SeekBar) { pick(s.progress) }
    })
    val root = LinearLayout(act).apply {
      orientation = LinearLayout.VERTICAL; setBackgroundColor(Ui.BG)
      fitsSystemWindows = true
    }
    val frame = FrameLayout(act)
    frame.addView(video, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
    root.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f))
    root.addView(TextView(act).apply {
      text = "Ketuk video untuk jeda. Geser untuk pilih thumbnail."
      setTextColor(Ui.MUTED); textSize = 12f; setPadding(pad, pad, pad, 0)
    })
    root.addView(seek, LinearLayout.LayoutParams(-1, Ui.dp(act, 40)))
    root.addView(image, LinearLayout.LayoutParams(-1, Ui.dp(act, 96)))
    root.addView(Ui.row(act, listOf(Ui.button(act, "Ekspor video", Ui.ACCENT, exportVideo), Ui.button(act, "Ekspor thumbnail", onClick = exportThumb))))
    root.addView(Ui.row(act, listOf(Ui.button(act, "Bagikan", onClick = share), Ui.button(act, "Tutup") { dialog.dismiss() })))
    dialog.setContentView(root)
    dialog.show()
  }
}
