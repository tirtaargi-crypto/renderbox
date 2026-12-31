package com.renderkode

import android.app.Activity
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Custom splash: full gold artwork, upright, with the original entrance sequence restored. */
object Splash {
  fun show(act: Activity) {
    val logo = ImageView(act).apply {
      setImageResource(R.drawable.icon)
      scaleType = ImageView.ScaleType.FIT_CENTER
      alpha = 0f
      scaleX = 0.72f
      scaleY = 0.72f
      translationY = Ui.dp(act, 18).toFloat()
      rotation = 0f
      adjustViewBounds = true
    }
    val title = TextView(act).apply {
      text = "RenderKode"
      setTextSize(TypedValue.COMPLEX_UNIT_DIP, 34f)
      setTextColor(Ui.TEXT)
      typeface = resources.getFont(R.font.poppins_bold)
      maxLines = 1
      alpha = 0f
      translationY = Ui.dp(act, 10).toFloat()
    }
    val row = LinearLayout(act).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER
      clipChildren = false
      clipToPadding = false
      addView(logo, LinearLayout.LayoutParams(Ui.dp(act, 148), Ui.dp(act, 148)))
      addView(title, LinearLayout.LayoutParams(-2, -2).apply {
        topMargin = Ui.dp(act, 18)
      })
    }
    val cover = FrameLayout(act).apply {
      background = Ui.halftone(act)
      isClickable = true
      clipChildren = false
      clipToPadding = false
      addView(row, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
      alpha = 1f
    }
    act.addContentView(cover, ViewGroup.LayoutParams(-1, -1))

    cover.post {
      logo.animate()
        .alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
        .setDuration(620)
        .setInterpolator(OvershootInterpolator(0.85f))
        .withEndAction {
          title.animate()
            .alpha(1f).translationY(0f)
            .setDuration(420)
            .setInterpolator(DecelerateInterpolator(1.8f))
            .withEndAction {
              // Brief hold, then fade the complete custom splash away.
              cover.animate().alpha(0f).setStartDelay(900).setDuration(360)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction { (cover.parent as? ViewGroup)?.removeView(cover) }
                .start()
            }.start()
        }.start()
    }
  }
}
