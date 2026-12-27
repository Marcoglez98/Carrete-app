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
  background = round(bg, 40); setOnClickListener { f() }
}
