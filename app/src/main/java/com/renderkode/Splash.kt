package com.renderkode

import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Rect
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.*
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/** Logo membal elastis, bergeser ke kiri sambil tulisan RenderKode terbuka. */
object Splash {
  private val elastic = TimeInterpolator { t ->
    (2.0.pow(-10.0 * t) * sin((t - 0.075) * 2 * PI / 0.3) + 1).toFloat()
  }

  fun show(act: Activity) {
    val logo = ImageView(act).apply { setImageResource(R.drawable.icon); scaleX = 0f; scaleY = 0f }
    val title = TextView(act).apply {
      text = "RenderKode"; setTextSize(TypedValue.COMPLEX_UNIT_DIP, 34f); setTextColor(Ui.TEXT)
      typeface = resources.getFont(R.font.poppins_bold); maxLines = 1; includeFontPadding = false
      clipBounds = Rect()  // tersembunyi sampai logo mulai bergeser
    }
    val gap = Ui.dp(act, 12)
    val row = LinearLayout(act).apply {
      gravity = Gravity.CENTER; clipChildren = false; isBaselineAligned = false
      addView(logo, LinearLayout.LayoutParams(Ui.dp(act, 82), Ui.dp(act, 44)))
      addView(title, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = gap })
    }
    // isClickable menahan sentuhan supaya tidak tembus ke layar di belakang
    val cover = FrameLayout(act).apply {
      background = Ui.halftone(act); isClickable = true
      addView(row, FrameLayout.LayoutParams(-1, -1))
    }
    act.addContentView(cover, ViewGroup.LayoutParams(-1, -1))

    cover.post {
      val shift = (title.width + gap) / 2f
      logo.translationX = shift
      title.translationX = shift
      // logo dan tulisan digerakkan satu animator: tulisan terbuka dari sisi logo, grup tetap di tengah
      val reveal = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 700; interpolator = DecelerateInterpolator(2f)
        addUpdateListener {
          val p = it.animatedValue as Float
          logo.translationX = shift * (1 - p)
          title.translationX = shift * (1 - p)
          title.clipBounds = Rect(0, 0, (title.width * p).toInt(), title.height)
        }
      }
      logo.animate().scaleX(1f).scaleY(1f).setDuration(900).setInterpolator(elastic).withEndAction {
        reveal.start()
        cover.animate().alpha(0f).setStartDelay(1400).setDuration(300).withEndAction {
          (cover.parent as? ViewGroup)?.removeView(cover)
        }
      }
    }
  }
}
