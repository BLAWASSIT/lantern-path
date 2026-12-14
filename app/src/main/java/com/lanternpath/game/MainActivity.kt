package com.lanternpath.game

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Home screen: continue the campaign, play the daily puzzle, remove ads. */
class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var billing: Billing
    private lateinit var playBtn: Button
    private lateinit var dailyBtn: Button
    private lateinit var removeAdsBtn: Button
    private lateinit var privacyBtn: Button
    private lateinit var info: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        billing = Billing(this, prefs) { refresh() }
        billing.connect()
        Ads.start(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            padForSystemBars(dp(32), dp(32), dp(32), dp(24))
        }
        root.addFull(View(this), weight = 1f, height = 0)
        root.addFull(LogoView(this), height = dp(150))
        root.addFull(label(getString(R.string.app_name), 40f, R.color.gold, bold = true), topMarginDp = 12)
        root.addFull(label(getString(R.string.tagline), 16f, R.color.text_dim), topMarginDp = 4)
        root.addFull(View(this), weight = 1f, height = 0)

        playBtn = lpButton("", R.style.LpButton_Primary) { open(GameActivity.MODE_CAMPAIGN) }
        dailyBtn = lpButton("", R.style.LpButton) { open(GameActivity.MODE_DAILY) }
        removeAdsBtn = lpButton("", R.style.LpButton) {
            if (!billing.buyRemoveAds(this)) Toast.makeText(this, R.string.purchase_failed, Toast.LENGTH_SHORT).show()
        }
        privacyBtn = lpButton(getString(R.string.privacy_options), R.style.LpButton_Small) { Ads.showPrivacyOptions(this) }
        info = label("", 14f, R.color.text_dim)

        root.addFull(playBtn)
        root.addFull(dailyBtn, topMarginDp = 14)
        root.addFull(removeAdsBtn, topMarginDp = 14)
        root.addFull(info, topMarginDp = 18)
        root.addFull(privacyBtn, topMarginDp = 8)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refresh()
        Ads.preload()
    }

    override fun onDestroy() {
        billing.close()
        super.onDestroy()
    }

    private fun open(mode: String) {
        startActivity(Intent(this, GameActivity::class.java).putExtra(GameActivity.EXTRA_MODE, mode))
    }

    private fun refresh() {
        playBtn.text = getString(R.string.play_level, prefs.level)
        val doneToday = prefs.dailySolvedToday()
        dailyBtn.text = getString(if (doneToday) R.string.daily_done else R.string.daily)
        dailyBtn.isEnabled = !doneToday
        dailyBtn.alpha = if (doneToday) 0.6f else 1f
        removeAdsBtn.visibility = if (prefs.adsRemoved) View.GONE else View.VISIBLE
        removeAdsBtn.text = billing.price?.let { getString(R.string.remove_ads, it) } ?: getString(R.string.remove_ads_plain)
        privacyBtn.visibility = if (Ads.privacyOptionsRequired) View.VISIBLE else View.GONE
        val parts = mutableListOf(getString(R.string.hints_count, prefs.hints))
        if (prefs.streak > 0) parts += getString(R.string.streak, prefs.streak)
        if (prefs.adsRemoved) parts += getString(R.string.ads_removed)
        info.text = parts.joinToString("   ·   ")
    }
}
