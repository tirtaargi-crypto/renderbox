package com.renderkode

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.widget.ProgressBar

/** Progres berbentuk rol film: tiap kotak terisi seiring frame selesai. */
class Strip(c: Context) : ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal) {
  private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
  override fun onDraw(canvas: Canvas) {
    val n = 28
    val w = width.toFloat() / n
    val run = (android.os.SystemClock.uptimeMillis() / 60 % n).toInt()
    for (i in 0 until n) {
      val on = if (isIndeterminate) (i - run + n) % n < 4 else i < progress * n / max
      paint.color = if (on) Ui.ACCENT else Ui.SURFACE
      canvas.drawRoundRect(i * w + 2, 0f, (i + 1) * w - 2, height.toFloat(), 4f, 4f, paint)
    }
    if (isIndeterminate && isShown) postInvalidateDelayed(60)
  }
}
