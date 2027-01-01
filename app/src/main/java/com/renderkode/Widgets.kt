package com.renderkode

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.widget.FrameLayout
import android.widget.ScrollView
import kotlin.math.abs

/** Scroll snap: setelah digeser, berhenti tepat di awal sebuah kartu. */
class SnapScroll(c: Context) : ScrollView(c) {
  private var flung = false

  override fun fling(velocityY: Int) {
    flung = true
    snap(scrollY + velocityY / 5)
  }

  override fun onTouchEvent(ev: MotionEvent): Boolean {
    if (ev.actionMasked == MotionEvent.ACTION_DOWN) flung = false
    val handled = super.onTouchEvent(ev)
    if (ev.actionMasked == MotionEvent.ACTION_UP && !flung) snap(scrollY)
    return handled
  }

  private fun snap(aim: Int) {
    val list = getChildAt(0) as? ViewGroup ?: return
    val max = (list.height - height).coerceAtLeast(0)
    val to = if (aim >= max) max
      else (0 until list.childCount).map { list.getChildAt(it).top }.minByOrNull { abs(it - aim) }?.coerceAtMost(max) ?: 0
    post { smoothScrollTo(0, to) }
  }
}

/** Swipe to dismiss: geser ke samping; [onSwiped] memutuskan hapus atau kembalikan. */
class SwipeCard(c: Context, private val onSwiped: (SwipeCard) -> Unit) : FrameLayout(c) {
  private var startX = 0f
  private var startY = 0f
  private var dragging = false
  private val slop = ViewConfiguration.get(c).scaledTouchSlop

  private fun start(e: MotionEvent) { startX = e.rawX; startY = e.rawY; dragging = false }

  private fun check(e: MotionEvent) {
    val dx = abs(e.rawX - startX)
    if (!dragging && dx > slop && dx > abs(e.rawY - startY) * 1.5f) {
      dragging = true
      parent.requestDisallowInterceptTouchEvent(true)
    }
  }

  override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
    if (e.actionMasked == MotionEvent.ACTION_DOWN) start(e)
    if (e.actionMasked == MotionEvent.ACTION_MOVE) check(e)
    return dragging
  }

  override fun onTouchEvent(e: MotionEvent): Boolean {
    when (e.actionMasked) {
      MotionEvent.ACTION_MOVE -> {
        check(e)
        if (dragging) {
          translationX = e.rawX - startX
          alpha = 1f - (abs(translationX) / width).coerceAtMost(0.7f)
        }
      }
      MotionEvent.ACTION_UP ->
        if (dragging && abs(translationX) > width * 0.4f) {
          val side = if (translationX > 0) 1f else -1f
          animate().translationX(side * width).alpha(0f).setDuration(160).withEndAction { onSwiped(this) }
        } else restore()
      MotionEvent.ACTION_CANCEL -> restore()
    }
    return true
  }

  fun restore() { animate().translationX(0f).alpha(1f).setDuration(180) }
}

/** Skeleton loading: kotak abu-abu berdenyut selama isi dimuat. */
fun skeleton(c: Context): View = View(c).apply {
  background = Ui.box(c, 0xFF4A4F66.toInt())
  startAnimation(AlphaAnimation(0.35f, 0.9f).apply {
    duration = 700; repeatCount = Animation.INFINITE; repeatMode = Animation.REVERSE
  })
}
