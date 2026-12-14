package com.lanternpath.game

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import com.lanternpath.game.engine.Dir
import com.lanternpath.game.engine.Level
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign

/** Draws the lantern grid and lets the player draw the line with a finger. */
class BoardView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : View(context, attrs) {

    var onPathChanged: ((List<Int>) -> Unit)? = null
    var onSolved: (() -> Unit)? = null

    private var level: Level? = null
    private val path = ArrayList<Int>()
    private var visited = BooleanArray(0)
    private var solved = false
    private var celebrate = 0f
    private var celebrateAnim: ValueAnimator? = null

    private var cell = 0f
    private var ox = 0f
    private var oy = 0f

    private val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#18204A") }
    private val tileEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Color.parseColor("#2B3672"); strokeWidth = 2f
    }
    private val glowLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#55FFC861")
    }
    private val coreLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#FFD98A")
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bodyLit = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFB238") }
    private val bodyDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3B4372") }
    private val ribLit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Color.parseColor("#E08A1E")
    }
    private val ribDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Color.parseColor("#2C3360")
    }
    private val capLit = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#7A3B12") }
    private val capDark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#262B52") }
    private val coreLight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFF1C4") }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Color.parseColor("#FFE7A8")
    }
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C9D2FF") }
    private val arrowDone = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFC861") }
    private val wallDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#141A3A") }

    private val rect = RectF()
    private val linePath = Path()
    private val arrowPath = Path()

    fun setLevel(l: Level) {
        level = l
        solved = false
        celebrate = 0f
        celebrateAnim?.cancel()
        visited = BooleanArray(l.size)
        path.clear()
        path.add(l.start)
        visited[l.start] = true
        relayout()
        invalidate()
        onPathChanged?.invoke(path)
    }

    val currentPath: List<Int> get() = path

    /** Replaces the line (used by hints). */
    fun setPath(newPath: List<Int>) {
        val l = level ?: return
        if (solved) return
        path.clear()
        visited.fill(false)
        for (c in newPath) { path.add(c); visited[c] = true }
        invalidate()
        onPathChanged?.invoke(path)
        checkSolved(l)
    }

    fun undo() {
        if (solved || path.size <= 1) return
        visited[path.removeAt(path.size - 1)] = false
        invalidate()
        onPathChanged?.invoke(path)
    }

    fun restart() { level?.let { setLevel(it) } }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = relayout()

    private fun relayout() {
        val l = level ?: return
        if (width == 0 || height == 0) return
        val pad = 12f * resources.displayMetrics.density
        cell = min((width - 2 * pad) / l.width, (height - 2 * pad) / l.height)
        ox = (width - cell * l.width) / 2f
        oy = (height - cell * l.height) / 2f
        glowLine.strokeWidth = cell * 0.36f
        coreLine.strokeWidth = cell * 0.12f
        ribLit.strokeWidth = cell * 0.025f
        ribDark.strokeWidth = cell * 0.025f
        ringPaint.strokeWidth = cell * 0.045f
        glowPaint.shader = RadialGradient(
            0f, 0f, cell * 0.62f,
            intArrayOf(Color.parseColor("#AAFFC861"), Color.parseColor("#33FF9D2E"), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
        )
    }

    private fun cx(c: Int) = ox + (c % level!!.width + 0.5f) * cell
    private fun cy(c: Int) = oy + (c / level!!.width + 0.5f) * cell

    override fun onDraw(canvas: Canvas) {
        val l = level ?: return
        val r = cell * 0.14f
        // Tiles
        for (c in 0 until l.size) {
            val x = ox + (c % l.width) * cell
            val y = oy + (c / l.width) * cell
            rect.set(x + cell * 0.05f, y + cell * 0.05f, x + cell * 0.95f, y + cell * 0.95f)
            if (l.walls[c]) {
                canvas.drawCircle(rect.centerX(), rect.centerY(), cell * 0.06f, wallDot)
            } else {
                canvas.drawRoundRect(rect, r, r, tilePaint)
                canvas.drawRoundRect(rect, r, r, tileEdge)
            }
        }
        // Glow under lit lanterns (stronger while celebrating)
        val glowScale = 1f + 0.35f * celebrate
        for (c in path) {
            canvas.save()
            canvas.translate(cx(c), cy(c))
            canvas.scale(glowScale, glowScale)
            canvas.drawCircle(0f, 0f, cell * 0.62f, glowPaint)
            canvas.restore()
        }
        // The line
        if (path.size > 1) {
            linePath.reset()
            linePath.moveTo(cx(path[0]), cy(path[0]))
            for (i in 1 until path.size) linePath.lineTo(cx(path[i]), cy(path[i]))
            canvas.drawPath(linePath, glowLine)
            canvas.drawPath(linePath, coreLine)
        }
        // Lanterns
        for (c in 0 until l.size) {
            if (l.walls[c]) continue
            drawLantern(canvas, cx(c), cy(c), visited[c])
        }
        // Arrows
        for ((c, d) in l.arrows) {
            val idx = path.indexOf(c)
            val ok = idx >= 0 && idx < path.size - 1
            drawArrow(canvas, c, d, if (ok) arrowDone else arrowPaint)
        }
        // Start ring and the head of the line
        canvas.drawCircle(cx(l.start), cy(l.start), cell * 0.36f, ringPaint)
        if (!solved && path.size > 1) {
            val h = path.last()
            canvas.drawCircle(cx(h), cy(h), cell * 0.3f, ringPaint)
        }
    }

    private fun drawLantern(canvas: Canvas, x: Float, y: Float, lit: Boolean) {
        val w = cell * 0.19f
        val h = cell * 0.22f
        val body = if (lit) bodyLit else bodyDark
        val cap = if (lit) capLit else capDark
        val rib = if (lit) ribLit else ribDark
        rect.set(x - w, y - h, x + w, y + h)
        canvas.drawOval(rect, body)
        canvas.drawLine(x, y - h, x, y + h, rib)
        rect.set(x - w * 0.5f, y - h, x + w * 0.5f, y + h)
        canvas.drawOval(rect, rib)
        rect.set(x - w * 0.6f, y - h - cell * 0.05f, x + w * 0.6f, y - h + cell * 0.02f)
        canvas.drawRoundRect(rect, cell * 0.02f, cell * 0.02f, cap)
        rect.set(x - w * 0.6f, y + h - cell * 0.02f, x + w * 0.6f, y + h + cell * 0.05f)
        canvas.drawRoundRect(rect, cell * 0.02f, cell * 0.02f, cap)
        if (lit) canvas.drawCircle(x, y, cell * 0.06f, coreLight)
    }

    private fun drawArrow(canvas: Canvas, c: Int, d: Dir, paint: Paint) {
        val x = cx(c) + d.dc * cell * 0.36f
        val y = cy(c) + d.dr * cell * 0.36f
        val s = cell * 0.1f
        arrowPath.reset()
        // Triangle pointing along d
        arrowPath.moveTo(x + d.dc * s, y + d.dr * s)
        arrowPath.lineTo(x - d.dc * s + d.dr * s, y - d.dr * s + d.dc * s)
        arrowPath.lineTo(x - d.dc * s - d.dr * s, y - d.dr * s - d.dc * s)
        arrowPath.close()
        canvas.drawPath(arrowPath, paint)
    }

    private fun cellAt(x: Float, y: Float): Int {
        val l = level ?: return -1
        val col = ((x - ox) / cell).toInt()
        val row = ((y - oy) / cell).toInt()
        if (x < ox || y < oy || col !in 0 until l.width || row !in 0 until l.height) return -1
        return row * l.width + col
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val l = level ?: return false
        if (solved) return false
        val target = cellAt(e.x, e.y)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                // Touching a lit lantern cuts the line back to it, so the player can continue from there.
                val idx = path.indexOf(target)
                if (idx >= 0 && idx < path.size - 1) {
                    while (path.size > idx + 1) visited[path.removeAt(path.size - 1)] = false
                    invalidate()
                    onPathChanged?.invoke(path)
                } else if (target >= 0) {
                    stepToward(l, target)
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (target >= 0) stepToward(l, target)
                return true
            }
            MotionEvent.ACTION_UP -> {
                performClick()
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    /** Moves the head toward [target] one cell at a time (handles fast swipes and backtracking). */
    private fun stepToward(l: Level, target: Int) {
        var changed = false
        var guard = 0
        while (path.last() != target && guard++ < 20) {
            val head = path.last()
            // Back onto the previous cell = undo
            if (path.size > 1 && path[path.size - 2] == target) {
                visited[path.removeAt(path.size - 1)] = false
                changed = true
                break
            }
            val dr = (target / l.width - head / l.width)
            val dc = (target % l.width - head % l.width)
            if (dr != 0 && dc != 0) break // diagonal: wait for the finger to line up
            val next = head + if (dr != 0) sign(dr.toFloat()).toInt() * l.width else sign(dc.toFloat()).toInt()
            if (path.size > 1 && path[path.size - 2] == next && abs(dr) + abs(dc) >= 1) {
                visited[path.removeAt(path.size - 1)] = false
                changed = true
                continue
            }
            if (!l.canStep(head, next, visited)) break
            path.add(next)
            visited[next] = true
            changed = true
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
        if (changed) {
            invalidate()
            onPathChanged?.invoke(path)
            checkSolved(l)
        }
    }

    private fun checkSolved(l: Level) {
        if (!l.isSolved(path)) return
        solved = true
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        celebrateAnim = ValueAnimator.ofFloat(0f, 1f, 0.4f).apply {
            duration = 900
            addUpdateListener { celebrate = it.animatedValue as Float; invalidate() }
            start()
        }
        onSolved?.invoke()
    }
}
