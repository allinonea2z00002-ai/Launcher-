package com.allinonea2z.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
fun Context.dpf(v: Float): Float = v * resources.displayMetrics.density

fun rounded(color: Int, radiusDp: Float, ctx: Context, strokeColor: Int = 0, strokeDp: Int = 0): GradientDrawable {
    val g = GradientDrawable()
    g.shape = GradientDrawable.RECTANGLE
    g.setColor(color)
    g.cornerRadius = ctx.dpf(radiusDp)
    if (strokeDp > 0) g.setStroke(ctx.dp(strokeDp), strokeColor)
    return g
}

fun circle(color: Int): GradientDrawable {
    val g = GradientDrawable()
    g.shape = GradientDrawable.OVAL
    g.setColor(color)
    return g
}

fun Context.tv(
    text: String,
    sizeSp: Float,
    color: Int,
    bold: Boolean = false,
    gravity: Int = Gravity.START
): TextView {
    val t = TextView(this)
    t.text = text
    t.textSize = sizeSp
    t.setTextColor(color)
    t.gravity = gravity
    if (bold) t.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    t.includeFontPadding = false
    return t
}

fun Context.vbox(): LinearLayout {
    val l = LinearLayout(this)
    l.orientation = LinearLayout.VERTICAL
    return l
}

fun Context.hbox(): LinearLayout {
    val l = LinearLayout(this)
    l.orientation = LinearLayout.HORIZONTAL
    l.gravity = Gravity.CENTER_VERTICAL
    return l
}

fun lp(w: Int, h: Int): LinearLayout.LayoutParams = LinearLayout.LayoutParams(w, h)

fun lpW(w: Int, h: Int, weight: Float): LinearLayout.LayoutParams {
    val p = LinearLayout.LayoutParams(w, h, weight)
    return p
}

val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun View.pad(ctx: Context, l: Int, t: Int, r: Int, b: Int) {
    setPadding(ctx.dp(l), ctx.dp(t), ctx.dp(r), ctx.dp(b))
}

fun View.margins(ctx: Context, l: Int, t: Int, r: Int, b: Int) {
    val p = layoutParams
    if (p is ViewGroup.MarginLayoutParams) {
        p.setMargins(ctx.dp(l), ctx.dp(t), ctx.dp(r), ctx.dp(b))
        layoutParams = p
    }
}

fun alphaColor(color: Int, alpha: Int): Int =
    Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

fun themeName(theme: Int): String = when (theme) {
    1 -> "১. পরিষ্কার মিনিমাল"
    2 -> "২. গ্লাস প্রিমিয়াম"
    4 -> "৪. রঙিন গ্রিড"
    else -> "৩. আইফোন"
}

fun themeTextColor(theme: Int): Int =
    if (theme == 1) 0xFF17304A.toInt() else Color.WHITE

fun themeSubColor(theme: Int): Int =
    if (theme == 1) 0xFF4A6A86.toInt() else 0xFFD8DEEA.toInt()
