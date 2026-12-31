package com.renderkode

import android.app.Activity
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Splash kustom dengan logo tetap tegak dan animasi halus tanpa efek miring. */
object Splash {
  fun show(act: Activity) {
    val logo = ImageView(act).apply {
      setImageResource(R.drawable.icon)
      scaleType = ImageView.ScaleType.FIT_CENTER
      alpha = 0f
      scaleX = 0.94f
      scaleY = 0.94f
    }
    val title = TextView(act).apply {
      text = "RenderKode"
      setTextSize(TypedValue.COMPLEX_UNIT_DIP, 34f)
      setTextColor(Ui.TEXT)
      typeface = resources.getFont(R.font.poppins_bold)
      maxLines = 1
      alpha = 0f
    }
    val row = LinearLayout(act).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      clipChildren = false
      addView(logo, LinearLayout.LayoutParams(Ui.dp(act, 72), Ui.dp(act, 72)))
      addView(title, LinearLayout.LayoutParams(-2, -2).apply {
        leftMargin = Ui.dp(act, 12)
      })
    }
    val cover = FrameLayout(act).apply {
      background = Ui.halftone(act)
      isClickable = true
      addView(row, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
      alpha = 1f
    }
    act.addContentView(cover, ViewGroup.LayoutParams(-1, -1))

    cover.post {
      val smooth = DecelerateInterpolator(1.7f)
      logo.animate()
        .alpha(1f).scaleX(1f).scaleY(1f)
        .setDuration(420).setInterpolator(smooth)
        .withEndAction {
          title.animate().alpha(1f).setDuration(320).setInterpolator(smooth)
            .withEndAction {
              cover.animate().alpha(0f).setStartDelay(700).setDuration(280)
                .withEndAction { (cover.parent as? ViewGroup)?.removeView(cover) }
                .start()
            }.start()
        }.start()
    }
  }
}
