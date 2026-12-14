package com.lanternpath.game

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.WindowInsets
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Small helpers to build the screens in code (no XML layouts needed). */
internal fun Context.dp(v: Int): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

internal fun Context.lpButton(text: String, style: Int, onClick: () -> Unit): Button =
    Button(this, null, 0, style).apply {
        this.text = text
        setOnClickListener { onClick() }
    }

internal fun Context.label(text: String, sizeSp: Float, colorRes: Int, bold: Boolean = false): TextView =
    TextView(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(getColor(colorRes))
        gravity = Gravity.CENTER
        if (bold) typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }

internal fun LinearLayout.addFull(v: View, topMarginDp: Int = 0, weight: Float = 0f, height: Int = LinearLayout.LayoutParams.WRAP_CONTENT) {
    val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height, weight)
    lp.topMargin = context.dp(topMarginDp)
    addView(v, lp)
}

/** Keeps content clear of the status and navigation bars (the app draws edge to edge). */
internal fun View.padForSystemBars(l: Int, t: Int, r: Int, b: Int) {
    setOnApplyWindowInsetsListener { v, insets ->
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            v.setPadding(l + bars.left, t + bars.top, r + bars.right, b + bars.bottom)
        } else {
            @Suppress("DEPRECATION")
            v.setPadding(
                l + insets.systemWindowInsetLeft, t + insets.systemWindowInsetTop,
                r + insets.systemWindowInsetRight, b + insets.systemWindowInsetBottom,
            )
        }
        insets
    }
    setPadding(l, t, r, b)
}
