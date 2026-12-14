package com.lanternpath.game

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.min
import kotlin.math.sin

/** A gently glowing lantern for the home screen. */
class LogoView(context: Context) : View(context) {
    private var t = 0f
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFB238") }
    private val cap = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#7A3B12") }
    private val rib = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.parseColor("#E08A1E") }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF1C4") }
    private val string = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E8D9B0") }
    private val r = RectF()
    private val anim = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
        duration = 3000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedValue as Float; invalidate() }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(canvas: Canvas) {
        val s = min(width, height).toFloat()
        val x = width / 2f
        val y = height / 2f + s * 0.05f
        val pulse = 1f + 0.06f * sin(t)
        glow.shader = RadialGradient(
            x, y, s * 0.5f * pulse,
            intArrayOf(Color.parseColor("#99FFC861"), Color.parseColor("#22FF9D2E"), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(x, y, s * 0.5f * pulse, glow)
        val w = s * 0.2f
        val h = s * 0.26f
        string.strokeWidth = s * 0.015f
        canvas.drawLine(x, y - h - s * 0.2f, x, y - h, string)
        r.set(x - w, y - h, x + w, y + h); canvas.drawOval(r, body)
        rib.strokeWidth = s * 0.012f
        canvas.drawLine(x, y - h, x, y + h, rib)
        r.set(x - w * 0.5f, y - h, x + w * 0.5f, y + h); canvas.drawOval(r, rib)
        r.set(x - w * 0.6f, y - h - s * 0.05f, x + w * 0.6f, y - h + s * 0.02f); canvas.drawRoundRect(r, 6f, 6f, cap)
        r.set(x - w * 0.6f, y + h - s * 0.02f, x + w * 0.6f, y + h + s * 0.05f); canvas.drawRoundRect(r, 6f, 6f, cap)
        canvas.drawCircle(x, y, s * 0.07f * pulse, core)
    }
}
