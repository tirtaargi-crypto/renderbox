package com.renderkode

import android.animation.TimeInterpolator
import android.app.Activity
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.*
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/** Logo membal elastis, bergeser ke kiri, lalu tulisan RenderKode muncul. */
object Splash {
  private val elastic = TimeInterpolator { t ->
    (2.0.pow(-10.0 * t) * sin((t - 0.075) * 2 * PI / 0.3) + 1).toFloat()
  }

  fun show(act: Activity) {
    val logo = ImageView(act).apply { setImageResource(R.drawable.icon); scaleX = 0f; scaleY = 0f }
    val title = TextView(act).apply {
      text = "RenderKode"; setTextSize(TypedValue.COMPLEX_UNIT_DIP, 34f); setTextColor(Ui.TEXT)
      typeface = resources.getFont(R.font.poppins_bold); maxLines = 1; alpha = 0f
    }
    val gap = Ui.dp(act, 12)
    val row = LinearLayout(act).apply {
      gravity = Gravity.CENTER; clipChildren = false
      addView(logo, LinearLayout.LayoutParams(Ui.dp(act, 72), Ui.dp(act, 72)))
      addView(title, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = gap })
    }
    // isClickable menahan sentuhan supaya tidak tembus ke layar di belakang
    val cover = FrameLayout(act).apply {
      setBackgroundColor(android.graphics.Color.TRANSPARENT); isClickable = true
      addView(row, FrameLayout.LayoutParams(-1, -1))
    }
    act.addContentView(cover, ViewGroup.LayoutParams(-1, -1))

    cover.post {
      val shift = (title.width + gap) / 2f
      logo.translationX = shift
      title.translationX = -Ui.dp(act, 40).toFloat()
      logo.animate().scaleX(1f).scaleY(1f).setDuration(900).setInterpolator(elastic).withEndAction {
        logo.animate().translationX(0f).setDuration(450).setInterpolator(DecelerateInterpolator(2f)).withEndAction {
          title.animate().alpha(1f).translationX(0f).setDuration(450).setInterpolator(DecelerateInterpolator(2f)).withEndAction {
            cover.animate().alpha(0f).setStartDelay(700).setDuration(300).withEndAction {
              (cover.parent as? ViewGroup)?.removeView(cover)
            }
          }
        }
      }
    }
  }
}
