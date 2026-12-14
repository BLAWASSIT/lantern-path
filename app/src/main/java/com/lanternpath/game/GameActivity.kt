package com.lanternpath.game

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.lanternpath.game.engine.Generator
import com.lanternpath.game.engine.Level
import com.lanternpath.game.engine.Solver
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** One puzzle at a time: campaign levels in order, or today's daily puzzle. */
class GameActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var board: BoardView
    private lateinit var title: TextView
    private lateinit var progress: TextView
    private lateinit var tip: TextView
    private lateinit var hintBtn: Button
    private lateinit var winPanel: LinearLayout
    private lateinit var nextBtn: Button
    private lateinit var level: Level
    private var levelNumber = 1
    private var daily = false
    private var hintBusy = false
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        daily = intent.getStringExtra(EXTRA_MODE) == MODE_DAILY

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            padForSystemBars(dp(16), dp(12), dp(16), dp(16))
        }

        // Top bar: back · title · hint
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(lpButton("‹", R.style.LpButton_Small) { finish() })
        title = label("", 22f, R.color.gold, bold = true)
        top.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        hintBtn = lpButton("", R.style.LpButton_Small) { onHint() }
        top.addView(hintBtn)
        column.addFull(top)

        progress = label("", 15f, R.color.text_dim)
        column.addFull(progress, topMarginDp = 8)

        // Board with the win panel on top of it
        val stack = FrameLayout(this)
        board = BoardView(this)
        stack.addView(board, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        winPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(0xB30B1026.toInt())
            visibility = View.GONE
            isClickable = true
        }
        winPanel.addFull(label(getString(R.string.solved), 30f, R.color.gold, bold = true))
        nextBtn = lpButton("", R.style.LpButton_Primary) { onNext() }
        val nextLp = LinearLayout.LayoutParams(dp(240), LinearLayout.LayoutParams.WRAP_CONTENT)
        nextLp.topMargin = dp(24)
        winPanel.addView(nextBtn, nextLp)
        stack.addView(winPanel, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        column.addFull(stack, topMarginDp = 8, weight = 1f, height = 0)

        tip = label("", 15f, R.color.text_dim)
        column.addFull(tip, topMarginDp = 8)

        // Bottom bar: undo · restart
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val half = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(8) }
        bottom.addView(lpButton(getString(R.string.undo), R.style.LpButton) { board.undo() }, half)
        bottom.addView(lpButton(getString(R.string.restart), R.style.LpButton) { board.restart() },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(8) })
        column.addFull(bottom, topMarginDp = 12)

        setContentView(column)

        board.onPathChanged = { p -> progress.text = "${p.size} / ${level.openCount}" }
        board.onSolved = { onSolved() }
        loadLevel()
    }

    override fun onResume() {
        super.onResume()
        refreshHint()
        Ads.preload()
    }

    private fun loadLevel() {
        levelNumber = prefs.level
        level = if (daily) Generator.daily(Prefs.todayKey()) else Generator.campaign(levelNumber)
        title.text = if (daily) {
            getString(R.string.daily_title, LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))
        } else {
            getString(R.string.level_title, levelNumber)
        }
        tip.text = when {
            !daily && levelNumber <= 2 -> getString(R.string.tutorial)
            level.arrows.isNotEmpty() && !prefs.seenArrowTutorial -> getString(R.string.tutorial_arrows)
            else -> ""
        }
        if (level.arrows.isNotEmpty()) prefs.seenArrowTutorial = true
        winPanel.visibility = View.GONE
        board.setLevel(level)
        refreshHint()
    }

    private fun refreshHint() {
        hintBtn.text = if (prefs.hints > 0) getString(R.string.hint, prefs.hints) else getString(R.string.hint_watch)
    }

    private fun onHint() {
        if (hintBusy || winPanel.visibility == View.VISIBLE) return
        if (prefs.hints <= 0) {
            val shown = Ads.showRewarded(this, onReward = {
                prefs.hints += 3
                Toast.makeText(this, R.string.got_hints, Toast.LENGTH_SHORT).show()
            }, onClosed = { refreshHint() })
            if (!shown) Toast.makeText(this, R.string.ad_not_ready, Toast.LENGTH_SHORT).show()
            return
        }
        hintBusy = true
        val current = board.currentPath.toList()
        val lvl = level
        // The solver can take a moment on big grids, so run it off the main thread.
        Thread {
            val hinted = Solver.hint(lvl, current, steps = 3)
            main.post {
                hintBusy = false
                if (isFinishing || lvl !== level) return@post
                prefs.hints -= 1
                refreshHint()
                board.setPath(hinted)
            }
        }.start()
    }

    private fun onSolved() {
        if (daily) {
            prefs.markDailySolved()
            nextBtn.text = getString(R.string.home)
        } else {
            prefs.level = levelNumber + 1
            prefs.levelsSinceAd = prefs.levelsSinceAd + 1
            nextBtn.text = getString(R.string.next)
        }
        main.postDelayed({ winPanel.visibility = View.VISIBLE }, 500)
    }

    private fun onNext() {
        if (daily) { finish(); return }
        Ads.maybeShowInterstitial(this, prefs, levelNumber) { loadLevel() }
    }

    companion object {
        const val EXTRA_MODE = "mode"
        const val MODE_CAMPAIGN = "campaign"
        const val MODE_DAILY = "daily"
    }
}
