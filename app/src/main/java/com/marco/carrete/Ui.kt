package com.marco.carrete

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.widget.TextView
import android.view.Gravity

const val GOLD = 0xFFF2B544.toInt()
const val DARK = 0xFF141216.toInt()

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
fun Context.round(color: Int, r: Int = 16) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }
fun Context.label(t: String, size: Float = 14f, color: Int = -1) = TextView(this).apply { text = t; textSize = size; setTextColor(color) }
fun Context.pill(t: String, bg: Int = 0x33FFFFFF, fg: Int = -1, f: () -> Unit) = label(t, 14f, fg).apply {
  gravity = Gravity.CENTER; minHeight = dp(46); minWidth = dp(46); setPadding(dp(18), 0, dp(18), 0)
  background = round(bg, 40); typeface = android.graphics.Typeface.create("sans-serif-medium", 0); setOnClickListener { f() }; press()
}

@android.annotation.SuppressLint("ClickableViewAccessibility")
fun android.view.View.press() = setOnTouchListener { v, e ->
  val down = e.action == android.view.MotionEvent.ACTION_DOWN
  if (down || e.action == android.view.MotionEvent.ACTION_UP || e.action == android.view.MotionEvent.ACTION_CANCEL)
    v.animate().scaleX(if (down) 0.86f else 1f).scaleY(if (down) 0.86f else 1f).setDuration(120).start()
  false
}

fun Context.sheet(title: String, fill: android.widget.LinearLayout.(android.app.Dialog) -> Unit) {
  val d = android.app.Dialog(this)
  d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
  val box = android.widget.LinearLayout(this).apply {
    orientation = android.widget.LinearLayout.VERTICAL; setPadding(dp(24), dp(20), dp(24), dp(24)); background = round(0xF21E1B22.toInt(), 28)
  }
  box.addView(label(title, 22f, GOLD).apply { typeface = android.graphics.Typeface.create("sans-serif-medium", 0); setPadding(0, 0, 0, dp(12)) })
  box.fill(d)
  d.setContentView(android.widget.ScrollView(this).apply { addView(box) })
  d.window!!.apply {
    setBackgroundDrawableResource(android.R.color.transparent); setGravity(Gravity.BOTTOM)
    setWindowAnimations(android.R.style.Animation_InputMethod)
  }
  d.show()
  d.window!!.setLayout(minOf(resources.displayMetrics.widthPixels - dp(16), dp(480)), -2)
}

fun android.widget.LinearLayout.item(v: android.view.View) =
  addView(v, android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = context.dp(10) })
